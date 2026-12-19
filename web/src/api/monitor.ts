import request from '@/utils/request'
import type { MonitorRecipient, MonitorRunLog, MonitorTask, MonitorTaskPayload } from '@/types'

export interface AbleSciAccount { configured: boolean; accountId: string; email: string }

export function getAbleSciAccount() {
  return request.get<any, AbleSciAccount>('/api/v1/admin/monitor-tasks/ablesci-account')
}

export function saveAbleSciAccount(data: { email: string; password: string }) {
  return request.put<any, AbleSciAccount>('/api/v1/admin/monitor-tasks/ablesci-account', data)
}

export function getMonitorTasks() {
  return request.get<any, MonitorTask[]>('/api/v1/admin/monitor-tasks')
}

export function getMonitorTask(id: number) {
  return request.get<any, MonitorTask>(`/api/v1/admin/monitor-tasks/${id}`)
}

export function getMonitorRecipients() {
  return request.get<any, MonitorRecipient[]>('/api/v1/admin/monitor-tasks/recipients')
}

export function createMonitorTask(data: MonitorTaskPayload) {
  return request.post<any, MonitorTask>('/api/v1/admin/monitor-tasks', data)
}

export function updateMonitorTask(id: number, data: MonitorTaskPayload) {
  return request.put<any, MonitorTask>(`/api/v1/admin/monitor-tasks/${id}`, data)
}

export function setMonitorTaskEnabled(id: number, enabled: boolean) {
  return request.put(`/api/v1/admin/monitor-tasks/${id}/status`, { enabled })
}

export function runMonitorTask(id: number) {
  return request.post(`/api/v1/admin/monitor-tasks/${id}/run`)
}

export function deleteMonitorTask(id: number) {
  return request.delete(`/api/v1/admin/monitor-tasks/${id}`)
}

export function getMonitorRunLogs(id: number, limit = 20) {
  return request.get<any, MonitorRunLog[]>(`/api/v1/admin/monitor-tasks/${id}/runs`, {
    params: { limit },
  })
}
