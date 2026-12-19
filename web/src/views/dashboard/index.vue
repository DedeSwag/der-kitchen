<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ArrowRight, Moon, Sunny, Sunrise } from '@element-plus/icons-vue'
import { getOverview } from '@/api/stats'
import { getOrders } from '@/api/order'
import { useOrderRealtimeRefresh } from '@/composables/useOrderRealtimeRefresh'
import OrderStep from '@/components/OrderStep.vue'
import { mealLabel, statusLabels } from '@/utils/order'
import type { StatsOverview, Order } from '@/types'

const overview = ref<StatsOverview>({ todayOrders: 0, pendingOrders: 0, totalDishes: 0, weekOrders: 0 })
const orders = ref<Order[]>([])
const loading = ref(true)

async function refreshDashboard() {
  try {
    const [stats, page] = await Promise.all([
      getOverview(), getOrders({ status: 'ongoing', pageNum: 1, pageSize: 50 }),
    ])
    overview.value = stats
    orders.value = page.records.sort((a, b) => a.mealDate.localeCompare(b.mealDate) || a.id - b.id)
  } finally {
    loading.value = false
  }
}
useOrderRealtimeRefresh(refreshDashboard)
onMounted(refreshDashboard)
</script>

<template>
  <div class="dashboard">
    <div class="stat-cards panel">
      <div class="pending">待接单<strong>{{ overview.pendingOrders }}</strong></div>
      <div>今日订单<strong>{{ overview.todayOrders }}</strong></div>
      <div>本周订单<strong>{{ overview.weekOrders }}</strong></div>
      <div>上架菜品<strong>{{ overview.totalDishes }}</strong></div>
    </div>
    <div class="section-header">
      <h2>厨房订单</h2>
      <router-link to="/orders">全部订单 <el-icon><ArrowRight /></el-icon></router-link>
    </div>
    <div v-loading="loading" class="order-cards">
      <el-empty v-if="!loading && !orders.length" :image-size="84" description="暂时没有进行中的订单" />
      <article v-for="order in orders" :key="order.id" class="order-card panel">
        <div class="order-meta">
          <span class="meal-icon" :class="order.mealType">
            <el-icon><Moon v-if="order.mealType === 'dinner'" /><Sunrise v-else-if="order.mealType === 'breakfast'" /><Sunny v-else /></el-icon>
          </span>
          <strong>{{ mealLabel(order.mealDate, order.mealType) }}</strong>
          <router-link :to="`/orders/${order.id}`">{{ order.userNickname || '家人' }} · #{{ order.id }}</router-link>
          <span v-if="order.status !== 'pending'" class="progress">{{ statusLabels[order.status] }}</span>
          <time :title="order.createTime.slice(0, 16).replace('T', ' ')">{{ order.createTime.slice(11, 16) }} 下单</time>
        </div>
        <div class="plate">
          <span v-for="item in order.items" :key="item.id">{{ item.dishName }} <small>× {{ item.quantity }}</small><em v-if="item.isExtra">加菜</em></span>
        </div>
        <div v-if="order.dietaryNotes || order.tasteTags?.length || order.specialRequests" class="preferences">
          <b v-if="order.dietaryNotes">忌口 · {{ order.dietaryNotes }}</b>
          <span>{{ [...(order.tasteTags || []), order.specialRequests].filter(Boolean).join(' · ') }}</span>
        </div>
        <div class="actions">
          <router-link :to="`/orders/${order.id}`">查看详情</router-link>
          <OrderStep :order="order" :refresh="refreshDashboard" />
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped lang="scss">
.stat-cards {
  display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); padding: 21px 0;
  color: var(--text-secondary); font-size: 13px;
  div { padding-left: clamp(18px, 2.3vw, 38px); }
  div + div { border-left: 1px solid var(--border-color); }
  strong { display: block; color: var(--text-primary); font-size: 28px; font-weight: 620; line-height: 1.2; margin-top: 6px; }
  .pending strong { color: var(--color-primary); }
}
.section-header {
  display: flex; justify-content: space-between; align-items: center; margin: 28px 2px 14px;
  h2 { font-size: 18px; font-weight: 620; }
  a { display: inline-flex; align-items: center; gap: 6px; color: var(--color-primary); }
}
.order-cards { display: grid; gap: 14px; min-height: 84px; }
.order-card {
  display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 10px 20px;
  padding: 20px 24px; overflow-wrap: anywhere;
}
.order-meta, .preferences, .plate, .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 6px 12px; }
.order-meta {
  grid-column: 1/-1; font-size: 14px; color: var(--text-secondary);
  strong { font-size: 16px; color: var(--text-primary); }
  time { margin-left: auto; font-size: 13px; }
  .progress { font-size: 13px; color: var(--color-primary); }
}
.meal-icon {
  display: grid; place-items: center; width: 30px; height: 30px; border-radius: 50%;
  background: var(--color-primary-light); color: var(--color-primary); font-size: 18px;
  &.dinner { background: #f2efeb; color: #645b55; }
}
.plate {
  font-size: 18px; font-weight: 600; gap: 6px 24px;
  small { font-size: 15px; color: var(--text-secondary); font-weight: 400; white-space: nowrap; }
  em { color: var(--color-primary); font-size: 12px; font-style: normal; margin-left: 6px; }
}
.preferences { color: var(--text-secondary); }
.preferences b { color: var(--color-danger); font-weight: 600; }
.actions {
  grid-row: 2/4; grid-column: 2; align-self: center; gap: 18px; color: var(--text-secondary);
  .el-button { height: 40px; padding: 0 20px; }
}
@media (max-width: 820px) {
  .order-card { padding: 16px; grid-template-columns: 1fr; gap: 10px; }
  .actions { grid-row: auto; grid-column: auto; justify-content: flex-end; }
  .stat-cards { grid-template-columns: repeat(2, 1fr); row-gap: 18px; div:nth-child(3) { border: none; } }
  .order-meta { gap: 6px; }
}
</style>
