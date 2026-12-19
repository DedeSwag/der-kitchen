import { useUserStore } from '@/stores/user'
import { ApiError, isUnauthorized, send, type RequestOptions } from './transport'

export { ApiError } from './transport'

async function sendAuthorized<T>(options: RequestOptions, canRetry = true): Promise<T> {
  const user = useUserStore()
  const token = await user.silentLogin()
  try {
    return await send<T>(options, token)
  } catch (error) {
    if (!isUnauthorized(error)) throw error
    // 较晚返回的旧请求不能清掉刚换好的 token。
    user.invalidateToken(token)
    if (!canRetry) throw error
    if (!options.method || options.method === 'GET') return sendAuthorized<T>(options, false)

    // 写请求只刷新登录，由用户确认后再提交。
    await user.silentLogin()
    throw new ApiError('登录已刷新，请重新操作', 401, 401)
  }
}

export async function request<T = any>(options: RequestOptions): Promise<T> {
  if (options.showLoading) uni.showLoading({ title: '加载中...', mask: true })
  try {
    return await sendAuthorized<T>(options)
  } catch (error) {
    if (options.showError !== false) {
      uni.showToast({ title: error instanceof Error ? error.message : '请求失败', icon: 'none' })
    }
    throw error
  } finally {
    if (options.showLoading) uni.hideLoading()
  }
}

// 便捷方法
export const http = {
  get: <T = any>(url: string, data?: any) => request<T>({ url, method: 'GET', data }),
  post: <T = any>(url: string, data?: any) => request<T>({ url, method: 'POST', data }),
  put: <T = any>(url: string, data?: any) => request<T>({ url, method: 'PUT', data }),
  delete: <T = any>(url: string, data?: any) => request<T>({ url, method: 'DELETE', data }),
}
