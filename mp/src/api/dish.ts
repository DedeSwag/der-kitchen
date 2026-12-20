import { http, request } from '@/utils/request'
import type { Dish, PageResult } from '@/types'

/** 获取菜品列表（用户端，仅上架） */
export function getDishes(params?: { categoryId?: number }) {
  return http.get<Dish[]>('/dishes', params)
}

export type DishFilter = {
  keyword?: string
  categoryId?: number
  cuisineId?: number
  maxCookingTime?: number
  pageNum: number
  pageSize: number
}

export function getDishPage(params: DishFilter) {
  return http.get<PageResult<Dish>>('/dishes/page', params)
}

export async function getDishesByIds(ids: number[], showError = true) {
  const dishes: Dish[] = []
  for (let offset = 0; offset < ids.length; offset += 100) {
    const rows = await request<Dish[]>({
      url: '/dishes/by-ids', data: { ids: ids.slice(offset, offset + 100).join(',') }, showError,
    })
    dishes.push(...rows)
  }
  return dishes
}

/** 获取菜品详情 */
export function getDishDetail(id: number) {
  return request<Dish>({ url: `/dishes/${id}`, showError: false })
}

/* ===== 管理端 ===== */

/** 接单后也可查看已下架菜品的当前食谱。权限由管理端接口校验。 */
export function getAdminDishDetail(id: number) {
  return request<Dish>({ url: `/admin/dishes/${id}`, showError: false })
}

/** 获取全部菜品（含下架） */
export function getAdminDishes(params?: Partial<DishFilter>) {
  return http.get<PageResult<Dish>>('/admin/dishes', params)
}

/** 单个菜品上下架 */
export function updateDishListing(id: number, isListed: boolean) {
  return http.put(`/admin/dishes/${id}/listing`, { isListed })
}

/** 批量上下架 */
export function batchDishListing(ids: number[], isListed: boolean) {
  return http.put('/admin/dishes/batch-listing', { ids, isListed })
}
