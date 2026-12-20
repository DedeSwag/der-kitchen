<template>
  <view v-if="cartStore.totalCount > 0" class="cart-bar" :class="{ 'on-tab': onTab }" @tap="showDetail = true">
    <view class="cart-left">
      <image class="icon" src="/static/icons/bag.svg" />
      <text class="cart-text">{{ cartStore.items.length }} 道菜 · {{ cartStore.totalCount }} 份</text>
    </view>
    <view class="cart-btn" @tap.stop="goConfirm">
      <text>{{ confirmLabel }}</text><image class="icon" src="/static/icons/arrow.svg" />
    </view>
  </view>

  <!-- 已选菜品半屏弹窗 -->
  <view v-if="showDetail" class="cart-popup-mask" @tap="showDetail = false">
    <view class="cart-popup" :class="{ 'on-tab': onTab }" @tap.stop>
      <view class="popup-header">
        <text class="popup-title">已选菜单</text>
        <text class="popup-clear" @tap="handleClear">清空</text>
      </view>
      <scroll-view scroll-y class="popup-list">
        <view v-for="item in cartStore.items" :key="item.dish.id" class="popup-item">
          <view class="item-img">
            <DishPhoto :src="item.dish.thumbnailUrl" :fallback="item.dish.imageUrl" :label="item.dish.name" lazy />
          </view>
          <text class="item-name ellipsis-2">{{ item.dish.name }}</text>
          <view v-if="unavailableReason(item.dish)" class="item-qty">
            <text class="footer-summary">{{ unavailableReason(item.dish) }} ×{{ item.quantity }}</text>
            <text class="remove-item" @tap="cartStore.removeDish(item.dish.id)">移除</text>
          </view>
          <DishQuantity v-else :dish="item.dish" />
        </view>
      </scroll-view>
      <view class="popup-footer">
        <text class="footer-summary">共 {{ cartStore.items.length }} 道菜，{{ cartStore.totalCount }} 份</text>
        <view class="cart-btn" @tap="goConfirm"><text>{{ confirmLabel }}</text><image class="icon" src="/static/icons/arrow.svg" /></view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
defineOptions({ options: { styleIsolation: 'apply-shared' } })
import DishPhoto from './DishPhoto.vue'
import DishQuantity from './DishQuantity.vue'
import { computed, ref, watch } from 'vue'
import { unavailableReason, useCartStore } from '@/stores/cart'

defineProps<{ onTab?: boolean }>()
const cartStore = useCartStore()
const showDetail = ref(false)
const confirmLabel = computed(() => cartStore.submitting ? '提交中…' : cartStore.extraOrder ? '核对加菜' : '确认菜单')

watch(() => cartStore.totalCount, count => {
  if (!count) showDetail.value = false
})

function goConfirm() {
  if (cartStore.submitting) return
  if (cartStore.items.some(item => unavailableReason(item.dish))) {
    showDetail.value = true
    uni.showToast({ title: '请先移除不能点的菜品', icon: 'none' })
    return
  }
  showDetail.value = false
  uni.navigateTo({ url: '/pages/order/confirm' })
}

async function handleClear() {
  const { confirm } = await uni.showModal({
    title: '清空已选菜单？',
    content: `将移除已选的 ${cartStore.items.length} 道菜，共 ${cartStore.totalCount} 份。`,
    confirmText: '清空',
    confirmColor: '#b64135',
  })
  if (confirm) cartStore.items = []
}
</script>

<style lang="scss" scoped>
.cart-bar, .cart-left, .cart-btn, .popup-header, .popup-item, .item-qty, .popup-footer { display: flex; align-items: center; }
.cart-bar, .popup-header, .popup-footer, .popup-item { justify-content: space-between; }
.cart-bar {
  position: fixed; bottom: calc(var(--window-bottom, 0px) + env(safe-area-inset-bottom) + 18rpx); left: 26rpx; right: 26rpx; z-index: 20;
  background: #302a26; color: white; padding: 12rpx 12rpx 12rpx 32rpx; border-radius: 32rpx;
  box-shadow: 0 8rpx 24rpx #30190920;
}
/* 原生底部导航已经占用了安全区，详情页才需要再次避让。 */
.cart-bar.on-tab { bottom: calc(var(--window-bottom, 0px) + 18rpx); }
.cart-left { gap: 16rpx; font-weight: 500; }
.cart-btn {
  justify-content: center; gap: 10rpx; color: white; background: var(--color-primary); font-weight: 600;
  border-radius: 22rpx; padding: 0 30rpx; height: 86rpx;
  .icon { width: 34rpx; height: 34rpx; }
  &:active { background: var(--color-primary-dark); }
}
.cart-popup-mask {
  position: fixed; top: 0; left: 0; right: 0; bottom: var(--window-bottom, 0px); z-index: 99;
  background: rgba(38,26,18,.38); display: flex; align-items: flex-end;
}
.cart-popup { width: 100%; background: white; border-radius: 36rpx 36rpx 0 0; padding: 8rpx 32rpx calc(16rpx + env(safe-area-inset-bottom)); }
.cart-popup.on-tab { padding-bottom: 16rpx; }
.popup-header, .popup-footer { min-height: 112rpx; }
.popup-title { font-size: 34rpx; font-weight: 600; }
.popup-clear, .remove-item { color: var(--color-primary); line-height: 88rpx; font-size: var(--font-sm); }
.popup-list { max-height: 48vh; }
.popup-item { min-height: 110rpx; border-top: 1rpx solid var(--border-color); }
.item-img { position: relative; flex: none; width: 76rpx; height: 76rpx; border-radius: 16rpx; overflow: hidden; margin-right: 16rpx; }
.item-name { flex: 1; min-width: 0; font-weight: 500; line-height: 1.45; }
.item-qty { gap: 20rpx; }
.popup-footer { padding-top: 12rpx; border-top: 1rpx solid var(--border-color); }
.footer-summary { font-size: var(--font-sm); color: var(--text-secondary); }
</style>
