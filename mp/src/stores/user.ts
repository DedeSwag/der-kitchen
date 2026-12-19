import { defineStore } from 'pinia'
import { ref } from 'vue'
import { wxLogin, getMe } from '@/api/session'
import { isUnauthorized } from '@/utils/transport'
import type { LoginResponse, UserInfo } from '@/types'

export const useUserStore = defineStore('user', () => {
  const token = ref('')
  const userInfo = ref<UserInfo | null>(null)
  let loggingIn: Promise<string> | null = null

  const isLoggedIn = () => !!token.value
  const isAdmin = () => userInfo.value?.role === 'admin'

  // 启动、页面加载、过期续登共用一次登录。只有校验过的 token 才能直接使用。
  function silentLogin(): Promise<string> {
    if (token.value) return Promise.resolve(token.value)
    if (!loggingIn) {
      loggingIn = login().finally(() => { loggingIn = null })
    }
    return loggingIn
  }

  async function login() {
    const cached = uni.getStorageSync('token')
    if (cached) {
      try {
        return setSession(cached, await getMe(cached))
      } catch (error) {
        if (!isUnauthorized(error)) throw error
        clearSession()
      }
    }

    const { code } = await uni.login({ provider: 'weixin' })
    if (!code) throw new Error('微信登录失败，请重试')
    const data = await wxLogin(code)
    if (!data.token) throw new Error('未获取到登录凭证，请重试')
    return setSession(data.token, data)
  }

  function setSession(value: string, data: LoginResponse) {
    token.value = value
    userInfo.value = {
      id: data.userId,
      nickname: data.nickname,
      avatarUrl: data.avatarUrl || '',
      role: data.role,
    }
    uni.setStorageSync('token', value)
    uni.setStorageSync('userInfo', JSON.stringify(userInfo.value))
    return value
  }

  function clearSession() {
    token.value = ''
    userInfo.value = null
    uni.removeStorageSync('token')
    uni.removeStorageSync('userInfo')
  }

  function invalidateToken(expired: string) {
    if (expired === token.value) clearSession()
  }

  function logout() {
    clearSession()
    uni.reLaunch({ url: '/pages/home/index' })
  }

  return { token, userInfo, isLoggedIn, isAdmin, silentLogin, invalidateToken, logout }
})
