<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { transitOrderStatus } from '@/api/order'
import type { Order } from '@/types'

const props = defineProps<{ order: Order; refresh: () => Promise<void> }>()

const next: Record<string, { label: string; status: string }> = {
  pending: { label: '接单备菜', status: 'preparing' },
  preparing: { label: '开始烹饪', status: 'cooking' },
  cooking: { label: '完成上菜', status: 'completed' },
}
const action = computed(() => next[props.order.status])
const saving = ref(false)

async function advance() {
  if (saving.value) return
  const status = action.value.status
  saving.value = true
  try {
    await transitOrderStatus(props.order.id, status)
    if (status === 'completed') ElMessage.success({ message: `订单 #${props.order.id} 已完成`, duration: 1500 })
    await props.refresh()
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-button v-if="action" type="primary" :loading="saving" @click="advance">{{ action.label }}</el-button>
</template>
