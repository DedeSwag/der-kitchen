<script setup lang="ts">
import { watch } from 'vue'
import { onHide, onShow } from '@dcloudio/uni-app'
import { useAppStore } from '@/stores/app'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
let badgeTimer: ReturnType<typeof setInterval> | null = null
const appStore = useAppStore()

function refreshMessageBadge() {
  if (userStore.token) appStore.refreshBadge()
}

// 由页面发起首次登录，角标只在登录成功后刷新。
watch(() => userStore.token, token => {
  if (token && badgeTimer !== null) refreshMessageBadge()
})

onShow(() => {
  if (badgeTimer !== null) clearInterval(badgeTimer)
  refreshMessageBadge()
  badgeTimer = setInterval(refreshMessageBadge, 30000)
})

onHide(() => {
  if (badgeTimer !== null) clearInterval(badgeTimer)
  badgeTimer = null
})
</script>

<style>
@import './styles/global.scss';
</style>
