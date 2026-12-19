<script setup lang="ts">
import { useRoute } from 'vue-router'
import { Odometer, Dish, Menu as IconMenu, List, DataLine, Setting, Timer } from '@element-plus/icons-vue'

defineProps<{ collapsed: boolean }>()
const route = useRoute()

const menuItems = [
  { path: '/dashboard', title: '工作台', icon: Odometer },
  { path: '/orders', title: '订单管理', icon: List },
  { path: '/dishes', title: '菜品管理', icon: Dish },
  { path: '/categories', title: '分类管理', icon: IconMenu },
  { path: '/stats', title: '数据统计', icon: DataLine },
  { path: '/monitor-tasks', title: '定时监控', icon: Timer },
  { path: '/settings', title: '设置', icon: Setting },
]
</script>

<template>
  <el-menu
    :default-active="'/' + route.path.split('/')[1]"
    :collapse="collapsed"
    :collapse-transition="false"
    router
  >
    <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path"
      :class="{ separated: item.path === '/monitor-tasks' }">
      <el-icon><component :is="item.icon" /></el-icon>
      <template #title>{{ item.title }}</template>
    </el-menu-item>
  </el-menu>
</template>

<style scoped lang="scss">
.el-menu {
  --el-menu-item-height: 46px;
  --el-menu-text-color: var(--text-regular);
  --el-menu-hover-bg-color: var(--bg-page);
  --el-menu-base-level-padding: 15px;
  border: none;
  flex: 1;
  width: 100%;
}
.el-menu-item {
  border-radius: 10px;
  margin-bottom: 5px;
  .el-icon { margin-right: 12px; font-size: 19px; width: 20px; }
  &.is-active { color: var(--color-primary); background: var(--color-primary-light); font-weight: 600; }
  &.separated {
    margin-top: 33px;
    &::before { content: ''; position: absolute; left: 10px; right: 10px; top: -17px; height: 1px; background: var(--border-color); }
  }
}
.el-menu--collapse :deep(.el-menu-tooltip__trigger) { justify-content: center; padding: 0; }
.el-menu--collapse .el-icon { margin: 0; }
</style>
