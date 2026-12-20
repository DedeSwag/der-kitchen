import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getFavorites, addFavorite, removeFavorite } from '@/api/favorite'
import type { Dish } from '@/types'

export const useFavoritesStore = defineStore('favorites', () => {
  const dishes = ref<Dish[]>([])
  const loaded = ref(false)
  const changing = new Set<number>()
  let revision = 0
  let mutations = 0

  function has(id: number) {
    return dishes.value.some(dish => dish.id === id)
  }

  async function refresh(): Promise<void> {
    const request = ++revision
    const before = mutations
    const result = await getFavorites()
    if (request !== revision) return
    // 收藏变更期间返回的列表可能缺失这次操作。也要保留最初加载的其他收藏。
    if (before !== mutations) return refresh()
    dishes.value = result
    loaded.value = true
  }

  async function toggle(dish: Dish) {
    if (changing.has(dish.id)) return
    changing.add(dish.id)
    const saved = has(dish.id)
    try {
      if (saved) {
        await removeFavorite(dish.id)
        dishes.value = dishes.value.filter(item => item.id !== dish.id)
      } else {
        await addFavorite(dish.id)
        if (!has(dish.id)) dishes.value.unshift(dish)
      }
      mutations++
      uni.showToast({ title: saved ? '已取消收藏' : '已收藏', icon: 'none', duration: 900 })
    } catch { /* 请求层已提示 */ }
    finally { changing.delete(dish.id) }
  }

  return { dishes, loaded, has, refresh, toggle }
})
