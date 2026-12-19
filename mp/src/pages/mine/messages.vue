<template>
  <view class="messages-page">
    <view v-if="messages.length || unreadCount" class="toolbar">
      <text class="summary">{{ unreadCount ? `${unreadCount} 条未读` : '已全部阅读' }}</text>
      <text v-if="unreadCount" class="read-all" @tap="readAll">全部已读</text>
    </view>

    <view v-for="item in messages" :key="item.id" class="message-card" :class="{ unread: !item.read }" @tap="openMessage(item)">
      <view class="message-head">
        <view class="title-wrap">
          <view v-if="!item.read" class="unread-dot" />
          <text class="title">{{ item.title }}</text>
        </view>
        <text class="time">{{ item.createTime.slice(0, 16).replace('T', ' ') }}</text>
      </view>
      <text class="content">{{ item.content }}</text>
      <view v-if="item.linkUrl" class="source-link" @tap.stop="copySource(item.linkUrl)">
        <text>复制来源链接</text><text>›</text>
      </view>
    </view>

    <Empty v-if="!loading && messages.length === 0" icon="bell" text="还没有消息" />
    <view v-if="loading" class="loading"><text>加载中...</text></view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import {
  getUserNotifications,
  getUserUnreadNotificationCount,
  markAllUserNotificationsRead,
  markUserNotificationRead,
} from '@/api/notification'
import type { UserNotification } from '@/types'
import Empty from '@/components/Empty.vue'

const messages = ref<UserNotification[]>([])
const loading = ref(false)
const unreadCount = ref(0)

async function load() {
  loading.value = true
  try {
    const [list, count] = await Promise.all([getUserNotifications({ limit: 100 }), getUserUnreadNotificationCount()])
    messages.value = list
    unreadCount.value = count
  } catch {
    // 请求层已提示，保留上次成功获取的消息。
  } finally {
    loading.value = false
  }
}

async function openMessage(item: UserNotification) {
  if (!item.read) {
    await markUserNotificationRead(item.id)
    item.read = true
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }
}

function copySource(url: string) {
  uni.setClipboardData({
    data: url,
    success: () => uni.showToast({ title: '来源链接已复制', icon: 'none' }),
  })
}

async function readAll() {
  await markAllUserNotificationsRead()
  messages.value.forEach(item => { item.read = true })
  unreadCount.value = 0
  uni.showToast({ title: '已全部标为已读', icon: 'success' })
}

onShow(load)
onPullDownRefresh(() => load().finally(() => uni.stopPullDownRefresh()))
</script>

<style scoped lang="scss">
.messages-page { min-height:100vh; background:var(--bg-page); padding:var(--spacing-lg); }
.toolbar { display:flex; justify-content:space-between; align-items:center; margin-bottom:var(--spacing-md); }
.summary { color:var(--text-secondary); font-size:var(--font-sm); }
.read-all { color:var(--color-primary); font-size:var(--font-sm); }
.message-card {
  background:var(--bg-card); border-radius:var(--radius-lg); padding:var(--spacing-lg);
  margin-bottom:var(--spacing-md); border:1rpx solid var(--border-color);
  &:active { opacity:.86; }
}
.message-head { display:flex; flex-wrap:wrap; justify-content:space-between; gap:var(--spacing-sm); margin-bottom:var(--spacing-sm); }
.title-wrap { display:flex; align-items:center; gap:10rpx; min-width:0; }
.unread-dot { width:14rpx; height:14rpx; background:var(--color-danger); border-radius:50%; flex-shrink:0; }
.title { font-size:var(--font-md); font-weight:600; }
.time { color:var(--text-secondary); font-size:22rpx; white-space:nowrap; }
.content { display:block; word-break:break-all; color:var(--text-regular); font-size:var(--font-sm); line-height:1.65; }
.source-link { display:flex; justify-content:space-between; color:var(--color-primary); font-size:var(--font-sm); margin-top:var(--spacing-md); padding-top:var(--spacing-sm); border-top:1rpx solid var(--border-color); }
.loading { text-align:center; padding:80rpx 0; color:var(--text-secondary); }
</style>
