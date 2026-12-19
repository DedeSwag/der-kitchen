import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getFavorites, addFavorite, removeFavorite } from '@/api/favorite'
import type { Dish } from '@/types'

export const useFavoritesStore = defineStore('favorites', () => {
  const dishes = ref<Dish[]>([])
  const loaded = ref(false)

  function has(id: number) {
    return dishes.value.some(dish => dish.id === id)
  }

  async function refresh() {
    dishes.value = await getFavorites()
    loaded.value = true
  }

  async function toggle(dish: Dish) {
    const saved = has(dish.id)
    try {
      if (saved) {
        await removeFavorite(dish.id)
        dishes.value = dishes.value.filter(item => item.id !== dish.id)
      } else {
        await addFavorite(dish.id)
        dishes.value.unshift(dish)
      }
      uni.showToast({ title: saved ? '已取消收藏' : '已收藏', icon: 'none', duration: 900 })
    } catch { /* 请求层已提示 */ }
  }

  return { dishes, loaded, has, refresh, toggle }
})
