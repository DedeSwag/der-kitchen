import { http } from '@/utils/request'

export { getMe, wxLogin } from './session'

/** 修改密码（管理员） */
export function changePassword(data: { oldPassword: string; newPassword: string }) {
  return http.post('/auth/change-password', data)
}
