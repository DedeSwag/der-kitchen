import { onMounted, onUnmounted } from 'vue'
import { adminRealtime } from '@/services/adminRealtime'
import type { AdminRealtimeEvent } from '@/types'

export function useOrderRealtimeRefresh(
  refresh: () => void | Promise<void>,
  matches: (event: AdminRealtimeEvent) => boolean = () => true,
  delay = 350,
) {
  let timer: number | null = null
  let unsubscribeOrder: (() => void) | null = null
  let unsubscribeReset: (() => void) | null = null

  function schedule() {
    if (timer !== null) window.clearTimeout(timer)
    timer = window.setTimeout(() => {
      timer = null
      void refresh()
    }, delay)
  }

  onMounted(() => {
    unsubscribeOrder = adminRealtime.subscribeOrders(event => {
      if (matches(event)) schedule()
    })
    unsubscribeReset = adminRealtime.subscribeReset(schedule)
  })

  onUnmounted(() => {
    unsubscribeOrder?.()
    unsubscribeReset?.()
    if (timer !== null) window.clearTimeout(timer)
  })
}
