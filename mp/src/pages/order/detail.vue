<template>
  <view v-if="order" class="detail-page">
    <!-- 状态进度条 -->
    <view class="progress-section surface">
      <view v-if="order.status !== 'cancelled'" class="progress-bar">
        <view v-for="(step, idx) in steps" :key="step.key" class="step" :class="{ done: stepIndex >= idx, current: stepIndex === idx }">
          <view class="step-dot" />
          <text class="step-label">{{ step.label }}</text>
        </view>
      </view>
      <view class="current-status">
        <text>订单 #{{ order.id }} · {{ statusLabels[order.status] }}</text>
      </view>
    </view>

    <!-- 用餐信息 -->
    <view class="section surface">
      <view class="info-row"><text>用餐时段　{{ mealLabel }}</text></view>
      <view class="info-row"><text>下单时间　{{ order.createTime.slice(0, 16).replace('T', ' ') }}</text></view>
    </view>

    <!-- 菜品明细 -->
    <view class="section surface">
      <view class="dish-heading">
        <text>菜品明细</text>
        <text class="total">{{ summary.dishes }} 道菜 · {{ summary.portions }} 份</text>
      </view>
      <view v-for="(item, idx) in lines" :key="item.id">
        <view v-if="item.isExtra && !lines[idx - 1]?.isExtra" class="extra-divider">追加菜品</view>
        <view class="item-row" @tap="openDish(item.dish)">
          <view v-if="item.dish" class="item-photo">
            <DishPhoto :src="item.dish.thumbnailUrl" :fallback="item.dish.imageUrl" :label="item.dishName" lazy />
          </view>
          <text class="item-name">{{ item.dishName }}</text>
          <text class="item-qty">×{{ item.quantity }}</text>
          <text v-if="item.dish" class="recipe-link" role="button" :aria-label="'查看' + item.dishName + '食谱'">看食谱</text>
        </view>
      </view>
    </view>

    <!-- 备注信息 -->
    <view v-if="order.tasteTags.length || order.dietaryNotes || order.specialRequests" class="section surface">
      <text class="section-title">备注信息</text>
      <view v-if="order.tasteTags.length" class="note-row"><text>口味　{{ order.tasteTags.join('、') }}</text></view>
      <view v-if="order.dietaryNotes" class="note-row"><text class="avoid">忌口　{{ order.dietaryNotes }}</text></view>
      <view v-if="order.specialRequests" class="note-row"><text>要求　{{ order.specialRequests }}</text></view>
    </view>

    <!-- 操作按钮 -->
    <view class="action-section" v-if="actionBtns.length > 0">
      <view
        v-for="btn in actionBtns"
        :key="btn.label"
        :class="['action-btn', btn.type]"
        @tap="btn.handler"
      >
        <text>{{ btn.label }}</text>
      </view>
    </view>
  </view>
  <Empty v-else-if="loadError" icon="order" :text="loadError"
    :action-text="canRetry ? '重新加载' : '查看订单列表'" @action="recover" />
  <view v-else class="order-loading">正在加载订单…</view>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { getOrderDetail, cancelOrder } from '@/api/order'
import { useCartStore } from '@/stores/cart'
import type { Dish, Order } from '@/types'
import { getDishesByIds } from '@/api/dish'
import { ApiError } from '@/utils/request'
import DishPhoto from '@/components/DishPhoto.vue'
import Empty from '@/components/Empty.vue'
import { formatMealLabel, statusLabels, summarizeItems } from '@/utils/order'

const order = ref<Order | null>(null)
const cartStore = useCartStore()
let orderId = 0
let pollTimer: ReturnType<typeof setTimeout> | undefined
let version = 0
let menuIds = ''
let visible = false
const dishById = ref<Record<number, Dish>>({})
const loadError = ref('')
const canRetry = ref(false)

const steps = [
  { key: 'pending', label: '待接单' },
  { key: 'preparing', label: '备菜中' },
  { key: 'cooking', label: '烹饪中' },
  { key: 'completed', label: '已完成' },
]

const stepIndex = computed(() => {
  if (!order.value) return -1
  if (order.value.status === 'cancelled') return -1
  return steps.findIndex(s => s.key === order.value!.status)
})

const mealLabel = computed(() => order.value
  ? formatMealLabel(order.value.mealDate, order.value.mealType)
  : '')

const lines = computed(() => {
  const items = order.value?.items || []
  return [...items.filter(i => !i.isExtra), ...items.filter(i => i.isExtra)]
    .map(i => ({ ...i, dish: dishById.value[i.dishId] }))
})
const summary = computed(() => summarizeItems(order.value?.items || []))

function openDish(dish?: Dish) {
  if (dish) uni.navigateTo({ url: '/pages/dish/detail?id=' + dish.id })
}

const actionBtns = computed(() => {
  if (!order.value) return []
  const btns: { label: string; type: string; handler: () => void }[] = []
  const s = order.value.status
  if (s === 'pending' || s === 'preparing') {
    btns.push({ label: '临时加菜', type: 'secondary', handler: handleAddExtra })
  }
  if (s === 'pending') {
    btns.push({ label: '撤销订单', type: 'danger', handler: handleCancel })
  }
  if (s === 'completed') {
    btns.push({ label: '再来一单', type: 'primary', handler: handleReorder })
  }
  return btns
})

onLoad((query) => {
  orderId = Number(query?.id)
})

onShow(() => {
  visible = true
  menuIds = ''
  loadDetail()
})
onHide(stopPoll)
onUnload(stopPoll)

// 订单按下单时的菜名展示。缩略图和食谱取当前菜单，另行加载，失败不阻塞查单。
async function loadMenu(data: Order) {
  const ids = [...new Set(data.items.map(i => i.dishId).filter(Boolean))]
  const key = ids.join(',')
  if (!key || menuIds === key) return
  menuIds = key
  try {
    const dishes = await getDishesByIds(ids, false)
    if (visible && key === menuIds) dishById.value = Object.fromEntries(dishes.map(d => [d.id, d]))
  } catch { /* 图片加载失败时保留原单信息，重新打开页面时再请求 */ }
}

async function loadDetail() {
  clearTimeout(pollTimer)
  const current = ++version
  loadError.value = ''
  canRetry.value = false
  if (!Number.isSafeInteger(orderId) || orderId <= 0) {
    loadError.value = '订单不存在'
    return
  }
  try {
    const data = await getOrderDetail(orderId, false)
    if (current !== version) return
    order.value = data
    loadMenu(data)
  } catch (error) {
    if (current !== version) return
    if (error instanceof ApiError && [403, 404].includes(error.code)) {
      order.value = null
      loadError.value = '订单不存在或无权查看'
    } else if (!order.value) {
      loadError.value = error instanceof Error ? error.message : '订单加载失败'
      canRetry.value = true
    }
  }
  // 等本次请求结束再调度，避免慢请求覆盖刚撤销或已完成的订单。
  if (visible && order.value && !['completed', 'cancelled'].includes(order.value.status)) {
    pollTimer = setTimeout(loadDetail, 5000)
  }
}

function recover() {
  if (canRetry.value) loadDetail()
  else uni.switchTab({ url: '/pages/order/list' })
}

function stopPoll() {
  visible = false
  version++
  clearTimeout(pollTimer)
}

function handleAddExtra() {
  if (!order.value) return
  cartStore.enterExtraMode(order.value)
}

async function handleCancel() {
  uni.showModal({
    title: '确认撤销',
    content: '确定要撤销这个订单吗？',
    confirmText: '确定撤销',
    confirmColor: '#FF4D4F',
    success: async (res) => {
      if (res.confirm) {
        try {
          await cancelOrder(orderId)
          uni.showToast({ title: '订单已取消', icon: 'success' })
          loadDetail()
        } catch (e: any) {
          const msg = e?.message || '撤销失败'
          if (msg.includes('已接单') || msg.includes('已开始')) {
            uni.showToast({ title: '订单已被接单，无法撤销', icon: 'none', duration: 2000 })
          } else {
            uni.showToast({ title: msg, icon: 'none' })
          }
          loadDetail()
        }
      }
    }
  })
}

function handleReorder() {
  if (order.value) cartStore.reorder(order.value.items)
}
</script>

<style lang="scss" scoped>
.detail-page {
  min-height: 100vh;
  background: var(--bg-page);
  padding: 26rpx 26rpx calc(170rpx + env(safe-area-inset-bottom));
}

/* 进度条 */
.progress-section {
  background: var(--bg-card);
  padding: var(--spacing-xl) var(--spacing-lg);
  margin-bottom: 22rpx;
}

.progress-bar {
  display: flex;
  justify-content: space-between;
  position: relative;
  margin-bottom: var(--spacing-lg);

  &::before {
    content: '';
    position: absolute;
    top: 12rpx;
    left: 10%;
    right: 10%;
    height: 4rpx;
    background: var(--border-color);
  }
}

.step {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  position: relative;
  z-index: 1;
}

.step-dot {
  width: 24rpx;
  height: 24rpx;
  border-radius: 50%;
  background: var(--border-color);
  border: 4rpx solid #fff;
}

.step.done .step-dot { background: var(--color-primary); }
.step.current .step-dot {
  background: var(--color-primary);
  box-shadow: 0 0 0 6rpx rgba(190, 70, 26, 0.2);
}

.step-label {
  font-size: var(--font-xs);
  color: var(--text-secondary);
}
.step.done .step-label,
.step.current .step-label {
  color: var(--color-primary);
  font-weight: bold;
}

.current-status {
  text-align: center;
  font-size: var(--font-lg);
  font-weight: bold;
  color: var(--color-primary);
}

/* 通用Section */
.section {
  background: var(--bg-card);
  padding: var(--spacing-lg);
  margin-bottom: 22rpx;
}
.section-title {
  font-size: var(--font-md);
  font-weight: bold;
  margin-bottom: var(--spacing-md);
  display: block;
}

.info-row {
  font-size: var(--font-md);
  color: var(--text-regular);
  margin-bottom: 8rpx;
}

.order-loading { padding: 90rpx 0; text-align: center; color: var(--text-secondary); }
.dish-heading, .item-row { display: flex; align-items: center; }
.dish-heading { justify-content: space-between; font-weight: 600; margin-bottom: 16rpx; }
.total { font-size: var(--font-sm); color: var(--text-secondary); font-weight: 400; }
.item-row {
  gap: 16rpx;
  min-height: 104rpx;
  padding: 12rpx 0;
  border-top: 1rpx solid var(--border-color);
}
.item-photo { position: relative; flex: none; overflow: hidden; width: 76rpx; height: 76rpx; border-radius: 16rpx; }
.item-name { flex: 1; min-width: 0; font-size: var(--font-md); line-height: 1.45; overflow-wrap: anywhere; }
.item-qty { font-size: var(--font-md); color: var(--text-secondary); }
.recipe-link { color: var(--color-primary); font-size: var(--font-sm); margin-left: 12rpx; }
.extra-divider { margin: 14rpx 0; font-size: var(--font-xs); color: var(--text-secondary); }
.avoid { color: var(--color-danger); }

/* 备注 */
.note-row {
  font-size: var(--font-sm);
  color: var(--text-regular);
  margin-bottom: 12rpx;
  line-height: 1.5;
  word-break: break-all;
}

/* 操作区 */
.action-section {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: var(--spacing-lg);
  padding-bottom: calc(var(--spacing-lg) + env(safe-area-inset-bottom));
  background: var(--bg-card);
  display: flex;
  gap: var(--spacing-md);
  box-shadow: 0 -2rpx 10rpx rgba(0,0,0,0.05);
}
.action-btn {
  flex: 1;
  height: 88rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-md);
  font-weight: bold;
  &.primary, &.secondary { background: var(--color-primary); color: white; }
  &.danger { background: #f6f4f1; color: var(--text-secondary); order: -1; }
  &:active { opacity: 0.85; }
}
</style>
