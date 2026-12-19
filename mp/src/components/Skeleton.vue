<template>
  <view class="sk-grid">
    <view v-for="i in 6" :key="i" class="sk-card">
      <view class="sk-img" /><view class="sk-name" /><view class="sk-time" />
    </view>
  </view>
</template>

<style scoped>
.sk-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 22rpx; padding: 26rpx; }
.sk-card { background: white; border-radius: var(--radius-lg); overflow: hidden; }
.sk-img, .sk-name, .sk-time { background: #eeeae5; }
.sk-img { height: 238rpx; }
.sk-name, .sk-time { margin: 24rpx; width: 62%; height: 28rpx; border-radius: 10rpx; }
.sk-time { width: 34%; height: 22rpx; }
</style>
