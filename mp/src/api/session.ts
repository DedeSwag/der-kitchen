import { send } from '@/utils/transport'
import type { LoginResponse } from '@/types'

/** 微信登录 */
export function wxLogin(code: string) {
  return send<LoginResponse>({ url: '/auth/wx-login', method: 'POST', data: { code } })
}

/** 获取当前用户信息 */
export function getMe(token: string) {
  return send<LoginResponse>({ url: '/auth/me' }, token)
}
