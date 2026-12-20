<template>
  <view v-if="dish" class="detail-page" :class="{ kitchen }">
    <!-- 大图 -->
    <view class="image-wrap">
      <DishPhoto :src="dish.imageUrl" :fallback="dish.thumbnailUrl" :label="dish.name"
        :generated="dish.imageGenerated" previewable @retry="reloadPhoto" />
      <view v-if="!kitchen && reason" class="stock-overlay">
        <text>{{ reason }}</text>
      </view>
    </view>

    <!-- 信息区 -->
    <view class="info-section">
      <view class="title-row">
        <text class="dish-name">{{ dish.name }}</text>
        <view v-if="!kitchen" class="fav-btn" role="button" :aria-label="isFav ? '取消收藏' : '收藏'" @tap="favorites.toggle(dish)">
          <image class="icon" :src="isFav ? '/static/icons/saved.svg' : '/static/icons/heart.svg'" />
        </view>
      </view>

      <view v-if="dish.cuisineName || dish.region || dish.categoryName" class="origin">
        <text v-if="dish.cuisineName" class="cuisine">{{ dish.cuisineName }}</text>
        <text v-if="dish.region" class="place">{{ dish.region }}</text>
        <text v-if="dish.categoryName" class="category">{{ dish.categoryName }}</text>
      </view>
      <text v-if="dish.description" class="dish-desc" user-select>{{ dish.description }}</text>
      <view v-if="dish.cookingTime || dish.servings || quantity" class="dish-time">
        <view class="meta">
          <text v-if="dish.cookingTime">约 {{ dish.cookingTime }} 分钟</text>
          <text v-if="dish.cookingTime && dish.servings"> · </text>
          <text v-if="dish.servings">{{ dish.servings }} 人份</text>
        </view>
        <DishQuantity v-if="!kitchen && quantity" :dish="dish" />
      </view>
    </view>

    <view v-if="ingredients.length" class="recipe">
      <view class="section-title">
        <view>用料 <text class="count">已备 {{ checked.length }}/{{ ingredients.length }}</text></view>
        <text class="copy" role="button" @tap="copyIngredients">复制清单</text>
      </view>
      <text v-if="needsPrep" class="prep">用时按下列食材状态估算，泡发等准备工作请提前安排。</text>
      <view v-for="(ingredient, i) in ingredients" :key="i" class="ingredient"
        :class="{ checked: checked.includes(i) }" role="checkbox" :aria-checked="checked.includes(i)" @tap="toggleIngredient(i)">
        <view class="check"><text v-if="checked.includes(i)">✓</text></view>
        <text>{{ ingredient }}</text>
      </view>
    </view>

    <view v-if="steps.length" class="recipe">
      <view class="section-title">
        <view>做法 <text class="count">共 {{ steps.length }} 步</text></view>
      </view>
      <view v-for="(step, i) in steps" :key="i" class="step">
        <text class="num">{{ i + 1 }}</text>
        <text class="step-text" user-select>{{ step }}</text>
      </view>
    </view>

    <view v-if="kitchen && !ingredients.length && !steps.length" class="empty-recipe">这道菜还没填写食谱</view>
    <CartBar v-if="!kitchen && quantity" />
    <view v-else-if="!kitchen" class="action-section">
      <view
        class="add-btn primary-action"
        :class="{ disabled: !!reason }"
        @tap="handleAddToCart"
      >
        <text>{{ reason || '加入购物车' }}</text>
      </view>
    </view>
  </view>
  <Empty v-else-if="loadError" :text="loadError" :action-text="retry ? '重新加载' : '返回'" @action="recover" />
  <view v-else class="empty-recipe">正在加载食谱…</view>
</template>

<script setup lang="ts">
import DishPhoto from '@/components/DishPhoto.vue'
import { ref, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getAdminDishDetail, getDishDetail } from '@/api/dish'
import { ApiError } from '@/utils/request'
import Empty from '@/components/Empty.vue'
import { useFavoritesStore } from '@/stores/favorites'
import { useAppStore } from '@/stores/app'
import DishQuantity from '@/components/DishQuantity.vue'
import CartBar from '@/components/CartBar.vue'
import { unavailableReason, useCartStore } from '@/stores/cart'
import type { Dish } from '@/types'

const cartStore = useCartStore()
const appStore = useAppStore()
const dish = ref<Dish | null>(null)
const favorites = useFavoritesStore()
const isFav = computed(() => !!dish.value && favorites.has(dish.value.id))
const kitchen = ref(false)
const loadError = ref('')
const retry = ref(false)
let dishId = 0

function lines(value?: string) {
  return value?.split(/\r?\n/).map(s => s.trim()).filter(Boolean) ?? []
}
const ingredients = computed(() => lines(dish.value?.ingredients))
const steps = computed(() => lines(dish.value?.steps))
const needsPrep = computed(() => ingredients.value.some(s => /提前|已泡|泡发|泡软|泡好|冷藏浸/.test(s)))
const checked = ref<number[]>([])

function toggleIngredient(i: number) {
  const index = checked.value.indexOf(i)
  if (index < 0) checked.value.push(i)
  else checked.value.splice(index, 1)
}

function copyIngredients() {
  const recipe = dish.value
  if (!recipe) return
  const label = recipe.name + (recipe.servings ? '（' + recipe.servings + '人份）' : '')
  uni.setClipboardData({ data: [label, ...ingredients.value].join('\n') })
}

const reason = computed(() => unavailableReason(dish.value))
const quantity = computed(() => dish.value ? cartStore.getQuantity(dish.value.id) : 0)

onLoad((query) => {
  dishId = Number(query?.id)
  kitchen.value = query?.kitchen === '1'
  if (kitchen.value) uni.setNavigationBarTitle({ title: '当前食谱' })
  else if (!favorites.loaded) favorites.refresh().catch(() => {})
  loadDish()
})

async function loadDish() {
  loadError.value = ''
  retry.value = false
  if (!Number.isSafeInteger(dishId) || dishId <= 0) {
    loadError.value = '菜品不存在'
    return
  }
  try {
    dish.value = kitchen.value ? await getAdminDishDetail(dishId) : await getDishDetail(dishId)
    if (!kitchen.value) cartStore.syncDishes([dish.value])
  } catch (error) {
    if (error instanceof ApiError && (error.code === 404 || error.status === 404)) {
      if (!kitchen.value) {
        cartStore.syncDishes([], [dishId])
        appStore.menuVersion++
      }
      loadError.value = kitchen.value ? '原菜品已删除，订单中的菜名仍保留' : '菜品已下架或不存在'
      return
    }
    loadError.value = error instanceof Error ? error.message : '食谱加载失败'
    retry.value = true
  }
}

function recover() {
  if (retry.value) loadDish()
  else if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.switchTab({ url: '/pages/home/index' })
}

// 图片的签名可能已过期。只更新同一菜品的图片，不干扰已勾选的备料进度。
async function reloadPhoto() {
  try {
    const latest = kitchen.value ? await getAdminDishDetail(dishId) : await getDishDetail(dishId)
    if (dish.value) {
      dish.value.imageUrl = latest.imageUrl
      dish.value.thumbnailUrl = latest.thumbnailUrl
      dish.value.imageGenerated = latest.imageGenerated
    }
  } catch {
    uni.showToast({ title: '暂时无法加载图片', icon: 'none' })
  }
}

function handleAddToCart() {
  if (!dish.value || !cartStore.addDish(dish.value)) return
  uni.showToast({ title: '已加入', icon: 'success', duration: 1000 })
}

</script>

<style scoped lang="scss">
.detail-page { padding-bottom: calc(170rpx + env(safe-area-inset-bottom)); }
.detail-page.kitchen { padding-bottom: calc(12rpx + env(safe-area-inset-bottom)); }
.empty-recipe { color: var(--text-secondary); text-align: center; padding: 72rpx 24rpx; }
.image-wrap { position: relative; height: 550rpx; background: #f4eee7; }
.stock-overlay { position: absolute; pointer-events: none; inset: 0; background: #302a265c; color: white; font-size: 36rpx; display: flex; align-items: center; justify-content: center; }
.info-section { background: white; padding: 22rpx 34rpx 38rpx; }
.title-row, .fav-btn, .action-section { display: flex; align-items: center; justify-content: space-between; }
.dish-name { font-size: 40rpx; font-weight: 650; }
.fav-btn { justify-content: center; width: 84rpx; height: 84rpx; flex-shrink: 0; }
.fav-btn .icon { width: 48rpx; height: 48rpx; }
.dish-desc { display: block; color: var(--text-regular); margin-top: 16rpx; line-height: 1.7; white-space: pre-line; overflow-wrap: anywhere; }
.dish-time { display: flex; align-items: center; justify-content: space-between; color: var(--text-secondary); font-size: var(--font-sm); margin-top: 20rpx; }
.origin, .section-title, .ingredient, .step, .check { display: flex; align-items: center; }
.origin { flex-wrap: wrap; gap: 12rpx; font-size: var(--font-xs); margin: 8rpx 0 12rpx; }
.cuisine, .place, .category { line-height: 48rpx; border-radius: 12rpx; padding: 0 16rpx; }
.cuisine { background: var(--color-primary-light); color: var(--color-primary); font-weight: 600; }
.place { background: #edf6ef; color: var(--color-secondary); }
.category { background: var(--bg-page); color: var(--text-secondary); }
.recipe { margin: 24rpx; padding: 22rpx 32rpx; border-radius: var(--radius-lg); background: white; }
.section-title { font-size: 34rpx; justify-content: space-between; font-weight: 650; min-height: 78rpx; }
.count, .copy { font-size: var(--font-xs); margin-left: 10rpx; color: var(--text-secondary); font-weight: 400; }
.copy { line-height: 78rpx; color: var(--color-primary); font-size: var(--font-sm); font-weight: 600; }
.prep { display: block; font-size: var(--font-xs); color: var(--text-secondary); line-height: 1.55; padding: 4rpx 0 12rpx; }
.ingredient { padding: 18rpx 0; gap: 20rpx; min-height: 84rpx; line-height: 1.55; overflow-wrap: anywhere; }
.ingredient + .ingredient { border-top: 1rpx solid var(--border-color); }
.check { width: 34rpx; height: 34rpx; justify-content: center; border: 2rpx solid #c6bcb1; border-radius: 50%; flex: none; }
.checked { color: var(--text-secondary); }
.checked .check { background: var(--color-success); border-color: var(--color-success); color: white; font-size: 22rpx; }
.step { gap: 22rpx; align-items: flex-start; padding: 18rpx 0; }
.num { flex: none; width: 46rpx; text-align: center; line-height: 46rpx; font-size: var(--font-sm); font-weight: 600; color: var(--color-primary); background: var(--color-primary-light); border-radius: 50%; margin-top: 3rpx; }
.step-text { line-height: 1.8; overflow-wrap: anywhere; color: var(--text-regular); flex: 1; min-width: 0; }
.action-section { z-index: 3; position: fixed; left: 0; right: 0; bottom: 0; background: white; padding: 18rpx 26rpx calc(18rpx + env(safe-area-inset-bottom)); }
.add-btn { flex: 1; }
</style>
