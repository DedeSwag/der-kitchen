import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getDishesByIds } from '@/api/dish'
import { formatMealLabel } from '@/utils/order'
import type { CartItem, Dish, Order, OrderItem } from '@/types'

export const MAX_QUANTITY = 20
const MAX_DISHES = 50

export function unavailableReason(dish: Dish | null | undefined) {
  if (!dish?.isListed) return '已下架'
  if (dish.status === 'normal') return ''
  return dish.status === 'out_of_stock' ? '缺货' : '暂不做'
}

export const useCartStore = defineStore('cart', () => {
  const items = ref<CartItem[]>([])

  const extraOrder = ref<Order | null>(null)
  const submitting = ref(false)

  const totalCount = computed(() => items.value.reduce((sum, i) => sum + i.quantity, 0))

  /** 添加菜品（或增加数量） */
  function addDish(dish: Dish) {
    if (unavailableReason(dish)) return false
    const exist = items.value.find(i => i.dish.id === dish.id)
    if (!exist && items.value.length >= MAX_DISHES) {
      uni.showToast({ title: `一次最多选${MAX_DISHES}道菜`, icon: 'none' })
      return false
    }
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

  /** 分页或收藏只更新已返回的菜品。按 ID 刷新时，才判断这批菜中哪些已下架。 */
  function syncDishes(dishes: Dish[], requestedIds: number[] = []) {
    const byId = new Map(dishes.map(d => [d.id, d]))
    const requested = new Set(requestedIds)
    for (const item of items.value) {
      const latest = byId.get(item.dish.id)
      if (latest) item.dish = latest
      else if (requested.has(item.dish.id)) item.dish = { ...item.dish, isListed: false }
    }
  }

  async function refreshDishes() {
    const ids = items.value.map(item => item.dish.id)
    if (ids.length) syncDishes(await getDishesByIds(ids), ids)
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

  // 提交途中可能返回点菜页。以原购物车行和份数为准，保留后来新增或重新选的菜。
  async function checkout(send: (lines: { dishId: number; quantity: number }[]) => Promise<Order>) {
    if (submitting.value) throw new Error('上一份菜单还在提交中')
    if (!items.value.length) throw new Error('请至少选择一道菜')
    const extra = extraOrder.value
    const selected = new Map(items.value.map(item => [item, item.quantity] as const))
    const lines = items.value.map(item => ({ dishId: item.dish.id, quantity: item.quantity }))
    const servings = totalCount.value
    submitting.value = true
    try {
      const order = await send(lines)
      for (const item of items.value) item.quantity -= selected.get(item) ?? 0
      items.value = items.value.filter(item => item.quantity > 0)
      if (!items.value.length && extraOrder.value === extra) extraOrder.value = null
      return {
        id: order.id, meal: formatMealLabel(order.mealDate, order.mealType),
        dishes: lines.length, servings,
      }
    } finally {
      submitting.value = false
    }
  }

  async function confirmReplace(action: string) {
    if (!items.value.length) return true
    const { confirm } = await uni.showModal({
      title: '购物车里还有菜',
      content: `${action}会清空当前已选的 ${items.value.length} 道菜，是否继续？`,
      confirmText: '继续',
    })
    return confirm
  }

  async function enterExtraMode(order: Order) {
    if (extraOrder.value?.id !== order.id) {
      if (!await confirmReplace('临时加菜')) return
      items.value = []
    }
    extraOrder.value = order
    uni.switchTab({ url: '/pages/home/index' })
  }

  async function exitExtraMode() {
    if (await confirmReplace('取消加菜')) clear()
  }

  let reordering = false
  async function reorder(lines: OrderItem[]) {
    if (reordering) return
    reordering = true
    try {
      await confirmReorder(lines)
    } finally {
      reordering = false
    }
  }

  /** 原单和历次加菜可能包含同一道菜，按当前菜单合并后再确认。 */
  async function confirmReorder(lines: OrderItem[]) {
    let dishes: Dish[]
    try {
      dishes = await getDishesByIds([...new Set(lines.map(line => line.dishId))])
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
      if (!selected.has(dish.id) && selected.size >= MAX_DISHES) {
        changes.add(`单次最多点${MAX_DISHES}道菜，超出的菜品请另行加菜`)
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
    if (!selected.size || !await confirmReplace('再来一单')) return
    extraOrder.value = null
    items.value = [...selected.values()]
    await uni.navigateTo({ url: '/pages/order/confirm' }).catch(() => {
      uni.showToast({ title: '已加入购物车，请从点菜页确认', icon: 'none' })
    })
  }

  return {
    items,
    extraOrder,
    totalCount,
    submitting,
    checkout,
    addDish,
    syncDishes,
    refreshDishes,
    minusDish,
    getQuantity,
    removeDish,
    clear,
    enterExtraMode,
    exitExtraMode,
    reorder,
  }
})
