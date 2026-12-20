import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUserUnreadNotificationCount } from '@/api/notification'

export const useAppStore = defineStore('app', () => {
  // 当前选中的用餐时段
  const selectedMealType = ref(getDefaultMealType())
  const menuVersion = ref(0)

  // 管理端 - 待处理订单数
  const pendingCount = ref(0)

  const unreadCount = ref(0)
  let refreshing = false

  async function refreshBadge() {
    if (refreshing) return
    refreshing = true
    try {
      const count = await getUserUnreadNotificationCount(false)
      unreadCount.value = count
      // 请求返回时可能已切到没有 tabBar 的详情页。
      if (count > 0) await uni.setTabBarBadge({ index: 2, text: count > 99 ? '99+' : String(count) })
      else await uni.removeTabBarBadge({ index: 2 })
    } catch {
      // 后台刷新失败不打扰用户
    } finally {
      refreshing = false
    }
  }

  /** 根据当前时间智能推荐默认时段 */
  function getDefaultMealType(): string {
    const hour = new Date().getHours()
    if (hour < 10) return 'today_lunch'
    if (hour < 15) return 'today_dinner'
    return 'tomorrow_lunch'
  }

  function resetMealType() {
    selectedMealType.value = getDefaultMealType()
  }

  return { selectedMealType, menuVersion, pendingCount, unreadCount, refreshBadge, resetMealType }
})
