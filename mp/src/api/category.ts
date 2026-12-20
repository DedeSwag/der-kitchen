import { http } from '@/utils/request'
import type { Category } from '@/types'

/** 获取分类列表 */
export function getCategories(kind: Category['kind'] = 'menu') {
  return http.get<Category[]>('/categories', { kind })
}

/** 获取管理端全部分类（包含隐藏分类） */
export function getAdminCategories(kind: Category['kind'] = 'menu') {
  return http.get<Category[]>('/admin/categories', { kind })
}
