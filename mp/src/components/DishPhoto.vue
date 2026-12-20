<template>
  <image class="dish-photo" :src="current || '/static/icons/placeholder.svg'" mode="aspectFill"
    :lazy-load="lazy" :aria-label="label" @error="onError" @tap="preview" />
  <text v-if="current && generated" class="generated">AI 生成示意图</text>
  <view v-if="previewable && current" class="photo-action" role="button" aria-label="预览菜品大图" @tap.stop="preview">
    <view class="zoom" />
  </view>
  <view v-else-if="previewable && failed.length" class="photo-action retry" role="button" @tap.stop="retry">
    重新加载图片
  </view>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'

const props = defineProps<{
  src?: string
  fallback?: string
  label: string
  lazy?: boolean
  previewable?: boolean
  generated?: boolean
}>()
const emit = defineEmits<{ (e: 'retry'): void }>()
const failed = ref<string[]>([])
// 每个地址只尝试一次。翻页复用组件或签名更新后，重新优先使用首选图片。
const current = computed(() => [props.src, props.fallback].find(url => url && !failed.value.includes(url)))
watch(() => [props.src, props.fallback], () => { failed.value = [] })

function onError() {
  if (current.value) failed.value.push(current.value)
}

function preview() {
  if (!props.previewable || !current.value) return
  uni.previewImage({ urls: [current.value], current: current.value })
}

function retry() {
  failed.value = []
  emit('retry')
}
</script>

<style scoped>
.dish-photo {
  display: block; position: absolute; top: 0; left: 0; width: 100%; height: 100%;
  background: #f4eee7;
}
.generated {
  position: absolute; left: 24rpx; bottom: 22rpx; pointer-events: none; color: white;
  background: rgba(34, 23, 13, .65); padding: 6rpx 16rpx; border-radius: 22rpx; font-size: 22rpx;
}
.photo-action {
  position: absolute; right: 22rpx; bottom: 20rpx; width: 70rpx; height: 70rpx;
  display: flex; align-items: center; justify-content: center; border-radius: 40rpx;
  background: rgba(34, 23, 13, .65); color: white;
}
.zoom { position: relative; width: 22rpx; height: 22rpx; margin: -5rpx 0 0 -5rpx; border: 3rpx solid currentColor; border-radius: 50%; }
.zoom::after { content: ''; position: absolute; width: 14rpx; height: 3rpx; right: -12rpx; bottom: -6rpx; background: currentColor; transform: rotate(45deg); border-radius: 3rpx; }
.retry { width: auto; padding: 0 22rpx; font-size: 25rpx; }
</style>
