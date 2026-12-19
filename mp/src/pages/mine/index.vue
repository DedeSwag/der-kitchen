<template>
  <view class="mine-page">
    <view class="user-card surface">
      <image v-if="userStore.userInfo?.avatarUrl" class="avatar" :src="userStore.userInfo.avatarUrl" mode="aspectFill" />
      <view v-else class="avatar avatar-initial">{{ avatarInitial }}</view>
      <view class="info">
        <text class="nickname">{{ userStore.userInfo?.nickname || '未登录' }}</text>
        <text class="desc">{{ isAdmin ? '厨房管理员' : '家庭成员' }}</text>
      </view>
    </view>

    <view v-if="isAdmin" class="menu-list surface">
      <view class="menu-item workbench" @tap="navigateTo('/pages/admin/workbench')">
        <view class="chef"><image class="icon" src="/static/icons/chef.svg" /></view>
        <text>接单工作台</text>
        <image class="icon arrow" src="/static/icons/right.svg" />
      </view>
      <view class="menu-item" @tap="navigateTo('/pages/admin/listing')">
        <image class="icon" src="/static/icons/dish.svg" /><text>快速上下架</text>
        <image class="icon arrow" src="/static/icons/right.svg" />
      </view>
      <view v-if="webUrl" class="menu-item" @tap="copyWebUrl">
        <image class="icon" src="/static/icons/desktop.svg" /><text>电脑端管理后台</text>
        <text class="arrow">复制链接</text>
      </view>
    </view>
    <view class="menu-list surface">
      <view class="menu-item" @tap="navigateTo('/pages/mine/favorites')">
        <image class="icon" src="/static/icons/heart.svg" /><text>我的收藏</text>
        <image class="icon arrow" src="/static/icons/right.svg" />
      </view>
      <view class="menu-item" @tap="goOrders">
        <image class="icon" src="/static/icons/order.svg" /><text>我的订单</text>
        <image class="icon arrow" src="/static/icons/right.svg" />
      </view>
      <view class="menu-item" @tap="navigateTo('/pages/mine/messages')">
        <image class="icon" src="/static/icons/bell.svg" /><text>消息中心</text>
        <text v-if="unreadCount" class="unread-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</text>
        <image class="icon arrow" src="/static/icons/right.svg" />
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'

const userStore = useUserStore()
const webUrl = import.meta.env.VITE_ADMIN_WEB_URL
const avatarInitial = computed(() => Array.from(userStore.userInfo?.nickname.trim() || '客')[0])
const isAdmin = computed(() => userStore.userInfo?.role === 'admin')
const appStore = useAppStore()
const unreadCount = computed(() => appStore.unreadCount)

onShow(() => appStore.refreshBadge())

function navigateTo(url: string) {
  uni.navigateTo({ url })
}

function goOrders() {
  uni.switchTab({ url: '/pages/order/list' })
}

function copyWebUrl() {
  uni.setClipboardData({
    data: webUrl,
    success: () => {
      uni.showToast({ title: '链接已复制', icon: 'success' })
    }
  })
}
</script>

<style scoped lang="scss">
.mine-page { padding: 26rpx; }
.user-card, .menu-item, .chef, .avatar-initial { display: flex; align-items: center; }
.user-card { gap: 26rpx; padding: 36rpx 32rpx; }
.avatar { width: 116rpx; height: 116rpx; border-radius: 50%; flex-shrink: 0; }
.avatar-initial { background: var(--color-primary-light); color: var(--color-primary); font-size: 46rpx; font-weight: 600; justify-content: center; }
.nickname, .desc { display: block; }
.nickname { font-size: 38rpx; font-weight: 650; word-break: break-all; }
.desc { color: var(--text-secondary); font-size: 26rpx; margin-top: 10rpx; }
.menu-list { padding: 0 34rpx; margin-top: 24rpx; }
.menu-item { gap: 22rpx; min-height: 112rpx; }
.menu-item + .menu-item { border-top: 1rpx solid var(--border-color); }
.menu-item:active { color: var(--color-primary); }
.arrow { margin-left: auto; color: var(--text-secondary); font-size: 24rpx; width: 32rpx; height: 32rpx; }
text.arrow { width: auto; }
.workbench { font-weight: 600; }
.chef { background: var(--color-primary); border-radius: 15rpx; width: 58rpx; height: 58rpx; justify-content: center; margin: 0 -9rpx; }
.unread-badge { font-size: 22rpx; text-align: center; line-height: 36rpx; min-width: 36rpx; padding: 0 8rpx; border-radius: 20rpx; background: var(--color-primary); color: white; }
</style>
