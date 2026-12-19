<template>
  <view class="order-list-page">
    <!-- Tab -->
    <view class="tabs">
      <view class="tab" :class="{ active: activeTab === 'ongoing' }" @tap="activeTab = 'ongoing'">
        <text>进行中</text>
      </view>
      <view class="tab" :class="{ active: activeTab === 'history' }" @tap="activeTab = 'history'">
        <text>历史订单</text>
      </view>
    </view>

    <!-- 列表 -->
    <scroll-view
      scroll-y
      :key="activeTab"
      class="order-scroll"
      refresher-enabled
      :refresher-triggered="refreshing"
      @refresherrefresh="onRefresh"
      @scrolltolower="loadMore"
    >
      <OrderCard v-for="order in displayList" :key="order.id" :order="order" />

      <!-- 加载更多 -->
      <view v-if="activeTab === 'history' && loading" class="load-more">
        <text>加载中...</text>
      </view>

      <!-- 空状态 -->
      <Empty
        v-if="!loading && displayList.length === 0"
        icon="order"
        :text="activeTab === 'ongoing' ? '暂无进行中的订单' : '还没有历史订单'"
        :action-text="activeTab === 'history' ? '去点菜' : ''"
        @action="goHome"
      />
    </scroll-view>
  </view>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { onHide, onShow, onUnload } from '@dcloudio/uni-app'
import { getOrders } from '@/api/order'
import type { Order } from '@/types'
import OrderCard from '@/components/OrderCard.vue'
import Empty from '@/components/Empty.vue'

const activeTab = ref<'ongoing' | 'history'>('ongoing')
const displayList = ref<Order[]>([])
const loading = ref(false)
const refreshing = ref(false)
let nextPage = 1
let hasMore = false
let loadId = 0
let pollTimer: ReturnType<typeof setInterval> | undefined

async function loadOrders(pageNum = 1, silent = false) {
  const id = ++loadId
  const status = activeTab.value
  loading.value = true
  try {
    const res = await getOrders({ status, pageNum, pageSize: status === 'history' ? 10 : 50 }, !silent)
    if (id !== loadId) return
    if (pageNum === 1) displayList.value = res.records
    else displayList.value.push(...res.records)
    hasMore = displayList.value.length < res.total
    nextPage = pageNum + 1
  } catch { /* 保留上一次成功加载的订单 */ }
  finally { if (id === loadId) loading.value = false }
}

function onRefresh() {
  refreshing.value = true
  loadOrders().finally(() => { refreshing.value = false })
}

function loadMore() {
  if (activeTab.value === 'history' && hasMore && !loading.value) loadOrders(nextPage)
}

function goHome() {
  uni.switchTab({ url: '/pages/home/index' })
}

watch(activeTab, () => {
  displayList.value = []
  hasMore = false
  loadOrders()
})

function stopPoll() {
  clearInterval(pollTimer)
}

onShow(() => {
  stopPoll()
  loadOrders()
  pollTimer = setInterval(() => {
    if (activeTab.value === 'ongoing' && displayList.value.length && !loading.value) loadOrders(1, true)
  }, 5000)
})
onHide(stopPoll)
onUnload(stopPoll)
</script>

<style lang="scss" scoped>
.order-list-page {
  height: calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px));
  background: var(--bg-page);
  display: flex;
  flex-direction: column;
}

.tabs {
  display: flex;
  background: var(--bg-card);
  border-bottom: 1rpx solid var(--border-color);
}
.tab {
  flex: 1;
  height: 88rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-md);
  color: var(--text-regular);
  position: relative;
  &.active {
    color: var(--color-primary);
    font-weight: bold;
    &::after {
      content: '';
      position: absolute;
      bottom: 0;
      width: 60rpx;
      height: 6rpx;
      background: var(--color-primary);
      border-radius: 3rpx;
    }
  }
}

.order-scroll {
  flex: 1;
  height: 0;
  min-height: 0;
}

.load-more {
  text-align: center;
  padding: var(--spacing-lg);
  color: var(--text-secondary);
  font-size: var(--font-sm);
}

</style>
