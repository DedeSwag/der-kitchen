<template>
  <view class="favorites-page">
    <view v-for="dish in favorites.dishes" :key="dish.id" class="fav-item surface">
      <image class="fav-img" :src="dish.thumbnailUrl || dish.imageUrl || '/static/icons/placeholder.svg'" mode="aspectFill" @tap="goDetail(dish.id)" />
      <view class="fav-info">
        <view class="fav-row">
          <text class="fav-name ellipsis-2" @tap="goDetail(dish.id)">{{ dish.name }}</text>
          <view class="unfav-btn" role="button" aria-label="取消收藏" @tap="favorites.toggle(dish)">
            <image class="icon" src="/static/icons/saved.svg" />
          </view>
        </view>
        <view class="fav-row">
          <text class="fav-meta">{{ dish.cookingTime ? dish.cookingTime + '分钟' : '' }}</text>
          <DishQuantity :dish="dish" />
        </view>
      </view>
    </view>
    <Empty v-if="!loading && !favorites.dishes.length" icon="heart" text="还没有收藏菜品" action-text="去点菜" @action="goHome" />
    <CartBar />
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useCartStore } from '@/stores/cart'
import { useFavoritesStore } from '@/stores/favorites'
import DishQuantity from '@/components/DishQuantity.vue'
import CartBar from '@/components/CartBar.vue'
import Empty from '@/components/Empty.vue'

const cart = useCartStore()
const favorites = useFavoritesStore()
const loading = ref(true)

function goDetail(id: number) {
  uni.navigateTo({ url: `/pages/dish/detail?id=${id}` })
}

function goHome() {
  uni.switchTab({ url: '/pages/home/index' })
}

onShow(async () => {
  loading.value = true
  try {
    await favorites.refresh()
    cart.syncDishes(favorites.dishes)
  } catch { /* 请求层已提示 */ }
  finally { loading.value = false }
})
</script>

<style scoped>
.favorites-page { padding: 26rpx 26rpx calc(160rpx + env(safe-area-inset-bottom)); }
.fav-item, .fav-row, .unfav-btn { display: flex; align-items: center; justify-content: space-between; }
.fav-item { padding: 16rpx; margin-bottom: 22rpx; gap: 24rpx; }
.fav-img { width: 180rpx; height: 168rpx; border-radius: 18rpx; }
.fav-info { flex: 1; min-width: 0; }
.fav-name { font-size: 32rpx; font-weight: 600; word-break: break-all; }
.unfav-btn { width: 84rpx; height: 84rpx; justify-content: center; flex-shrink: 0; }
.fav-meta { font-size: 26rpx; color: var(--text-secondary); }
</style>
