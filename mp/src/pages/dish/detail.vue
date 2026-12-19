<template>
  <view class="detail-page" v-if="dish">
    <!-- 大图 -->
    <view class="image-wrap" @tap="previewImage">
      <image class="dish-image" :src="dish.imageUrl || '/static/icons/placeholder.svg'" mode="aspectFill" />
      <view v-if="reason" class="stock-overlay">
        <text>{{ reason }}</text>
      </view>
    </view>

    <!-- 信息区 -->
    <view class="info-section">
      <view class="title-row">
        <text class="dish-name">{{ dish.name }}</text>
        <view class="fav-btn" role="button" :aria-label="isFav ? '取消收藏' : '收藏'" @tap="favorites.toggle(dish)">
          <image class="icon" :src="isFav ? '/static/icons/saved.svg' : '/static/icons/heart.svg'" />
        </view>
      </view>

      <view v-if="dish.description" class="dish-desc">
        <text>{{ dish.description }}</text>
      </view>

      <view class="dish-time">
        <text v-if="dish.cookingTime">预计烹饪时间 {{ dish.cookingTime }} 分钟</text>
        <DishQuantity v-if="quantity" :dish="dish" />
      </view>
    </view>

    <CartBar v-if="quantity" />
    <view v-else class="action-section">
      <view
        class="add-btn primary-action"
        :class="{ disabled: !!reason }"
        @tap="handleAddToCart"
      >
        <text>{{ reason || '加入购物车' }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getDishDetail } from '@/api/dish'
import { useFavoritesStore } from '@/stores/favorites'
import DishQuantity from '@/components/DishQuantity.vue'
import CartBar from '@/components/CartBar.vue'
import { unavailableReason, useCartStore } from '@/stores/cart'
import type { Dish } from '@/types'

const cartStore = useCartStore()
const dish = ref<Dish | null>(null)
const favorites = useFavoritesStore()
const isFav = computed(() => !!dish.value && favorites.has(dish.value.id))
let dishId = 0

const reason = computed(() => unavailableReason(dish.value))
const quantity = computed(() => dish.value ? cartStore.getQuantity(dish.value.id) : 0)

onLoad((query) => {
  dishId = Number(query?.id)
  if (dishId) loadDish()
  if (!favorites.loaded) favorites.refresh().catch(() => {})
})

async function loadDish() {
  try {
    dish.value = await getDishDetail(dishId)
    cartStore.syncDishes([dish.value])
  } catch {
    uni.showToast({ title: '菜品不存在', icon: 'none' })
    setTimeout(() => uni.navigateBack(), 1500)
  }
}

function previewImage() {
  if (dish.value?.imageUrl) {
    uni.previewImage({ urls: [dish.value.imageUrl], current: dish.value.imageUrl })
  }
}

function handleAddToCart() {
  if (!dish.value || !cartStore.addDish(dish.value)) return
  uni.showToast({ title: '已加入', icon: 'success', duration: 1000 })
}

</script>

<style scoped lang="scss">
.detail-page { padding-bottom: calc(170rpx + env(safe-area-inset-bottom)); }
.image-wrap { position: relative; }
.dish-image { display: block; width: 100%; height: 550rpx; }
.stock-overlay { position: absolute; inset: 0; background: #302a265c; color: white; font-size: 36rpx; display: flex; align-items: center; justify-content: center; }
.info-section { background: white; padding: 22rpx 34rpx 38rpx; }
.title-row, .fav-btn, .action-section { display: flex; align-items: center; justify-content: space-between; }
.dish-name { font-size: 40rpx; font-weight: 650; }
.fav-btn { justify-content: center; width: 84rpx; height: 84rpx; flex-shrink: 0; }
.fav-btn .icon { width: 48rpx; height: 48rpx; }
.dish-desc { color: var(--text-regular); margin-top: 16rpx; line-height: 1.7; white-space: pre-line; word-break: break-all; }
.dish-time { display: flex; align-items: center; justify-content: space-between; color: var(--text-secondary); font-size: var(--font-sm); margin-top: 20rpx; }
.action-section { position: fixed; left: 0; right: 0; bottom: 0; background: white; padding: 18rpx 26rpx calc(18rpx + env(safe-area-inset-bottom)); }
.add-btn { flex: 1; }
</style>
