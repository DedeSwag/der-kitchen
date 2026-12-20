import { http, request } from '@/utils/request'
import type { Order, PageResult } from '@/types'

/** 创建订单 */
export function createOrder(data: {
  mealType: 'breakfast' | 'lunch' | 'dinner'
  mealDate: string
  items: { dishId: number; quantity: number }[]
  tasteTags?: string[]
  dietaryNotes?: string
  specialRequests?: string
}) {
  return request<Order>({ url: '/orders', method: 'POST', data, showError: false })
}

/** 获取订单列表 */
export interface OrderQuery {
  status?: string
  mealType?: string
  startDate?: string
  endDate?: string
  pageNum?: number
  pageSize?: number
}

export function getOrders(params?: OrderQuery, showError = true) {
  return request<PageResult<Order>>({ url: '/orders', data: params, showError })
}

/** 获取订单详情 */
export function getOrderDetail(id: number, showError = true) {
  return request<Order>({ url: `/orders/${id}`, showError })
}

/** 加菜 */
export function addOrderItems(orderId: number, items: { dishId: number; quantity: number }[]) {
  return request<void>({ url: `/orders/${orderId}/items`, method: 'POST', data: { items }, showError: false })
}

/** 取消订单 */
export function cancelOrder(id: number) {
  return request<void>({ url: `/orders/${id}/cancel`, method: 'POST', showError: false })
}

/* ===== 管理端 ===== */

/** 管理端获取订单列表 */
export function getAdminOrders(params?: OrderQuery, showError = true) {
  return request<PageResult<Order>>({ url: '/admin/orders', data: params, showError })
}

/** 管理端推进订单状态 */
export function transitOrderStatus(id: number, status: string) {
  return http.put(`/admin/orders/${id}/status`, { status })
}
