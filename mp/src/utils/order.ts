import type { OrderItem } from '@/types'

export const mealOptions = [
  { label: '今日午餐', value: 'today_lunch' },
  { label: '今日晚餐', value: 'today_dinner' },
  { label: '明日早餐', value: 'tomorrow_breakfast' },
  { label: '明日午餐', value: 'tomorrow_lunch' },
  { label: '明日晚餐', value: 'tomorrow_dinner' },
]

export const statusLabels: Record<string, string> = {
  pending: '待接单', preparing: '备菜中', cooking: '烹饪中', completed: '已完成', cancelled: '已取消',
}

// 追加菜品保留独立明细，列表和详情的统计按菜品合并。
export function summarizeItems(items: OrderItem[]) {
  const counts = new Map<number, { name: string; quantity: number }>()
  let portions = 0
  for (const item of items) {
    portions += item.quantity
    const previous = counts.get(item.dishId)
    if (previous) previous.quantity += item.quantity
    else counts.set(item.dishId, { name: item.dishName, quantity: item.quantity })
  }
  const preview = [...counts.values()].slice(0, 2).map(item => `${item.name} ×${item.quantity}`).join('、')
  return {
    dishes: counts.size,
    portions,
    preview: counts.size > 2 ? preview + ' 等' : preview,
  }
}

export interface MealRequest {
  mealType: 'breakfast' | 'lunch' | 'dinner'
  mealDate: string
}

function formatLocalDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function dateAfter(days: number, base = new Date()) {
  const date = new Date(base.getTime())
  date.setDate(date.getDate() + days)
  return date
}

export function mealDay(selection: string, base?: Date) {
  return dateAfter(selection.startsWith('tomorrow_') ? 1 : 0, base)
}

export function toMealRequest(selection: string, base?: Date): MealRequest {
  const match = /^(today|tomorrow)_(breakfast|lunch|dinner)$/.exec(selection)
  if (!match) {
    throw new Error('用餐时段不合法')
  }
  return {
    mealType: match[2] as MealRequest['mealType'],
    mealDate: formatLocalDate(mealDay(selection, base)),
  }
}

export function formatMealLabel(mealDate: string, mealType: string): string {
  const mealNames: Record<string, string> = {
    breakfast: '早餐',
    lunch: '午餐',
    dinner: '晚餐',
  }
  let dateLabel = mealDate
  if (mealDate === today()) {
    dateLabel = '今日'
  } else if (mealDate === formatLocalDate(dateAfter(1))) {
    dateLabel = '明日'
  } else {
    const parts = mealDate.split('-')
    if (parts.length === 3) {
      dateLabel = `${Number(parts[1])}月${Number(parts[2])}日`
    }
  }
  return `${dateLabel}${mealNames[mealType] || mealType}`
}

export function today(): string {
  return formatLocalDate(new Date())
}
