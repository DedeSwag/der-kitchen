<template>
  <view class="dish-card" :class="{ unavailable: !!reason }" @tap="goDetail">
    <view class="card-image-wrap">
      <DishPhoto :src="dish.thumbnailUrl" :fallback="dish.imageUrl" :label="dish.name" :lazy="lazy" />
      <text v-if="dish.cuisineName" class="origin ellipsis">{{ dish.cuisineName }}</text>
      <view class="fav-btn" role="button" :aria-label="saved ? '取消收藏' : '收藏'" @tap.stop="favorites.toggle(dish)">
        <view class="heart">
          <image class="icon" :src="saved ? '/static/icons/saved.svg' : '/static/icons/heart.svg'" />
        </view>
      </view>
    </view>
    <text class="card-name ellipsis-2">{{ dish.name }}</text>
    <text v-if="dish.description" class="card-desc ellipsis-2">{{ dish.description }}</text>
    <view class="card-actions">
      <text class="card-time">{{ dish.cookingTime ? dish.cookingTime + '分钟' : '' }}</text>
      <DishQuantity :dish="dish" />
    </view>
  </view>
</template>

<script setup lang="ts">
import DishPhoto from '@/components/DishPhoto.vue'
defineOptions({ options: { styleIsolation: 'apply-shared' } })
import { computed } from 'vue'
import { unavailableReason } from '@/stores/cart'
import { useFavoritesStore } from '@/stores/favorites'
import DishQuantity from './DishQuantity.vue'
import type { Dish } from '@/types'

const props = defineProps<{ dish: Dish; lazy?: boolean }>()
const favorites = useFavoritesStore()
const reason = computed(() => unavailableReason(props.dish))
const saved = computed(() => favorites.has(props.dish.id))

function goDetail() {
  uni.navigateTo({ url: `/pages/dish/detail?id=${props.dish.id}` })
}
</script>

<style scoped lang="scss">
.dish-card {
  display: flex; flex-direction: column; height: 100%; overflow: hidden;
  background: white; border-radius: var(--radius-lg); box-shadow: 0 3rpx 12rpx rgba(74, 44, 20, .05);
}
.card-image-wrap { position: relative; flex: none; height: 238rpx; background: #f4eee7; }
.unavailable .card-image-wrap { opacity: .7; }
.unavailable .card-name { color: var(--text-secondary); }
.fav-btn, .heart { display: flex; align-items: center; justify-content: center; }
.fav-btn { position: absolute; top: 2rpx; right: 2rpx; width: 90rpx; height: 90rpx; }
.heart { background: rgba(255,255,255,.95); border-radius: 50%; width: 58rpx; height: 58rpx; box-shadow: 0 2rpx 8rpx #33221114; }
.heart .icon { width: 34rpx; height: 34rpx; }
.fav-btn:active .heart { transform: scale(.91); }
.card-name { font-size: 31rpx; font-weight: 600; line-height: 1.38; margin: 18rpx 20rpx 2rpx; word-break: break-all; }
.origin { position: absolute; max-width: calc(100% - 28rpx); left: 14rpx; bottom: 14rpx; background: rgba(43, 30, 20, .71); color: white; font-size: 22rpx; line-height: 38rpx; padding: 0 13rpx; border-radius: 12rpx; }
.card-desc { font-size: var(--font-xs); line-height: 1.48; color: var(--text-secondary); margin: 6rpx 20rpx 2rpx; word-break: break-all; }
.card-actions { display: flex; align-items: center; justify-content: space-between; margin-top: auto; padding: 0 3rpx 4rpx 20rpx; }
.card-time { color: var(--text-secondary); font-size: var(--font-xs); white-space: nowrap; }
</style>
