const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'

export class ApiError extends Error {
  readonly code: number
  readonly status: number

  constructor(message: string, code: number, status: number) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

export interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  header?: Record<string, string>
  showLoading?: boolean
  showError?: boolean
}

interface ApiResult<T = any> {
  code: number
  message: string
  data: T
}

// 登录和校验会话直接使用这一层，避免 401 再次触发登录。
export function send<T>(options: RequestOptions, token?: string): Promise<T> {
  return new Promise((resolve, reject) => {
    uni.request({
      url: `${BASE_URL}${options.url}`,
      method: options.method || 'GET',
      data: options.data,
      header: {
        'Content-Type': 'application/json',
        ...options.header,
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      success: ({ statusCode, data }) => {
        const result = data as ApiResult<T>
        if (statusCode >= 200 && statusCode < 300 && result?.code === 200) {
          resolve(result.data)
        } else {
          const message = result?.message || `请求失败(${statusCode})`
          reject(new ApiError(message, result?.code || statusCode, statusCode))
        }
      },
      fail: () => reject(new Error('网络异常，请检查连接')),
    })
  })
}

export function isUnauthorized(error: unknown) {
  return error instanceof ApiError && (error.status === 401 || error.code === 401)
}
