<template>
  <view class="home-page">
    <!-- 网络异常提示 -->
    <NetworkBar @retry="refresh" />

    <view class="header-section">
      <view v-if="cartStore.extraOrder" class="extra-mode-banner">
        <text>正在为订单 #{{ cartStore.extraOrder.id }} 加菜</text>
        <text class="cancel-extra" @tap="cartStore.exitExtraMode()">取消加菜</text>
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

    <view class="search-row">
      <view class="search-box">
        <view class="lens" />
        <input v-model="keyword" class="search-input" type="text" placeholder="搜菜名、食材或地名" :maxlength="50"
          confirm-type="search" @confirm="search" />
        <text v-if="keyword" class="clear" role="button" aria-label="清空搜索" @tap="clearSearch">×</text>
        <text class="submit" role="button" @tap="search">搜索</text>
      </view>
      <picker mode="selector" :range="times" range-key="label" :value="timeIndex" @change="selectTime">
        <view class="time" :class="{ applied: timeIndex }">
          {{ times[timeIndex].label }}<image src="/static/icons/down.svg" class="icon" />
        </view>
      </picker>
    </view>
    <view class="filters">
      <view class="category-row">
        <scroll-view scroll-x class="category-scroll" :show-scrollbar="false" :scroll-into-view="categoryAnchor">
          <view id="cat-start" class="category-tabs">
            <view v-for="cat in menuOptions" :id="'cat-' + cat.id" :key="cat.id" class="cat-tab"
              :class="{ active: categoryId === cat.id }" @tap="setCategory(cat.id)">{{ cat.name }}</view>
          </view>
        </scroll-view>
        <view v-if="showTop" class="back-top" role="button" aria-label="回到顶部搜索菜品" @tap="backToTop">
          <image src="/static/icons/down.svg" class="icon" />顶部
        </view>
      </view>
      <view v-if="cuisines.length" class="cuisine-row" :class="{ expanded }">
        <scroll-view :scroll-x="!expanded" :scroll-y="expanded" class="cuisine-scroll" :show-scrollbar="false"
          :scroll-into-view="cuisineAnchor">
          <view id="cui-start" class="cuisine-tabs">
            <view v-for="c in cuisineOptions" :id="'cui-' + c.id" :key="c.id" class="cui-tab"
              :class="{ active: cuisineId === c.id }" @tap="setCuisine(c.id)">{{ c.name }}</view>
          </view>
        </scroll-view>
        <view v-if="cuisines.length > 4" class="expand-cuisines" role="button"
          :aria-label="expanded ? '收起菜系' : '展开全部菜系'" :aria-expanded="expanded" @tap="expanded = !expanded">
          <image class="icon" src="/static/icons/down.svg" />
        </view>
      </view>
    </view>

    <view v-if="filtered" class="results">
      <view class="result-top">
        <view class="result-title">
          <text class="result-label">{{ filterLabel }}</text>
          <text v-if="!loading || dishes.length" class="result-count">{{ total }} 道</text>
        </view>
        <text class="reset" role="button" @tap="reset">重置筛选</text>
      </view>
      <text v-if="guide" class="guide">{{ guide }}</text>
    </view>
    <Skeleton v-if="loading && !dishes.length" />
    <view v-else-if="dishes.length" class="dish-grid">
      <DishCard v-for="(dish, index) in dishes" :key="dish.id" :dish="dish" :lazy="index >= 4" />
    </view>
    <Empty v-if="!loading && loadError && !dishes.length" :text="loadError"
      :action-text="userStore.token ? '重新加载' : '重新登录'" @action="refresh" />
    <Empty v-else-if="!loading && !dishes.length" :text="filtered ? '没有符合条件的菜品' : '暂无菜品'"
      :action-text="filtered ? '查看全部菜品' : ''" @action="reset" />
    <view v-if="dishes.length" class="more" @tap="nextPage">
      {{ loading ? '加载中…' : loadError ? '加载失败，点击重试' : hasMore ? '继续加载' : '已展示全部 ' + total + ' 道菜' }}
    </view>
    <CartBar on-tab />
  </view>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { onShow, onReachBottom, onPullDownRefresh, onPageScroll } from '@dcloudio/uni-app'
import { useAppStore } from '@/stores/app'
import { useCartStore } from '@/stores/cart'
import { useUserStore } from '@/stores/user'
import { getCategories } from '@/api/category'
import { getDishPage } from '@/api/dish'
import { useFavoritesStore } from '@/stores/favorites'
import { mealDay, mealOptions } from '@/utils/order'
import type { Category, Dish } from '@/types'
import DishCard from '@/components/DishCard.vue'
import CartBar from '@/components/CartBar.vue'
import Skeleton from '@/components/Skeleton.vue'
import Empty from '@/components/Empty.vue'
import NetworkBar from '@/components/NetworkBar.vue'

const appStore = useAppStore()
const cartStore = useCartStore()
const userStore = useUserStore()

const favorites = useFavoritesStore()
const now = ref(new Date())
const selectedDate = computed(() => mealDay(appStore.selectedMealType, now.value))
const dateText = computed(() => (selectedDate.value.getMonth() + 1) + ' 月 ' + selectedDate.value.getDate() + ' 日')
const weekday = computed(() => '星期' + '日一二三四五六'[selectedDate.value.getDay()])
const mealIndex = computed(() => mealOptions.findIndex(item => item.value === appStore.selectedMealType))

function selectMeal(event: { detail: { value: string | number } }) {
  appStore.selectedMealType = mealOptions[Number(event.detail.value)].value
}

const categories = ref<Category[]>([])
const cuisines = ref<Category[]>([])
const menuOptions = computed(() => [{ id: 0, name: '全部' }, ...categories.value])
const cuisineOptions = computed(() => [{ id: 0, name: '全部菜系' }, ...cuisines.value])
const keyword = ref('')
const query = ref('')
const categoryId = ref(0)
const cuisineId = ref(0)
const expanded = ref(false)
const showTop = ref(false)
let lastExtraId: number | undefined

onPageScroll(({ scrollTop }) => {
  showTop.value = scrollTop > 440
})
function backToTop() {
  uni.pageScrollTo({ scrollTop: 0, duration: 200 })
}

// 让选中项左边保留附近的选项，常用菜系间切换时「全部」仍可直接点击。
function anchor(options: { id: number }[], id: number) {
  const index = options.findIndex(option => option.id === id)
  return index > 2 ? options[index - 2]?.id : 'start'
}
const categoryAnchor = computed(() => 'cat-' + anchor(menuOptions.value, categoryId.value))
const cuisineAnchor = ref('')
// 收起网格后再定位，避免按换行前的横坐标滚动。
watch([expanded, cuisineId, cuisines], () => {
  cuisineAnchor.value = expanded.value ? '' : 'cui-' + anchor(cuisineOptions.value, cuisineId.value)
}, { flush: 'post' })
const times = [
  { label: '不限用时', minutes: 0 },
  ...[15, 30, 45, 60, 90].map(n => ({ label: n + '分钟内', minutes: n })),
]
const timeIndex = ref(0)
const dishes = ref<Dish[]>([])
const loading = ref(true)
const loadError = ref('')
const total = ref(0)
const pageSize = 20
const pageNum = ref(0)
let revision = 0
let refreshedAt = 0
let menuVersion = -1
const hasMore = computed(() => pageNum.value * pageSize < total.value && dishes.value.length < total.value)
const category = computed(() => categories.value.find(c => c.id === categoryId.value))
const cuisine = computed(() => cuisines.value.find(c => c.id === cuisineId.value))
const filterLabel = computed(() => {
  const term = query.value
  const label = (name?: string) => name && !term.includes(name) ? name : ''
  return [term && '“' + term + '”', label(cuisine.value?.name), label(category.value?.name),
    timeIndex.value ? times[timeIndex.value].label : ''].filter(Boolean).join(' · ')
})
const filtered = computed(() => !!filterLabel.value)
const guide = computed(() => cuisine.value?.description || category.value?.description)

function selectTime(e: { detail: { value: string | number } }) {
  timeIndex.value = Number(e.detail.value)
  search()
}

function setCategory(id: number) {
  categoryId.value = id
  search()
}

function setCuisine(id: number) {
  cuisineId.value = id
  search()
}

function clearSearch() {
  keyword.value = ''
  search()
}

function reset() {
  categoryId.value = 0
  cuisineId.value = 0
  timeIndex.value = 0
  clearSearch()
}

function search() {
  expanded.value = false
  query.value = keyword.value.trim()
  uni.pageScrollTo({ scrollTop: 0, duration: 0 })
  loadPage(1)
}

// 切换筛选后忽略上一次请求，避免旧菜品混入当前菜单。
async function loadPage(page: number) {
  const version = ++revision
  loading.value = true
  loadError.value = ''
  if (page === 1) {
    pageNum.value = 0
    dishes.value = []
    total.value = 0
  }
  try {
    const result = await getDishPage({
      pageNum: page, pageSize,
      ...(categoryId.value && { categoryId: categoryId.value }),
      ...(cuisineId.value && { cuisineId: cuisineId.value }),
      ...(timeIndex.value && { maxCookingTime: times[timeIndex.value].minutes }),
      ...(query.value && { keyword: query.value }),
    })
    if (version !== revision) return
    pageNum.value = page
    total.value = result.total
    const seen = new Set(dishes.value.map(d => d.id))
    dishes.value.push(...result.records.filter(d => !seen.has(d.id)))
    cartStore.syncDishes(result.records)
  } catch (error) {
    if (version === revision) loadError.value = error instanceof Error ? error.message : '菜单加载失败'
  } finally {
    if (version === revision) loading.value = false
  }
}

function nextPage() {
  if (!loading.value && hasMore.value) loadPage(pageNum.value + 1)
}

async function refresh() {
  const version = ++revision
  loading.value = true
  loadError.value = ''
  expanded.value = false
  try {
    await userStore.silentLogin()
    favorites.refresh().catch(() => {})
    cartStore.refreshDishes().catch(() => {})
    const [menu, styles] = await Promise.all([getCategories(), getCategories('cuisine')])
    if (version !== revision) return
    categories.value = menu
    cuisines.value = styles
    if (!category.value) categoryId.value = 0
    if (!cuisine.value) cuisineId.value = 0
    menuVersion = appStore.menuVersion
    refreshedAt = Date.now()
    await loadPage(1)
  } catch (error) {
    if (version !== revision) return
    loadError.value = error instanceof Error ? error.message : '登录失败，请重试'
    loading.value = false
  }
}

onShow(() => {
  // 进入加菜时显示目标订单，食谱返回时仍停在原来的菜品位置。
  const extraId = cartStore.extraOrder?.id
  if (extraId && extraId !== lastExtraId) uni.pageScrollTo({ scrollTop: 0, duration: 0 })
  lastExtraId = extraId
  now.value = new Date()
  // 查看详情后保留翻页位置，长时间离开或下拉时完整刷新。
  if (!userStore.token || loadError.value || menuVersion !== appStore.menuVersion || Date.now() - refreshedAt > 300000) refresh()
  else cartStore.refreshDishes().catch(() => {})
})
onReachBottom(nextPage)
onPullDownRefresh(async () => {
  try { await refresh() } finally { uni.stopPullDownRefresh() }
})
</script>

<style lang="scss" scoped>
.home-page { min-height: 100vh; padding-bottom: 152rpx; }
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
.search-row, .search-box, .time, .result-top { display: flex; align-items: center; }
.search-row { padding: 16rpx 28rpx 0; background: white; gap: 14rpx; }
.search-box, .time { border-radius: 24rpx; background: var(--bg-page); height: 76rpx; }
.search-box { flex: 1; min-width: 0; padding-left: 26rpx; gap: 14rpx; }
.lens { position: relative; width: 26rpx; height: 26rpx; border: 3rpx solid var(--text-secondary); border-radius: 50%; margin-right: 4rpx; flex: none; }
.lens::after { position: absolute; content: ''; width: 12rpx; height: 3rpx; right: -10rpx; bottom: -5rpx; transform: rotate(45deg); background: var(--text-secondary); border-radius: 2rpx; }
.search-input { min-width: 0; flex: 1; height: 72rpx; font-size: 27rpx; }
.clear { font-size: 36rpx; color: var(--text-secondary); line-height: 72rpx; padding: 0 6rpx; }
.submit { color: var(--color-primary); font-weight: 600; font-size: var(--font-sm); padding: 0 24rpx 0 4rpx; line-height: 76rpx; }
.time { padding: 0 16rpx 0 20rpx; font-size: var(--font-sm); gap: 4rpx; white-space: nowrap; }
.time.applied { background: var(--color-primary-light); color: var(--color-primary); }
.time .icon { width: 28rpx; height: 28rpx; }
.filters { position: sticky; top: var(--window-top, 0px); z-index: 5; background: white; border-bottom: 1rpx solid var(--border-color); }
.category-row { display: flex; align-items: center; }
.category-scroll, .cuisine-scroll { display: block; white-space: nowrap; flex: 1; width: 0; min-width: 0; }
.back-top {
  display: flex; flex: none; align-items: center; justify-content: center; height: 86rpx; width: 114rpx;
  background: white; box-shadow: -12rpx 0 16rpx -10rpx #d5ccc2; color: var(--color-primary); font-size: var(--font-sm);
}
.back-top .icon { width: 30rpx; height: 30rpx; transform: rotate(180deg); }
.category-tabs, .cuisine-tabs { display: inline-flex; min-width: 100%; padding: 0 14rpx; }
.cat-tab {
  position: relative; padding: 0 18rpx; text-align: center; line-height: 86rpx; min-width: 96rpx; color: var(--text-regular);
  &.active { color: var(--color-primary); font-weight: 600; }
  &.active::after { content: ''; position: absolute; left: 50%; bottom: 6rpx; transform: translateX(-50%); width: 42rpx; height: 6rpx; border-radius: 6rpx; background: currentColor; }
}
.cuisine-row { display: flex; align-items: flex-start; }
.cuisine-tabs { padding: 14rpx 28rpx 22rpx; gap: 12rpx; }
.expand-cuisines {
  position: relative; flex: none; width: 80rpx; height: 88rpx; display: flex; align-items: center; justify-content: center;
  background: white; box-shadow: -16rpx 0 16rpx -6rpx rgba(255,255,255,.9);
}
.expand-cuisines .icon { width: 36rpx; height: 36rpx; transition: transform .15s; }
.expanded .icon { transform: rotate(180deg); }
.expanded .cuisine-scroll { max-height: 40vh; }
.expanded .cuisine-tabs { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); width: 100%; padding-right: 0; }
.expanded .cui-tab { white-space: normal; word-break: break-all; padding: 0 6rpx; text-align: center; }
.cui-tab {
  padding: 0 24rpx; color: var(--text-regular); font-size: var(--font-sm); line-height: 60rpx;
  background: var(--bg-page); border-radius: 30rpx;
  &.active { color: white; font-weight: 600; background: var(--color-primary); }
}
.results { padding: 16rpx 30rpx 0; }
.result-top { justify-content: space-between; gap: 20rpx; }
.result-title { display: flex; align-items: center; gap: 12rpx; font-size: 28rpx; font-weight: 600; flex: 1; min-width: 0; }
.result-label { flex: 0 1 auto; min-width: 0; white-space: normal; overflow-wrap: anywhere; line-height: 1.5; }
.result-count { flex: none; font-size: var(--font-sm); color: var(--color-primary); }
.reset { flex: none; color: var(--color-primary); font-size: var(--font-sm); line-height: 66rpx; }
.guide { display: block; color: var(--text-secondary); font-size: var(--font-xs); line-height: 1.6; }
.more { color: var(--text-secondary); font-size: var(--font-xs); text-align: center; line-height: 80rpx; }
.dish-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); padding: 24rpx; gap: 22rpx; }
</style>
