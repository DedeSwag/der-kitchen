<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOrderDetail, transitOrderStatus } from '@/api/order'
import { ElMessage, ElMessageBox } from 'element-plus'
import RecipeDrawer from '@/components/RecipeDrawer.vue'
import OrderStep from '@/components/OrderStep.vue'
import { mealLabels, statusLabels, statusColors } from '@/utils/order'
import type { OrderDetail } from '@/types'
import { useOrderRealtimeRefresh } from '@/composables/useOrderRealtimeRefresh'

const route = useRoute()
const router = useRouter()
const orderId = Number(route.params.id)

const order = ref<OrderDetail | null>(null)
const loading = ref(false)
const previewId = ref<number>()

async function fetchDetail() {
  loading.value = true
  try { order.value = await getOrderDetail(orderId) }
  finally { loading.value = false }
}

useOrderRealtimeRefresh(fetchDetail, event => event.orderId === orderId)

async function cancelOrder() {
  const confirmed = await ElMessageBox.confirm(`确定取消订单 #${orderId} 吗？取消后不能恢复。`, '取消订单',
    { type: 'warning', confirmButtonText: '取消订单', cancelButtonText: '返回' }).catch(() => false)
  if (!confirmed) return
  await transitOrderStatus(orderId, 'cancelled')
  ElMessage.success('订单已取消')
  await fetchDetail()
}

onMounted(fetchDetail)
</script>

<template>
  <div class="order-detail-page panel" v-loading="loading">
    <div class="page-header">
      <el-button @click="router.back()">← 返回</el-button>
      <h3>订单 #{{ orderId }}</h3>
    </div>

    <template v-if="order">
      <el-descriptions :column="2" border style="margin-bottom:20px">
        <el-descriptions-item label="状态">
          <el-tag :type="statusColors[order.status]">{{ statusLabels[order.status] || order.status }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="下单人">{{ order.userNickname }}</el-descriptions-item>
        <el-descriptions-item label="餐次">{{ mealLabels[order.mealType] || order.mealType }}</el-descriptions-item>
        <el-descriptions-item label="用餐日期">{{ order.mealDate }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ order.createTime.slice(0, 16).replace('T', ' ') }}</el-descriptions-item>
        <el-descriptions-item label="口味偏好">{{ order.tasteTags.length ? order.tasteTags.join('、') : '-' }}</el-descriptions-item>
        <el-descriptions-item label="忌口">{{ order.dietaryNotes || '-' }}</el-descriptions-item>
        <el-descriptions-item label="特殊要求">{{ order.specialRequests || '-' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 菜品明细 -->
      <h4 style="margin-bottom:12px">菜品明细</h4>
      <el-table :data="order.items" stripe size="small">
        <el-table-column label="菜品" min-width="138">
          <template #default="{ row }">
            <span>{{ row.dishName }}</span>
            <el-button v-if="row.dishId" class="open-recipe" type="primary" link @click="previewId = row.dishId">
              看食谱
            </el-button>
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="80" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.isExtra" type="warning" size="small">加菜</el-tag>
            <span v-else>原单</span>
          </template>
        </el-table-column>
      </el-table>
      <RecipeDrawer v-model="previewId" />

      <!-- 操作按钮 -->
      <div style="margin-top:20px;display:flex;gap:12px">
        <OrderStep :order="order" :refresh="fetchDetail" />
        <el-button v-if="['pending', 'preparing', 'cooking'].includes(order.status)" type="danger" plain @click="cancelOrder">取消订单</el-button>
      </div>
    </template>
  </div>
</template>

<style scoped>
.open-recipe { margin-left: 8px; }
.page-header { display: flex; gap: 16px; align-items: center; margin-bottom: 22px; }
</style>
