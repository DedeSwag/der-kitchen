<template>
  <view class="favorites-page">
    <view v-for="dish in favorites.dishes" :key="dish.id" class="fav-item surface">
      <view class="fav-img" @tap="goDetail(dish.id)">
        <DishPhoto :src="dish.thumbnailUrl" :fallback="dish.imageUrl" :label="dish.name" lazy />
      </view>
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
    <view v-if="loading && !favorites.dishes.length" class="status">正在加载收藏…</view>
    <view v-else-if="loadError" class="status" @tap="load">{{ loadError }}，点击重试</view>
    <Empty v-else-if="!favorites.dishes.length" icon="heart" text="还没有收藏菜品" action-text="去点菜" @action="goHome" />
    <CartBar />
  </view>
</template>

<script setup lang="ts">
import DishPhoto from '@/components/DishPhoto.vue'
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
const loadError = ref('')

function goDetail(id: number) {
  uni.navigateTo({ url: `/pages/dish/detail?id=${id}` })
}

function goHome() {
  uni.switchTab({ url: '/pages/home/index' })
}

onShow(load)
async function load() {
  loading.value = true
  loadError.value = ''
  try {
    await favorites.refresh()
    cart.syncDishes(favorites.dishes)
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '收藏加载失败'
  } finally { loading.value = false }
}
</script>

<style scoped>
.favorites-page { padding: 26rpx 26rpx calc(160rpx + env(safe-area-inset-bottom)); }
.status { text-align: center; padding: 72rpx 0; color: var(--text-secondary); }
.fav-item, .fav-row, .unfav-btn { display: flex; align-items: center; justify-content: space-between; }
.fav-item { padding: 16rpx; margin-bottom: 22rpx; gap: 24rpx; }
.fav-img { position: relative; overflow: hidden; width: 180rpx; height: 168rpx; border-radius: 18rpx; }
.fav-info { flex: 1; min-width: 0; }
.fav-name { font-size: 32rpx; font-weight: 600; word-break: break-all; }
.unfav-btn { width: 84rpx; height: 84rpx; justify-content: center; flex-shrink: 0; }
.fav-meta { font-size: 26rpx; color: var(--text-secondary); }
</style>
