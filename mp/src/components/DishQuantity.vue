<template>
  <view class="qty-row" @tap.stop>
    <view v-if="quantity" class="qty-btn minus" role="button" :aria-label="dish.name + '减一份'" @tap.stop="cart.minusDish(dish.id)">
      <view class="symbol" />
    </view>
    <text v-if="quantity" class="qty-num">{{ quantity }}</text>
    <view v-if="!reason" class="qty-btn plus" :class="{ disabled: quantity >= maxQuantity }"
      role="button" :aria-label="dish.name + '加一份'" @tap.stop="cart.addDish(dish)">
      <view class="symbol" />
    </view>
    <text v-else class="stock-tag">{{ reason }}</text>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useCartStore, unavailableReason, MAX_QUANTITY as maxQuantity } from '@/stores/cart'
import type { Dish } from '@/types'

const props = defineProps<{ dish: Dish }>()
const cart = useCartStore()
const quantity = computed(() => cart.getQuantity(props.dish.id))
const reason = computed(() => unavailableReason(props.dish))
</script>

<style scoped lang="scss">
.qty-row, .qty-btn, .symbol { display: flex; align-items: center; justify-content: center; }
.qty-btn { height: 88rpx; width: 84rpx; }
.symbol {
  width: 56rpx; height: 56rpx; border-radius: 50%; background: var(--color-primary); color: white; position: relative;
  &::before, &::after { content: ''; position: absolute; width: 25rpx; height: 4rpx; border-radius: 4rpx; background: currentColor; }
}
.plus .symbol::after { transform: rotate(90deg); }
.minus .symbol { background: var(--color-primary-light); color: var(--color-primary); }
.disabled .symbol { background: #c4b9b0; }
.qty-btn:active .symbol { transform: scale(.9); }
.qty-num { font-size: 28rpx; color: var(--text-primary); font-weight: 600; min-width: 26rpx; text-align: center; }
.stock-tag { font-size: var(--font-xs); color: var(--text-secondary); padding: 0 16rpx; line-height: 88rpx; white-space: nowrap; }
</style>
