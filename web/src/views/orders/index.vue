<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getOrders } from '@/api/order'
import OrderStep from '@/components/OrderStep.vue'
import { mealLabels, statusLabels, statusColors } from '@/utils/order'
import type { Order } from '@/types'
import { useOrderRealtimeRefresh } from '@/composables/useOrderRealtimeRefresh'

const filters = ref({
  status: undefined as string | undefined,
  mealType: undefined as string | undefined,
  dateRange: [] as string[],
})
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)
const orders = ref<Order[]>([])
const loading = ref(false)

async function fetchOrders() {
  loading.value = true
  try {
    const params: any = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (filters.value.status) params.status = filters.value.status
    if (filters.value.mealType) params.mealType = filters.value.mealType
    if (filters.value.dateRange?.length === 2) {
      params.startDate = filters.value.dateRange[0]
      params.endDate = filters.value.dateRange[1]
    }
    const res = await getOrders(params)
    orders.value = res.records
    total.value = res.total
  } finally { loading.value = false }
}

useOrderRealtimeRefresh(fetchOrders)

function handleSearch() { pageNum.value = 1; fetchOrders() }
function handleReset() { filters.value = { status: undefined, mealType: undefined, dateRange: [] }; handleSearch() }

onMounted(fetchOrders)
</script>

<template>
  <div class="orders-page panel">
    <div class="filter-bar">
      <el-select v-model="filters.status" placeholder="状态" clearable style="width:120px">
        <el-option v-for="(label, key) in statusLabels" :key="key" :label="label" :value="key" />
      </el-select>
      <el-select v-model="filters.mealType" placeholder="餐次" clearable style="width:100px">
        <el-option v-for="(label, key) in mealLabels" :key="key" :label="label" :value="key" />
      </el-select>
      <el-date-picker v-model="filters.dateRange" type="daterange" range-separator="~"
        start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" style="width:240px" />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table :data="orders" v-loading="loading" row-key="id" empty-text="没有符合条件的订单">
      <el-table-column label="订单 / 下单人" width="125">
        <template #default="{ row }">
          <router-link class="order-link" :to="`/orders/${row.id}`">#{{ row.id }}</router-link>
          <div class="subtle">{{ row.userNickname }}</div>
        </template>
      </el-table-column>
      <el-table-column label="用餐时间" width="120">
        <template #default="{ row }">
          {{ mealLabels[row.mealType] }}
          <div class="subtle">{{ row.mealDate }}</div>
        </template>
      </el-table-column>
      <el-table-column label="菜品与备注" min-width="178">
        <template #default="{ row }">
          <div class="summary">
            <span v-for="item in row.items" :key="item.id">{{ item.dishName }} × {{ item.quantity }}{{ item.isExtra ? '（加菜）' : '' }}</span>
          </div>
          <div v-if="row.dietaryNotes" class="warning">忌口 · {{ row.dietaryNotes }}</div>
          <div class="subtle">{{ [...(row.tasteTags || []), row.specialRequests].filter(Boolean).join(' · ') }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="94">
        <template #default="{ row }"><el-tag :type="statusColors[row.status]">{{ statusLabels[row.status] }}</el-tag></template>
      </el-table-column>
      <el-table-column label="下单时间" width="126">
        <template #default="{ row }">
          {{ row.createTime.slice(11, 16) }}
          <div class="subtle">{{ row.createTime.slice(0, 10) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{ row }">
          <router-link v-if="['completed','cancelled'].includes(row.status)" :to="`/orders/${row.id}`">查看详情</router-link>
          <OrderStep v-else :order="row" :refresh="fetchOrders" />
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
        :page-sizes="[10,20,50]" layout="total,sizes,prev,pager,next" @current-change="fetchOrders" @size-change="fetchOrders" />
    </div>
  </div>
</template>

<style scoped>
.order-link { font-size: 15px; font-weight: 600; color: var(--color-primary); }
.order-link:hover { text-decoration: underline; }
.summary { display: flex; flex-wrap: wrap; column-gap: 14px; }
.warning { color: var(--color-danger); font-size: 13px; }
</style>
