export interface ApiResult<T = any> {
  code: number
  message: string
  data: T
}

export interface PageResult<T = any> {
  records: T[]
  total: number
  pageNum: number
  pageSize: number
}

export interface LoginResponse {
  token?: string
  userId: number
  role: string
  nickname: string
  avatarUrl: string
}

export interface UserInfo {
  role: string
  nickname: string
  avatarUrl: string
}

export type CategoryKind = 'menu' | 'cuisine'

export interface Category {
  kind: CategoryKind
  dishCount?: number
  description?: string
  id: number
  name: string
  sortOrder: number
  status: string
}

export interface Dish {
  categoryName?: string
  cuisineName?: string
  cuisineId?: number | null
  region?: string
  servings?: number | null
  ingredients?: string
  steps?: string
  imageGenerated?: boolean
  id: number
  name: string
  description?: string
  imageUrl?: string
  thumbnailUrl?: string
  imageFileId: number
  categoryId: number
  cookingTime: number | null
  status: string
  isListed: boolean
  createTime: string
}

export interface FileUpload {
  fileId: number
  originalName: string
  url: string
  thumbnailUrl?: string
}

export interface Order {
  id: number
  userId: number
  mealType: string
  mealDate: string
  status: string
  userNickname?: string
  tasteTags: string[]
  dietaryNotes?: string
  specialRequests?: string
  items: OrderItem[]
  createTime: string
  updateTime: string
}

export interface OrderItem {
  id: number
  dishId: number
  dishName: string
  quantity: number
  isExtra: boolean
}

export interface OrderDetail extends Order {}

export interface AdminNotification {
  id: number
  orderId?: number
  monitorEventId?: number
  type: 'new_order' | 'items_added' | 'order_cancelled' | 'monitor_alert'
  title: string
  content: string
  linkUrl?: string
  read: boolean
  createTime: string
}

export type MonitorTaskType = 'recruitment' | 'market_price' | 'ablesci_checkin'

export interface MonitorTask {
  id: number
  name: string
  taskType: MonitorTaskType
  cronExpression: string
  recipientIds: number[]
  recipientNames: string[]
  enabled: boolean
  config: Record<string, any>
  lastRunTime?: string
  lastSuccessTime?: string
  nextRunTime?: string
  lastStatus: 'never' | 'running' | 'success' | 'failed'
  lastError?: string
  resultSummary?: string
  createTime: string
}

export interface MonitorTaskPayload {
  name: string
  taskType: MonitorTaskType
  cronExpression: string
  recipientIds: number[]
  enabled: boolean
  config: Record<string, any>
}

export interface MonitorRecipient {
  id: number
  nickname: string
  role: string
}

export interface MonitorRunLog {
  id: number
  triggerMode: 'scheduled' | 'manual'
  status: 'running' | 'success' | 'failed' | 'skipped'
  detectedCount: number
  startedTime: string
  finishedTime?: string
  errorMessage?: string
}

export interface RealtimeBootstrap {
  cursor: number
  pendingCount: number
}

export interface AdminRealtimeEvent {
  schemaVersion: 1
  eventId: number
  eventType: 'order_created' | 'items_added' | 'user_cancelled' | 'status_changed'
  orderId: number
  fromStatus?: string
  toStatus?: string
  itemCount?: number
  description: string
  createTime: string
  notification?: AdminNotification
}

export interface StatsOverview {
  todayOrders: number
  pendingOrders: number
  totalDishes: number
  weekOrders: number
}
