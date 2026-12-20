import { http, request } from '@/utils/request'
import type { AdminNotification, UserNotification } from '@/types'

export interface SubscriptionConfig {
  enabled: boolean
  templateId?: string
}

export function getSubscriptionConfig() {
  return request<SubscriptionConfig>({ url: '/admin/notifications/subscription-config', showError: false })
}

export function getAdminNotifications(params?: { afterId?: number; limit?: number }) {
  return request<AdminNotification[]>({ url: '/admin/notifications', data: params, showError: false })
}

export function getUnreadNotificationCount() {
  return http.get<number>('/admin/notifications/unread-count')
}

export function markNotificationRead(id: number) {
  return request<void>({ url: `/admin/notifications/${id}/read`, method: 'POST', showError: false })
}

export function markAllNotificationsRead() {
  return http.post<void>('/admin/notifications/read-all')
}

export function getUserNotifications(params?: { afterId?: number; limit?: number }) {
  return http.get<UserNotification[]>('/notifications', params)
}

export function getUserUnreadNotificationCount(showError = true) {
  return request<number>({ url: '/notifications/unread-count', showError })
}

export function markUserNotificationRead(id: number) {
  return http.post<void>(`/notifications/${id}/read`)
}

export function markAllUserNotificationsRead() {
  return http.post<void>('/notifications/read-all')
}
