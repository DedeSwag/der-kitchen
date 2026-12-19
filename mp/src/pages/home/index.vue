<template>
  <view class="home-page">
    <!-- 网络异常提示 -->
    <NetworkBar @retry="refresh" />

    <view class="header-section">
      <view v-if="cartStore.extraOrder" class="extra-mode-banner">
        <text>正在为订单 #{{ cartStore.extraOrder.id }} 加菜</text>
        <text class="cancel-extra" @tap="cartStore.clear()">取消加菜</text>
      </view>
      <template v-else>
        <view class="date">
          <view class="brand"><image class="icon" src="/static/icons/chef.svg" /></view>
          <view>
            <text class="day">{{ dateText }}</text>
            <text class="weekday">{{ weekday }}</text>
          </view>
        </view>
        <picker mode="selector" :range="mealOptions" range-key="label" :value="mealIndex" @change="selectMeal">
          <view class="meal-picker">
            {{ mealOptions[mealIndex].label }}
            <image src="/static/icons/down.svg" class="icon" />
          </view>
        </picker>
      </template>
    </view>

    <scroll-view scroll-x class="category-scroll" :show-scrollbar="false">
      <view class="category-tabs">
        <view
          v-for="cat in categoryList"
          :key="cat.id"
          class="cat-tab"
          :class="{ active: activeCategoryId === cat.id }"
          @tap="switchCategory(cat.id)"
        >
          <text>{{ cat.name }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 骨架屏 -->
    <Skeleton v-if="loading && allDishes.length === 0" />

    <!-- 菜品列表 -->
    <view v-else class="dish-grid">
      <DishCard
        v-for="dish in filteredDishes"
        :key="dish.id"
        :dish="dish"
      />
    </view>

    <!-- 空状态 -->
    <Empty
      v-if="!loading && allDishes.length > 0 && filteredDishes.length === 0"
      text="该分类暂无菜品"
    />
    <Empty
      v-if="!loading && loadError"
      :text="loadError"
      :action-text="userStore.token ? '重新加载' : '重新登录'"
      @action="refresh"
    />
    <Empty
      v-else-if="!loading && allDishes.length === 0"
      text="暂无菜品"
    />

    <!-- 购物车浮层 -->
    <CartBar />
  </view>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useAppStore } from '@/stores/app'
import { useCartStore } from '@/stores/cart'
import { useUserStore } from '@/stores/user'
import { getCategories } from '@/api/category'
import { getDishes } from '@/api/dish'
import { useFavoritesStore } from '@/stores/favorites'
import { mealOptions } from '@/utils/order'
import type { Dish } from '@/types'
import DishCard from '@/components/DishCard.vue'
import CartBar from '@/components/CartBar.vue'
import Skeleton from '@/components/Skeleton.vue'
import Empty from '@/components/Empty.vue'
import NetworkBar from '@/components/NetworkBar.vue'

const appStore = useAppStore()
const cartStore = useCartStore()
const userStore = useUserStore()

const favorites = useFavoritesStore()
const dateText = ref('')
const weekday = ref('')
const mealIndex = computed(() => mealOptions.findIndex(item => item.value === appStore.selectedMealType))

function selectMeal(event: { detail: { value: string | number } }) {
  appStore.selectedMealType = mealOptions[Number(event.detail.value)].value
}

// 分类
const categoryList = ref<({ id: number; name: string })[]>([])
const activeCategoryId = ref<number>(0) // 0 = 全部

// 菜品
const allDishes = ref<Dish[]>([])
const loading = ref(true)
const loadError = ref('')

const filteredDishes = computed(() => {
  if (activeCategoryId.value === 0) return allDishes.value
  return allDishes.value.filter(d => d.categoryId === activeCategoryId.value)
})

function switchCategory(id: number) {
  activeCategoryId.value = id
  uni.pageScrollTo({ scrollTop: 0, duration: 0 })
}

async function loadCategories() {
  try {
    const list = await getCategories()
    categoryList.value = [{ id: 0, name: '全部' }, ...list]
  } catch { /* 忽略 */ }
}

async function refresh() {
  const now = new Date()
  dateText.value = `${now.getMonth() + 1} 月 ${now.getDate()} 日`
  weekday.value = '星期' + '日一二三四五六'[now.getDay()]
  loading.value = true
  loadError.value = ''
  try {
    await userStore.silentLogin()
    if (!categoryList.value.length) loadCategories()
    favorites.refresh().catch(() => {})
    allDishes.value = await getDishes()
    cartStore.syncDishes(allDishes.value, true)
  } catch (error) {
    if (!allDishes.value.length) {
      loadError.value = error instanceof Error ? error.message : '登录失败，请重试'
    }
  } finally {
    loading.value = false
  }
}

onShow(refresh)
</script>

<style lang="scss" scoped>
.home-page { min-height: 100vh; padding-bottom: calc(168rpx + env(safe-area-inset-bottom)); }
.header-section, .date, .extra-mode-banner, .meal-picker { display: flex; align-items: center; }
.header-section { padding: 20rpx 32rpx 12rpx; justify-content: space-between; background: white; }
.date { gap: 18rpx; }
.brand { display: flex; align-items: center; justify-content: center; width: 78rpx; height: 78rpx; border-radius: 26rpx; background: var(--color-primary); }
.brand .icon { width: 52rpx; height: 52rpx; }
.day, .weekday { display: block; }
.day { font-weight: 650; font-size: 34rpx; }
.weekday { color: var(--text-secondary); font-size: var(--font-xs); margin-top: 2rpx; }
.meal-picker, .cancel-extra {
  background: var(--color-primary-light); color: var(--color-primary);
  border-radius: 22rpx; padding: 0 22rpx; font-size: 28rpx; font-weight: 600; line-height: 80rpx; gap: 10rpx;
}
.meal-picker .icon { width: 32rpx; height: 32rpx; }
.extra-mode-banner { width: 100%; justify-content: space-between; font-weight: 600; }
.category-scroll {
  display: block; position: sticky; top: var(--window-top, 0px); z-index: 5;
  background: white; white-space: nowrap; border-bottom: 1rpx solid var(--border-color);
}
.category-tabs { display: inline-flex; min-width: 100%; padding: 0 20rpx; justify-content: space-between; }
.cat-tab {
  position: relative; padding: 0 16rpx; text-align: center; line-height: 90rpx; min-width: 96rpx; color: var(--text-secondary);
  &.active { color: var(--color-primary); font-weight: 600; }
  &.active::after { content: ''; position: absolute; left: 50%; bottom: 0; transform: translateX(-50%); width: 48rpx; height: 6rpx; border-radius: 6rpx; background: currentColor; }
}
.dish-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); padding: 26rpx; gap: 22rpx; }
</style>
