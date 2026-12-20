<template>
  <view class="order-list-page">
    <!-- Tab -->
    <view class="tabs">
      <view class="tab" :class="{ active: activeTab === 'ongoing' }" @tap="activeTab = 'ongoing'">
        <text>进行中</text>
      </view>
      <view class="tab" :class="{ active: activeTab === 'history' }" @tap="activeTab = 'history'">
        <text>历史订单</text>
      </view>
    </view>

    <!-- 列表 -->
    <scroll-view
      scroll-y
      :key="activeTab"
      class="order-scroll"
      refresher-enabled
      :refresher-triggered="refreshing"
      @refresherrefresh="onRefresh"
      @scrolltolower="loadMore"
    >
      <OrderCard v-for="order in displayList" :key="order.id" :order="order" />

      <!-- 加载更多 -->
      <view v-if="loading && !displayList.length" class="load-more">正在加载订单…</view>
      <view v-else-if="displayList.length && loadError" class="load-more" @tap="retry">
        {{ loadError }}，点击重试
      </view>
      <view v-else-if="displayList.length && hasMore" class="load-more" @tap="loadMore">
        {{ loading ? '加载中…' : '继续加载' }}
      </view>

      <!-- 空状态 -->
      <Empty
        v-if="!loading && displayList.length === 0"
        icon="order"
        :text="loadError || (activeTab === 'ongoing' ? '暂无进行中的订单' : '还没有历史订单')"
        :action-text="loadError ? '重新加载' : '去点菜'"
        @action="loadError ? retry() : goHome()"
      />
    </scroll-view>
  </view>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { onHide, onShow, onUnload } from '@dcloudio/uni-app'
import { getOrders } from '@/api/order'
import type { Order } from '@/types'
import OrderCard from '@/components/OrderCard.vue'
import Empty from '@/components/Empty.vue'

const activeTab = ref<'ongoing' | 'history'>('ongoing')
const displayList = ref<Order[]>([])
const loading = ref(false)
const refreshing = ref(false)
let nextPage = 1
let lastTotal = 0
let failedPage = 1
const loadError = ref('')
const hasMore = ref(false)
let loadId = 0
let pollTimer: ReturnType<typeof setInterval> | undefined

async function loadOrders(pageNum = 1, silent = false) {
  const id = ++loadId
  const status = activeTab.value
  loading.value = true
  if (!silent) loadError.value = ''
  try {
    const pageSize = status === 'history' ? 10 : 50
    const read = (page: number) => getOrders({ status, pageNum: page, pageSize }, false)
    const first = await read(pageNum)
    if (id !== loadId) return

    // 返回列表时保留已翻过的页。历史订单已结束，第一页和总数没变时不重建列表。
    const restore = pageNum === 1 && !refreshing.value && displayList.value.length > pageSize
    if (restore && status === 'history' && first.total === lastTotal
      && first.records.every((order, i) => order.id === displayList.value[i]?.id)) {
      loadError.value = ''
      return
    }

    const rows = new Map<number, Order>()
    if (pageNum > 1) displayList.value.forEach(order => rows.set(order.id, order))
    first.records.forEach(order => rows.set(order.id, order))
    let page = pageNum
    while (restore && page < nextPage - 1 && page * pageSize < first.total) {
      const result = await read(++page)
      if (id !== loadId) return
      result.records.forEach(order => rows.set(order.id, order))
    }
    displayList.value = [...rows.values()]
    lastTotal = first.total
    hasMore.value = page * pageSize < first.total
    loadError.value = ''
    nextPage = page + 1
  } catch (error) {
    if (id === loadId && !silent) {
      failedPage = pageNum
      loadError.value = error instanceof Error ? error.message : '订单加载失败'
    }
  } finally {
    if (id === loadId) loading.value = false
  }
}

function onRefresh() {
  refreshing.value = true
  loadOrders().finally(() => { refreshing.value = false })
}

function loadMore() {
  if (hasMore.value && !loading.value) loadOrders(nextPage)
}

function retry() {
  if (!loading.value) loadOrders(failedPage)
}

function goHome() {
  uni.switchTab({ url: '/pages/home/index' })
}

watch(activeTab, () => {
  nextPage = 1
  displayList.value = []
  hasMore.value = false
  loadOrders()
})

function stopPoll() {
  clearInterval(pollTimer)
}

onShow(() => {
  stopPoll()
  loadOrders()
  pollTimer = setInterval(() => {
    // 多页浏览时不把用户所在的列表截回第一页。
    if (activeTab.value === 'ongoing' && displayList.value.length && nextPage <= 2 && !loading.value && !loadError.value) {
      loadOrders(1, true)
    }
  }, 5000)
})
onHide(stopPoll)
onUnload(stopPoll)
</script>

<style lang="scss" scoped>
.order-list-page {
  height: calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px));
  background: var(--bg-page);
  display: flex;
  flex-direction: column;
}

.tabs {
  display: flex;
  background: var(--bg-card);
  border-bottom: 1rpx solid var(--border-color);
}
.tab {
  flex: 1;
  height: 88rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-md);
  color: var(--text-regular);
  position: relative;
  &.active {
    color: var(--color-primary);
    font-weight: bold;
    &::after {
      content: '';
      position: absolute;
      bottom: 0;
      width: 60rpx;
      height: 6rpx;
      background: var(--color-primary);
      border-radius: 3rpx;
    }
  }
}

.order-scroll {
  flex: 1;
  height: 0;
  min-height: 0;
}

.load-more {
  text-align: center;
  padding: var(--spacing-lg);
  color: var(--text-secondary);
  font-size: var(--font-sm);
}

</style>
