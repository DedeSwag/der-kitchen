<template>
  <view v-if="receipt" class="receipt">
    <view class="receipt-mark">✓</view>
    <text class="receipt-title">{{ extraOrder ? '加菜成功' : '下单成功' }}</text>
    <text class="receipt-summary">{{ receipt.meal }} · {{ receipt.dishes }} 道菜 · {{ receipt.servings }} 份</text>
    <view class="receipt-link" role="button" @tap="showOrder">查看订单 #{{ receipt.id }}</view>
    <Confetti v-if="!extraOrder" />
  </view>
  <view v-else class="confirm-page" :class="{ sending: submitting }">
    <view v-if="extraOrder" class="section surface">
      <text class="section-title">订单 #{{ extraOrder.id }} · {{ formatMealLabel(extraOrder.mealDate, extraOrder.mealType) }}</text>
      <text class="extra-note">本次加菜沿用原单要求</text>
      <text v-if="extraOrder.tasteTags.length" class="extra-note">{{ extraOrder.tasteTags.join('、') }}</text>
      <text v-if="extraOrder.dietaryNotes" class="extra-note avoid">忌口 · {{ extraOrder.dietaryNotes }}</text>
      <text v-if="extraOrder.specialRequests" class="extra-note">备注 · {{ extraOrder.specialRequests }}</text>
    </view>
    <view v-else class="section surface">
      <picker :range="mealOptions" range-key="label" :value="mealIndex" @change="selectMeal">
        <view class="meal-select">
          <text>用餐时段</text>
          <view class="selected">{{ mealOptions[mealIndex].label }}<image class="icon" src="/static/icons/down.svg" /></view>
        </view>
      </picker>
    </view>

    <!-- 已选菜品 -->
    <view class="section surface">
      <text class="section-title">{{ extraOrder ? '本次加菜' : '已选菜品' }}</text>
      <view class="dish-list">
        <view v-for="item in cartStore.items" :key="item.dish.id" class="dish-item">
          <view class="dish-thumb">
            <DishPhoto :src="item.dish.thumbnailUrl" :fallback="item.dish.imageUrl" :label="item.dish.name" />
          </view>
          <text class="dish-name ellipsis-2">{{ item.dish.name }}</text>
          <view v-if="unavailableReason(item.dish)" class="unavailable">
            <text>{{ unavailableReason(item.dish) }}</text>
            <text class="remove" @tap="cartStore.removeDish(item.dish.id)">移除</text>
          </view>
          <DishQuantity v-else :dish="item.dish" />
        </view>
      </view>
      <view v-if="cartStore.items.length === 0" class="empty-hint">
        <text>请至少选择一道菜</text>
      </view>
    </view>

    <!-- 口味偏好 -->
    <view v-if="!extraOrder" class="section surface">
      <text class="section-title">口味偏好</text>
      <view class="tag-group">
        <view
          v-for="tag in flavorOptions"
          :key="tag"
          class="flavor-tag"
          :class="{ active: selectedFlavors.includes(tag) }"
          @tap="toggleFlavor(tag)"
        >
          <text>{{ tag }}</text>
        </view>
      </view>
    </view>

    <!-- 忌口说明 -->
    <view v-if="!extraOrder" class="section surface">
      <text class="section-title">忌口说明</text>
      <textarea
        v-model="avoidNote"
        class="note-input"
        placeholder="输入忌口，如：不要香菜..."
        :maxlength="200"
      />
    </view>

    <!-- 特殊要求 -->
    <view v-if="!extraOrder" class="section surface">
      <text class="section-title">特殊要求</text>
      <textarea
        v-model="specialNote"
        class="note-input"
        placeholder="输入特殊要求，如：软烂一点..."
        :maxlength="200"
      />
    </view>

    <!-- 提交按钮 -->
    <view class="submit-wrap">
      <text>共 {{ cartStore.items.length }} 道菜 · {{ cartStore.totalCount }} 份</text>
      <view class="submit-btn primary-action" :class="{ disabled: submitting || !cartStore.totalCount }" @tap="handleSubmit">
        <text>{{ submitting ? '提交中...' : (extraOrder ? '确认加菜' : '提交订单') }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import DishPhoto from '@/components/DishPhoto.vue'
import DishQuantity from '@/components/DishQuantity.vue'
import { ref, computed } from 'vue'
import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { unavailableReason, useCartStore } from '@/stores/cart'
import { useAppStore } from '@/stores/app'
import { createOrder, addOrderItems } from '@/api/order'
import { formatMealLabel, toMealRequest, mealOptions } from '@/utils/order'
import Confetti from '@/components/Confetti.vue'

const cartStore = useCartStore()
const extraOrder = cartStore.extraOrder
const appStore = useAppStore()

const selectedMeal = ref(appStore.selectedMealType)
const selectedFlavors = ref<string[]>([])
const avoidNote = ref('')
const specialNote = ref('')
const submitting = computed(() => cartStore.submitting)
const receipt = ref<{ id: number; meal: string; dishes: number; servings: number } | null>(null)
let redirectTimer: ReturnType<typeof setTimeout> | undefined
let redirecting = false
let visible = false

function stopRedirect() {
  visible = false
  clearTimeout(redirectTimer)
}

onShow(() => {
  visible = true
  if (receipt.value) showOrder()
})
onHide(stopRedirect)
onUnload(stopRedirect)

function showOrder() {
  if (!receipt.value || redirecting) return
  clearTimeout(redirectTimer)
  redirecting = true
  uni.redirectTo({
    url: `/pages/order/detail?id=${receipt.value.id}`,
    fail: () => {
      redirecting = false
      uni.showToast({ title: '请点击查看订单', icon: 'none' })
    },
  })
}

const unavailable = computed(() => cartStore.items.filter(item => unavailableReason(item.dish)))

const mealIndex = computed(() => mealOptions.findIndex(item => item.value === selectedMeal.value))
function selectMeal(event: { detail: { value: string | number } }) {
  selectedMeal.value = mealOptions[Number(event.detail.value)].value
  appStore.selectedMealType = selectedMeal.value
}

const flavorOptions = ['微辣', '不辣', '少油', '少盐', '清淡']

onLoad(() => {
  if (extraOrder) uni.setNavigationBarTitle({ title: '确认加菜' })
})

function toggleFlavor(tag: string) {
  const idx = selectedFlavors.value.indexOf(tag)
  if (idx >= 0) {
    selectedFlavors.value.splice(idx, 1)
  } else {
    if (tag === '微辣' || tag === '不辣') {
      selectedFlavors.value = selectedFlavors.value.filter(value => value !== '微辣' && value !== '不辣')
    }
    selectedFlavors.value.push(tag)
  }
}

async function handleSubmit() {
  if (submitting.value || receipt.value) return
  // 校验
  if (cartStore.items.length === 0) {
    uni.showToast({ title: '请至少选择一道菜', icon: 'none' })
    return
  }
  if (unavailable.value.length) {
    uni.showToast({ title: '请先移除不能点的菜品', icon: 'none' })
    return
  }
  if (!selectedMeal.value && !extraOrder) {
    uni.showToast({ title: '请选择用餐时段', icon: 'none' })
    return
  }

  try {
    receipt.value = await cartStore.checkout(async items => {
      if (extraOrder) {
        await addOrderItems(extraOrder.id, items)
        return extraOrder
      }
      return createOrder({
        ...toMealRequest(selectedMeal.value),
        items,
        tasteTags: selectedFlavors.value,
        dietaryNotes: avoidNote.value.trim(),
        specialRequests: specialNote.value.trim(),
      })
    })
    if (visible) redirectTimer = setTimeout(showOrder, 1000)
    else uni.showToast({ title: extraOrder ? '加菜成功' : '下单成功', icon: 'success' })
  } catch (e: any) {
    const msg = e?.message || '提交失败'
    const menuChanged = /下架|未上架|缺货|暂不做|不可用|不可点/.test(msg)
    if (menuChanged) appStore.menuVersion++
    if (!visible) {
      uni.showToast({ title: msg, icon: 'none' })
      return
    }
    if (menuChanged) {
      // 确认期间菜单可能变动，保留用户已选的其余菜品和备注。
      await cartStore.refreshDishes().catch(() => {})
      const names = unavailable.value.map(item => item.dish.name).join('、')
      uni.showModal({
        title: '部分菜品不可用',
        content: names ? `${names} 暂时不能点，请移除后重新提交。` : msg,
        showCancel: false,
      })
    } else if (extraOrder && e?.code === 409) {
      uni.showModal({
        title: '订单状态已变更',
        content: '这笔订单已不能加菜，是否结束加菜并查看订单？',
        confirmText: '查看订单',
        success: ({ confirm }) => {
          if (!confirm) return
          cartStore.clear()
          uni.redirectTo({ url: `/pages/order/detail?id=${extraOrder.id}` })
        },
      })
    } else {
      uni.showToast({ title: msg, icon: 'none' })
    }
  }
}
</script>

<style lang="scss" scoped>
.receipt { display: flex; flex-direction: column; align-items: center; padding: 18vh 32rpx 40rpx; }
.receipt-mark {
  display: flex; align-items: center; justify-content: center;
  width: 116rpx; height: 116rpx; border-radius: 50%; background: #e6f3e9;
  color: var(--color-success); font-size: 64rpx; font-weight: 600;
}
.receipt-title { font-size: 42rpx; font-weight: 600; margin-top: 34rpx; }
.receipt-summary { color: var(--text-regular); margin-top: 18rpx; }
.receipt-link { color: var(--color-primary); margin-top: 34rpx; line-height: 88rpx; padding: 0 32rpx; }
.sending { pointer-events: none; }
.confirm-page { padding: 24rpx 26rpx calc(168rpx + env(safe-area-inset-bottom)); }
.section { margin-bottom: 20rpx; padding: 28rpx; }
.section-title, .meal-select { font-size: 30rpx; font-weight: 600; }
.section-title { display: block; margin-bottom: 20rpx; }
.meal-select, .selected, .dish-item, .submit-wrap { display: flex; align-items: center; }
.meal-select, .submit-wrap { justify-content: space-between; }
.selected { color: var(--color-primary); gap: 10rpx; }
.selected .icon { width: 32rpx; height: 32rpx; }
.dish-item { gap: 14rpx; }
.dish-item + .dish-item { margin-top: 12rpx; }
.dish-thumb { position: relative; overflow: hidden; flex: none; width: 84rpx; height: 84rpx; border-radius: 16rpx; }
.dish-name { flex: 1; }
.unavailable { color: var(--text-secondary); font-size: var(--font-sm); }
.remove { display: inline-block; padding: 24rpx 12rpx 24rpx 24rpx; color: var(--color-danger); }
.extra-note { display: block; overflow-wrap: anywhere; line-height: 1.7; }
.extra-note.avoid { color: var(--color-danger); }
.extra-note, .empty-hint { font-size: var(--font-sm); color: var(--text-secondary); }
.tag-group { display: flex; flex-wrap: wrap; gap: 12rpx; }
.flavor-tag {
  padding: 0 22rpx; line-height: 68rpx; font-size: 26rpx; border-radius: 18rpx;
  background: #f6f4f1; color: var(--text-regular); border: 2rpx solid transparent;
  &.active { background: var(--color-primary-light); color: var(--color-primary); border-color: currentColor; }
}
.note-input { background: var(--bg-page); padding: 16rpx; width: 100%; height: 120rpx; border-radius: var(--radius-md); font-size: var(--font-md); line-height: 1.55; box-sizing: border-box; }
.submit-wrap {
  position: fixed; z-index: 5; bottom: 0; left: 0; right: 0; background: white; font-weight: 600;
  border-top: 1rpx solid var(--border-color); padding: 18rpx 32rpx calc(18rpx + env(safe-area-inset-bottom));
}
.submit-btn { min-width: 268rpx; }
</style>
