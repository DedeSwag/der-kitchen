export const statusLabels: Record<string, string> = {
  pending: '待接单', preparing: '备菜中', cooking: '烹饪中', completed: '已完成', cancelled: '已取消',
}

export const mealLabels: Record<string, string> = { breakfast: '早餐', lunch: '午餐', dinner: '晚餐' }
export const statusColors: Record<string, "warning" | "primary" | "success" | "info"> = {
  pending: 'warning', preparing: 'primary', cooking: 'primary', completed: 'success', cancelled: 'info',
}

export function mealLabel(date: string, meal: string) {
  const day = new Date(date + 'T00:00:00')
  const today = new Date()
  const tomorrow = new Date()
  tomorrow.setDate(today.getDate() + 1)
  const label = day.toDateString() === today.toDateString() ? '今日'
    : day.toDateString() === tomorrow.toDateString() ? '明日' : date.slice(5).replace('-', '/') + ' '
  return label + (mealLabels[meal] || meal)
}
