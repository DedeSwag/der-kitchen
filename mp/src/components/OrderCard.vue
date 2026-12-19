<template>
  <view class="order-card surface" @tap="goDetail">
    <view class="card-header">
      <text class="meal-type">{{ mealLabel }}</text>
      <view class="status-tag" :class="order.status">
        <text>{{ statusLabels[order.status] }}</text>
      </view>
    </view>
    <view class="card-body">
      <text class="dishes-summary ellipsis-2">{{ dishesSummary }}</text>
      <text class="order-time">订单 #{{ order.id }} · {{ order.createTime.slice(0, 16).replace('T', ' ') }}</text>
    </view>
    <view class="card-footer">
      <view class="btn-secondary" @tap.stop="goDetail"><text>查看详情</text></view>
      <view v-if="canAddExtra" class="btn-secondary" @tap.stop="handleAddExtra"><text>临时加菜</text></view>
      <view v-if="order.status === 'completed'" class="btn-primary" @tap.stop="cartStore.reorder(order.items)"><text>再来一单</text></view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useCartStore } from '@/stores/cart'
import type { Order } from '@/types'
import { formatMealLabel, statusLabels } from '@/utils/order'

defineOptions({ options: { styleIsolation: 'apply-shared' } })
const props = defineProps<{ order: Order }>()
const cartStore = useCartStore()

const mealLabel = computed(() => formatMealLabel(props.order.mealDate, props.order.mealType))

const dishesSummary = computed(() => {
  if (!props.order.items?.length) return '暂无菜品信息'
  const first2 = props.order.items.slice(0, 2).map(i => `${i.dishName}×${i.quantity}`)
  const rest = props.order.items.length > 2 ? `等${props.order.items.length}道` : ''
  return first2.join('、') + rest
})

const canAddExtra = computed(() => ['pending', 'preparing'].includes(props.order.status))

function goDetail() {
  uni.navigateTo({ url: `/pages/order/detail?id=${props.order.id}` })
}

function handleAddExtra() {
  cartStore.enterExtraMode(props.order)
  uni.switchTab({ url: '/pages/home/index' })
}
</script>

<style scoped lang="scss">
.order-card { padding: 28rpx 30rpx; margin: 22rpx 26rpx; }
.card-header, .card-footer { display: flex; justify-content: space-between; align-items: center; }
.meal-type { font-size: 32rpx; font-weight: 600; }
.card-body { padding: 20rpx 0 24rpx; line-height: 1.6; }
.order-time { display: block; margin-top: 8rpx; font-size: var(--font-xs); color: var(--text-secondary); }
.card-footer { gap: 20rpx; justify-content: flex-end; border-top: 1rpx solid var(--border-color); padding-top: 20rpx; }
.btn-secondary, .btn-primary {
  font-size: 26rpx; line-height: 72rpx; padding: 0 28rpx; border-radius: 18rpx;
  &:active { opacity: .75; }
}
.btn-secondary { color: var(--text-regular); background: #f6f4f1; }
.btn-secondary + .btn-secondary { background: var(--color-primary-light); color: var(--color-primary); }
.btn-primary { background: var(--color-primary); color: white; }
</style>
