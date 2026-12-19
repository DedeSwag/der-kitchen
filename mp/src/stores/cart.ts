import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getDishes } from '@/api/dish'
import type { CartItem, Dish, Order, OrderItem } from '@/types'

export const MAX_QUANTITY = 20

export function unavailableReason(dish: Dish | null | undefined) {
  if (!dish?.isListed) return '已下架'
  if (dish.status === 'normal') return ''
  return dish.status === 'out_of_stock' ? '缺货' : '暂不做'
}

export const useCartStore = defineStore('cart', () => {
  const items = ref<CartItem[]>([])

  const extraOrder = ref<Order | null>(null)

  const totalCount = computed(() => items.value.reduce((sum, i) => sum + i.quantity, 0))

  /** 添加菜品（或增加数量） */
  function addDish(dish: Dish) {
    if (unavailableReason(dish)) return false
    const exist = items.value.find(i => i.dish.id === dish.id)
    if (exist && exist.quantity >= MAX_QUANTITY) {
      uni.showToast({ title: `每道菜最多选${MAX_QUANTITY}份`, icon: 'none' })
      return false
    }
    if (exist) {
      exist.dish = dish
      exist.quantity++
    } else {
      items.value.push({ dish, quantity: 1 })
    }
    return true
  }

  /** 收藏和详情只提供部分菜品，只有完整菜单里消失的菜才算下架。 */
  function syncDishes(dishes: Dish[], fullMenu = false) {
    for (const item of items.value) {
      const latest = dishes.find(dish => dish.id === item.dish.id)
      if (latest) item.dish = latest
      else if (fullMenu) item.dish = { ...item.dish, isListed: false }
    }
  }

  /** 减少数量 */
  function minusDish(dishId: number) {
    const idx = items.value.findIndex(i => i.dish.id === dishId)
    if (idx === -1) return
    items.value[idx].quantity--
    if (items.value[idx].quantity <= 0) {
      items.value.splice(idx, 1)
    }
  }

  /** 获取某菜品数量 */
  function getQuantity(dishId: number): number {
    return items.value.find(i => i.dish.id === dishId)?.quantity || 0
  }

  /** 移除某菜品 */
  function removeDish(dishId: number) {
    items.value = items.value.filter(i => i.dish.id !== dishId)
  }

  /** 清空购物车 */
  function clear() {
    items.value = []
    extraOrder.value = null
  }

  /** 进入加菜模式 */
  function enterExtraMode(order: Order) {
    items.value = []
    extraOrder.value = order
  }

  /** 原单和历次加菜可能包含同一道菜，按当前菜单合并后再确认。 */
  async function reorder(lines: OrderItem[]) {
    let dishes: Dish[]
    try {
      dishes = await getDishes()
    } catch {
      return // 请求层已提示，保留原购物车
    }
    const menu = new Map(dishes.map(dish => [dish.id, dish]))
    const selected = new Map<number, CartItem>()
    const changes = new Set<string>()
    for (const line of lines) {
      const dish = menu.get(line.dishId)
      const reason = unavailableReason(dish)
      if (!dish || reason) {
        changes.add(`${line.dishName}${reason}，已跳过`)
        continue
      }
      const quantity = (selected.get(dish.id)?.quantity || 0) + line.quantity
      if (quantity > MAX_QUANTITY) changes.add(`${dish.name}已调整为${MAX_QUANTITY}份`)
      selected.set(dish.id, { dish, quantity: Math.min(quantity, MAX_QUANTITY) })
    }
    if (changes.size) {
      const { confirm } = await uni.showModal({
        title: selected.size ? '部分菜品有调整' : '原单菜品暂时都不能点',
        content: [...changes].join('\n'),
        showCancel: selected.size > 0,
        confirmText: selected.size ? '继续下单' : '知道了',
      })
      if (!confirm) return
    }
    if (!selected.size) return
    extraOrder.value = null
    items.value = [...selected.values()]
    uni.navigateTo({ url: '/pages/order/confirm' })
  }

  return {
    items,
    extraOrder,
    totalCount,
    addDish,
    syncDishes,
    minusDish,
    getQuantity,
    removeDish,
    clear,
    enterExtraMode,
    reorder,
  }
})
