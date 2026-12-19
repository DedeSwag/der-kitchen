<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import KitchenMark from '@/components/KitchenMark.vue'
import { useRouter, useRoute } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { useUserStore } from '@/stores/user'
import SideMenu from '@/components/SideMenu.vue'
import { Bell, CaretBottom, Fold, Expand } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import { useAdminRealtime } from '@/composables/useAdminRealtime'

const router = useRouter()
const route = useRoute()
const appStore = useAppStore()
const userStore = useUserStore()

const narrow = window.matchMedia('(max-width: 760px)')
const compact = ref(narrow.matches)
function updateWidth() { compact.value = narrow.matches }
narrow.addEventListener('change', updateWidth)
onUnmounted(() => narrow.removeEventListener('change', updateWidth))
useAdminRealtime()
onMounted(() => {
  if (!userStore.role) userStore.fetchUserInfo()
})

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定退出登录？', '提示', { type: 'warning' })
    userStore.logout()
    router.push('/login')
  } catch { /* 取消 */ }
}

async function handleNotificationClick() {
  if ('Notification' in window && Notification.permission === 'default') {
    await Notification.requestPermission()
  }
  await router.push('/orders')
}
</script>

<template>
  <div class="admin-layout">
    <aside class="admin-sider" :class="{ collapsed: appStore.sidebarCollapsed }">
      <router-link class="brand" to="/dashboard" aria-label="陈哥厨房工作台">
        <KitchenMark /><span v-if="!compact && !appStore.sidebarCollapsed">陈哥厨房</span>
      </router-link>
      <SideMenu :collapsed="compact || appStore.sidebarCollapsed" />
      <button class="collapse-trigger" :aria-label="appStore.sidebarCollapsed ? '展开导航' : '收起导航'" @click="appStore.toggleSidebar">
        <el-icon><Expand v-if="appStore.sidebarCollapsed" /><Fold v-else /></el-icon>
        <span v-if="!appStore.sidebarCollapsed">收起导航</span>
      </button>
    </aside>
    <main class="admin-main">
      <div class="admin-content">
        <header class="admin-header">
          <div>
            <h1>{{ route.meta.title }}</h1>
            <p v-if="route.name === 'Dashboard'" class="subtle">
              {{ new Date().toLocaleDateString('zh-CN', { month: 'long', day: 'numeric' }) }} · {{ new Date().toLocaleDateString('zh-CN', { weekday: 'long' }) }}
            </p>
          </div>
          <div class="header-actions">
            <el-badge :value="appStore.pendingCount" :max="99" :hidden="!appStore.pendingCount">
              <button class="notify" aria-label="查看待接订单" @click="handleNotificationClick">
                <el-icon :size="21"><Bell /></el-icon>
              </button>
            </el-badge>
            <el-dropdown trigger="click" @command="(cmd: string) => cmd === 'logout' ? handleLogout() : router.push('/settings')">
              <button class="user-btn" aria-label="个人菜单">
                <el-avatar :size="36" :src="userStore.avatarUrl || undefined">
                  {{ userStore.nickname?.[0] || '管' }}
                </el-avatar>
                <span class="nickname">{{ userStore.nickname || '管理员' }}</span>
                <el-icon><CaretBottom /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="settings">个人设置</el-dropdown-item>
                  <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </header>
        <router-view v-slot="{ Component }">
          <component :is="Component" :key="route.path" />
        </router-view>
      </div>
    </main>
  </div>
</template>

<style scoped lang="scss">
.admin-layout { display: flex; min-height: 100%; }
.admin-sider {
  position: sticky;
  top: 0;
  height: 100vh;
  width: var(--sidebar-width);
  flex: none;
  display: flex;
  flex-direction: column;
  padding: 0 14px 16px;
  background: white;
  border-right: 1px solid var(--border-color);
  overflow: auto;
  &.collapsed { width: var(--sidebar-collapsed-width); }
}
.brand {
  display: flex; align-items: center; gap: 11px; margin: 29px 0 32px; padding-left: 10px;
  font-weight: 650; font-size: 18px; white-space: nowrap;
}
.collapse-trigger {
  display: flex; align-items: center; gap: 12px; padding: 14px; margin-top: 20px;
  border-top: 1px solid var(--border-color); color: var(--text-secondary);
  .el-icon { font-size: 19px; }
  &:hover { color: var(--color-primary); }
}
.collapsed .brand { padding: 0; justify-content: center; }
.admin-main { flex: 1; min-width: 0; }
.admin-content { max-width: 1400px; margin: 0 auto; padding: 32px clamp(22px, 3vw, 48px) 48px; }
.admin-header, .header-actions, .user-btn, .notify { display: flex; align-items: center; }
.admin-header {
  justify-content: space-between;
  margin-bottom: 24px;
  h1 { font-size: 26px; line-height: 36px; font-weight: 650; }
  p { margin-top: 4px; word-spacing: 6px; }
}
.header-actions { gap: 24px; }
.notify { color: var(--text-regular); padding: 5px; }
.notify:hover, .user-btn:hover { color: var(--color-primary); }
.user-btn { gap: 8px; color: var(--text-primary); }
.nickname { max-width: 120px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
:deep(.el-badge__content) { background: var(--color-primary); top: 3px; }
@media (max-width: 980px) {
  .admin-sider { width: var(--sidebar-collapsed-width); }
  .admin-sider:not(.collapsed) { width: 176px; }
  .admin-content { padding: 22px 18px; }
}
@media (max-width: 760px) {
  .admin-sider, .admin-sider:not(.collapsed) { width: 58px; padding: 0 6px; }
  .brand { justify-content: center; padding: 0; margin: 20px 0; }
  .nickname, .collapse-trigger { display: none; }
  .admin-content { padding: 18px 12px; }
  .admin-header { margin-bottom: 18px; h1 { font-size: 21px; } }
  .header-actions { gap: 10px; }
}
</style>
