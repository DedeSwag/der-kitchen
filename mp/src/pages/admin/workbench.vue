<template>
  <view class="workbench-page">
    <!-- 新订单横幅提醒 -->
    <view v-if="showBanner" class="new-order-banner" @tap="scrollToTop">
      <text>{{ bannerText }}</text>
      <text class="banner-close" @tap.stop="showBanner = false">✕</text>
    </view>

    <view class="tabs">
      <view class="tab" :class="{ active: activeTab === 'pending' }" @tap="activeTab = 'pending'">
        待接单 {{ loadError && !orderList.length ? '—' : pendingCount }}
      </view>
      <view class="tab" :class="{ active: activeTab === 'working' }" @tap="activeTab = 'working'">
        制作中 {{ loadError && !orderList.length ? '—' : ongoingCount }}
      </view>
      <view class="tab" :class="{ active: activeTab === 'all' }" @tap="activeTab = 'all'">今日全部</view>
    </view>
    <view v-if="subscriptionConfig?.enabled" class="subscribe-row">
      <text>离线时也能收到下一笔订单提醒</text>
      <button class="subscribe-btn" size="mini" @tap="requestWechatSubscription">开启一次提醒</button>
    </view>

    <view v-if="loadError" class="order-retry" role="button" @tap="loadOrders()">
      {{ displayList.length ? '未能更新，仍显示上次的订单' : loadError }}，点击重试
    </view>
    <!-- 订单列表 -->
    <scroll-view
      scroll-y
      :key="activeTab"
      class="order-scroll"
      refresher-enabled
      :refresher-triggered="refreshing"
      @refresherrefresh="onRefresh"
      @scrolltolower="more"
    >
      <view v-for="order in visibleOrders" :key="order.id" class="admin-order-card surface">
        <!-- 头部 -->
        <view class="aoc-header">
          <text class="aoc-meal">{{ formatMealLabel(order.mealDate, order.mealType) }}</text>
          <view class="status-tag" :class="order.status">
            <text>{{ statusLabels[order.status] }}</text>
          </view>
        </view>

        <view class="aoc-meta">{{ order.userNickname || '家人' }} · #{{ order.id }} · {{ order.createTime.slice(11, 16) }} 下单</view>
        <view class="aoc-dishes">
          <view v-for="item in order.items" :key="item.id" class="aoc-dish-item"
            role="button" :aria-label="'查看' + item.dishName + '食谱'" @tap="viewRecipe(item.dishId)">
            <text>{{ item.dishName }} <text class="qty">× {{ item.quantity }}</text><text v-if="item.isExtra" class="extra"> 加菜</text></text>
            <text v-if="item.dishId" class="recipe-link">看食谱</text>
          </view>
        </view>

        <!-- 备注 -->
        <view v-if="order.tasteTags.length || order.dietaryNotes || order.specialRequests" class="aoc-notes">
          <text v-if="order.tasteTags.length" class="note-line">{{ order.tasteTags.join('、') }}</text>
          <text v-if="order.dietaryNotes" class="note-line avoid">忌口 · {{ order.dietaryNotes }}</text>
          <text v-if="order.specialRequests" class="note-line">{{ order.specialRequests }}</text>
        </view>

        <!-- 操作按钮 -->
        <view v-if="updatingId === order.id" class="aoc-actions saving">正在更新订单…</view>
        <view v-else-if="canCancel(order.status)" class="aoc-actions">
          <view v-if="order.status === 'pending'" class="action-btn primary" @tap="handleTransit(order, 'preparing')">
            <text>接单备菜</text>
          </view>
          <view v-if="order.status === 'preparing'" class="action-btn cooking" @tap="handleTransit(order, 'cooking')">
            <text>开始烹饪</text>
          </view>
          <view v-if="order.status === 'cooking'" class="action-btn success" @tap="handleTransit(order, 'completed')">
            <text>完成上菜</text>
          </view>
          <view class="action-btn cancel" @tap="handleCancel(order)">
            <text>取消订单</text>
          </view>
        </view>
      </view>

      <view v-if="visibleOrders.length < displayList.length" class="order-more" @tap="more">继续加载</view>
      <view v-if="loading && !displayList.length" class="order-more">正在加载订单…</view>
      <Empty v-else-if="!loadError && !displayList.length" icon="order" :text="emptyText" />
    </scroll-view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, onUnmounted, watch } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
import { getAdminOrders, transitOrderStatus, type OrderQuery } from '@/api/order'
import {
  getAdminNotifications,
  getSubscriptionConfig,
  markNotificationRead,
  type SubscriptionConfig,
} from '@/api/notification'
import type { Order } from '@/types'
import Empty from '@/components/Empty.vue'
import { formatMealLabel, today, statusLabels } from '@/utils/order'

const activeTab = ref<'pending' | 'working' | 'all'>('pending')
const orderList = ref<Order[]>([])
const todayList = ref<Order[]>([])
const pending = computed(() => orderList.value.filter(o => o.status === 'pending'))
const working = computed(() => orderList.value.filter(o => ['preparing', 'cooking'].includes(o.status)))
const pendingCount = computed(() => pending.value.length)
const ongoingCount = computed(() => working.value.length)
const refreshing = ref(false)
const updatingId = ref<number | null>(null)
const showBanner = ref(false)
const bannerText = ref('新订单来啦！')
const subscriptionConfig = ref<SubscriptionConfig | null>(null)
let pollTimer: ReturnType<typeof setInterval> | null = null
let bannerTimer: ReturnType<typeof setTimeout> | undefined
let lastNotificationId: number | null = null

const loading = ref(true)
const loadError = ref('')
const limit = ref(20)
const emptyText = computed(() => ({
  pending: '暂无待接订单', working: '还没有制作中的订单', all: '今日暂无订单',
})[activeTab.value])

const displayList = computed(() => {
  if (activeTab.value === 'pending') return pending.value
  if (activeTab.value === 'working') return working.value
  return todayList.value
})

const visibleOrders = computed(() => displayList.value.slice(0, limit.value))
function more() {
  if (limit.value < displayList.value.length) limit.value += 20
}

function viewRecipe(id: number) {
  if (id) uni.navigateTo({ url: '/pages/dish/detail?kitchen=1&id=' + id })
}

function canCancel(status: string) {
  return ['pending', 'preparing', 'cooking'].includes(status)
}

let loadId = 0
let fetching = false

// 待接单和制作中在同一批数据中统计。超过一页时也要取到排在后面的订单。
async function loadGroup(filter: OrderQuery, id: number) {
  const pageSize = 50
  const first = await getAdminOrders({ ...filter, pageNum: 1, pageSize }, false)
  if (first.records.length >= first.total) return first.records
  const orders = new Map(first.records.map(order => [order.id, order]))
  for (let pageNum = 2; id === loadId && pageNum <= Math.ceil(first.total / pageSize); pageNum++) {
    const page = await getAdminOrders({ ...filter, pageNum, pageSize }, false)
    page.records.forEach(order => orders.set(order.id, order))
  }
  return [...orders.values()]
}

async function loadOrders(silent = false) {
  if (silent && fetching) return
  const id = ++loadId
  fetching = true
  if (!silent) loading.value = true
  try {
    // 电脑接单不会产生新消息，数量和卡片都以同一次订单查询为准。
    const date = today()
    const [active, daily] = await Promise.all([
      loadGroup({ status: 'ongoing' }, id),
      activeTab.value === 'all' ? loadGroup({ startDate: date, endDate: date }, id) : null,
    ])
    if (id !== loadId) return
    orderList.value = active
    if (daily) todayList.value = daily
    loadError.value = ''
  } catch (error) {
    if (id === loadId) loadError.value = error instanceof Error ? error.message : '订单加载失败'
  } finally {
    if (id === loadId) {
      fetching = false
      loading.value = false
    }
  }
}

watch(activeTab, tab => {
  limit.value = 20
  if (tab === 'all' || loadError.value) loadOrders()
})

async function pollNotifications() {
  const timer = pollTimer
  const afterId = lastNotificationId
  try {
    // 首次不传 afterId。空列表后游标为 0，后续按 id 增量拉取。
    const notifications = await getAdminNotifications(
      afterId === null ? { limit: 20 } : { afterId, limit: 20 },
    )
    if (timer !== pollTimer || afterId !== lastNotificationId) return
    if (afterId === null) {
      lastNotificationId = notifications.reduce((max, item) => Math.max(max, item.id), 0)
      return
    }
    if (notifications.length === 0) return
    lastNotificationId = Math.max(afterId, ...notifications.map(item => item.id))
    // 所有消息都推进游标，监控提醒留给消息中心处理。
    const orders = notifications.filter(item => item.orderId != null)
    if (!orders.length) return
    const latest = orders[orders.length - 1]
    bannerText.value = `${latest.title} · ${latest.content}`
    showBanner.value = true
    uni.vibrateShort({})
    clearTimeout(bannerTimer)
    bannerTimer = setTimeout(() => { showBanner.value = false }, 3000)
    await Promise.all(orders.map(item => markNotificationRead(item.id)))
  } catch { /* 忽略 */ }
}

async function loadSubscriptionConfig() {
  try {
    subscriptionConfig.value = await getSubscriptionConfig()
  } catch { /* 站内通知仍可正常工作 */ }
}

function requestWechatSubscription() {
  const templateId = subscriptionConfig.value?.templateId
  if (!templateId) return
  // #ifdef MP-WEIXIN
  uni.requestSubscribeMessage({
    tmplIds: [templateId],
    success: (result) => {
      const accepted = (result as unknown as Record<string, unknown>)[templateId] === 'accept'
      uni.showToast({ title: accepted ? '已开启一次提醒' : '未授权提醒', icon: 'none' })
    },
    fail: () => uni.showToast({ title: '订阅失败，请稍后重试', icon: 'none' }),
  })
  // #endif
  // #ifndef MP-WEIXIN
  uni.showToast({ title: '请在微信小程序中开启', icon: 'none' })
  // #endif
}

async function handleTransit(order: Order, action: string) {
  if (updatingId.value !== null) return
  updatingId.value = order.id
  try {
    await transitOrderStatus(order.id, action)
    uni.showToast({ title: statusLabels[action], icon: 'success' })
  } catch {
    // 其他设备可能已经处理，失败也要同步最新状态。
  } finally {
    await loadOrders()
    if (action === 'preparing' && activeTab.value === 'pending' && !pendingCount.value && ongoingCount.value) activeTab.value = 'working'
    updatingId.value = null
  }
}

async function handleCancel(order: Order) {
  uni.showModal({
    title: '取消订单',
    content: `确定取消订单 #${order.id} 吗？`,
    confirmColor: '#b64135',
    success: res => {
      if (res.confirm) handleTransit(order, 'cancelled')
    },
  })
}

function onRefresh() {
  refreshing.value = true
  loadOrders().finally(() => { refreshing.value = false })
}

function scrollToTop() {
  activeTab.value = 'pending'
  showBanner.value = false
}

function startPoll() {
  stopPoll()
  pollTimer = setInterval(() => {
    if (updatingId.value === null) loadOrders(true)
    pollNotifications()
  }, 3000)
}

function stopPoll() {
  if (pollTimer !== null) clearInterval(pollTimer)
  pollTimer = null
}

function cancelLoads() {
  loadId++
  fetching = false
  stopPoll()
  clearTimeout(bannerTimer)
  showBanner.value = false
}

onShow(() => {
  loadOrders()
  loadSubscriptionConfig()
  startPoll()
  pollNotifications()
})

onHide(cancelLoads)
onUnmounted(cancelLoads)
</script>

<style lang="scss" scoped>
.workbench-page { display: flex; flex-direction: column; height: calc(100vh - var(--window-top, 0px)); }
.tabs, .subscribe-row, .aoc-header, .aoc-actions, .new-order-banner { display: flex; align-items: center; justify-content: space-between; }
.new-order-banner { background: #302a26; color: white; padding: 18rpx 30rpx; }
.banner-close { padding: 12rpx; }
.tabs { background: white; border-bottom: 1rpx solid var(--border-color); }
.tab { flex: 1; text-align: center; line-height: 94rpx; position: relative; color: var(--text-secondary); }
.tab.active { color: var(--color-primary); font-weight: 600; }
.tab.active::after { content: ''; width: 54rpx; height: 6rpx; position: absolute; bottom: 0; left: 50%; transform: translateX(-50%); border-radius: 6rpx; background: currentColor; }
.subscribe-row { padding: 18rpx 30rpx; font-size: var(--font-xs); color: var(--text-regular); background: var(--color-primary-light); }
.subscribe-btn { margin: 0; background: transparent; color: var(--color-primary); font-size: 24rpx; }
.subscribe-btn::after { border-color: var(--color-primary); }
.order-retry, .order-more { text-align: center; font-size: var(--font-sm); padding: 24rpx 20rpx; color: var(--text-secondary); }
.order-retry { background: var(--color-primary-light); color: var(--color-primary); }
.order-scroll { flex: 1; height: 0; min-height: 0; }
.admin-order-card { padding: 30rpx; margin: 24rpx 26rpx; }
.aoc-meal { font-size: 34rpx; font-weight: 600; }
.aoc-meta { color: var(--text-secondary); margin-top: 8rpx; font-size: var(--font-xs); }
.aoc-dishes { margin: 16rpx 0; font-size: 31rpx; font-weight: 600; }
.aoc-dish-item { display: flex; align-items: center; justify-content: space-between; gap: 12rpx; min-height: 76rpx; }
.recipe-link { flex: none; color: var(--color-primary); font-size: var(--font-sm); font-weight: 500; }
.qty { color: var(--text-secondary); font-weight: 400; font-size: var(--font-md); }
.extra { color: var(--color-primary); font-size: 24rpx; }
.aoc-notes { display: flex; flex-wrap: wrap; gap: 8rpx 22rpx; line-height: 1.5; font-size: var(--font-sm); color: var(--text-regular); word-break: break-all; }
.avoid { order: -1; color: var(--color-danger); font-weight: 600; }
.aoc-actions { margin-top: 24rpx; border-top: 1rpx solid var(--border-color); padding-top: 20rpx; }
.saving { font-size: var(--font-sm); line-height: 82rpx; color: var(--text-secondary); }
.action-btn { color: white; line-height: 82rpx; padding: 0 36rpx; background: var(--color-primary); border-radius: 20rpx; font-weight: 600; }
.action-btn.cancel { order: -1; padding-left: 0; background: transparent; color: var(--text-secondary); font-weight: 400; font-size: 26rpx; }
.action-btn.success { background: var(--color-success); }
</style>
