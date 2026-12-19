<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { Plus, MoreFilled, ArrowRight } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createMonitorTask,
  deleteMonitorTask,
  getMonitorRecipients,
  getMonitorRunLogs,
  getMonitorTasks,
  getMonitorTask,
  runMonitorTask,
  setMonitorTaskEnabled,
  updateMonitorTask,
  getAbleSciAccount,
  saveAbleSciAccount,
} from '@/api/monitor'
import type {
  MonitorRecipient,
  MonitorRunLog,
  MonitorTask,
  MonitorTaskPayload,
  MonitorTaskType,
} from '@/types'

const loading = ref(false)
const saving = ref(false)
const tasks = ref<MonitorTask[]>([])
const recipients = ref<MonitorRecipient[]>([])
const dialogVisible = ref(false)
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailTaskId = ref<number | null>(null)
const detailTask = computed(() => tasks.value.find(task => task.id === detailTaskId.value))
const editingId = ref<number | null>(null)
const runLogs = ref<MonitorRunLog[]>([])
const account = ref({ configured: false, accountId: '', email: '' })
const accountVisible = ref(false)
const accountSaving = ref(false)
const accountForm = reactive({ email: '', password: '' })
let refreshTimer: ReturnType<typeof setInterval> | undefined

const cronPresets = [
  { label: '每 5 分钟', value: '0 */5 * * * *' },
  { label: '每 15 分钟', value: '0 */15 * * * *' },
  { label: '每小时', value: '0 0 * * * *' },
  { label: '每天 09:00', value: '0 0 9 * * *' },
]

const preset = ref('')
const extraRules = ref(false)
const enabledCount = computed(() => tasks.value.filter(task => task.enabled).length)
const failedCount = computed(() => tasks.value.filter(task => task.lastStatus === 'failed').length)

function scheduleLabel(cron: string) {
  return cronPresets.find(item => item.value === cron.trim())?.label || '自定义周期'
}

function changePreset(value: string) {
  if (value !== 'custom') form.cronExpression = value
}

function recipientLabel(item: MonitorRecipient) {
  const sameName = recipients.value.some(r => r.id !== item.id && r.nickname === item.nickname)
  return sameName ? `${item.nickname} · #${item.id}` : item.nickname
}

function resultLabel(task: MonitorTask) {
  if (task.lastStatus === 'failed') return task.lastError || '执行失败'
  if (task.lastStatus === 'success' && task.resultSummary) return task.resultSummary
  return statusLabel(task.lastStatus)
}

function compactTime(time: string) {
  const value = formatExecutionTime(time)
  const date = new Date()
  const today = date.toLocaleDateString('sv-SE', { timeZone: 'Asia/Shanghai' })
  date.setDate(date.getDate() + 1)
  const tomorrow = date.toLocaleDateString('sv-SE', { timeZone: 'Asia/Shanghai' })
  if (value.startsWith(today)) return '今天 ' + value.slice(11)
  if (value.startsWith(tomorrow)) return '明天 ' + value.slice(11)
  return value.slice(0, 4) === today.slice(0, 4) ? value.slice(5) : value
}

const form = reactive({
  name: '',
  taskType: 'recruitment' as MonitorTaskType,
  cronExpression: '0 */15 * * * *',
  recipientIds: [] as number[],
  enabled: true,
  checkin: { notifyOnSuccess: true },
  recruitment: {
    url: '',
    itemSelector: '',
    titleSelector: '',
    linkSelector: '',
    dateSelector: '',
    keyword: '',
    notifyOnFirstRun: false,
  },
  market: {
    url: '',
    symbol: '',
    pricePath: '',
    condition: 'above',
    threshold: undefined as number | undefined,
    coolDownMinutes: 30,
  },
})

const dialogTitle = computed(() => editingId.value ? '编辑监控任务' : '新建监控任务')

function taskTypeLabel(type: MonitorTaskType) {
  return ({ recruitment: '招聘公告', market_price: '金价 / 股票', ablesci_checkin: '科研通签到' })[type] || type
}

function selectTaskType() {
  if (form.taskType === 'ablesci_checkin') {
    if (!form.name) form.name = '科研通每日签到'
    form.cronExpression = '0 0 9 * * *'
  } else if (form.name === '科研通每日签到') {
    form.name = ''
    form.cronExpression = '0 */15 * * * *'
  }
  preset.value = cronPresets.some(p => p.value === form.cronExpression) ? form.cronExpression : 'custom'
}

async function openAccount() {
  account.value = await getAbleSciAccount()
  accountForm.email = account.value.email
  accountForm.password = ''
  accountVisible.value = true
}

async function saveAccount() {
  if (!accountForm.email.trim()) return ElMessage.warning('请输入科研通登录邮箱')
  accountSaving.value = true
  try {
    account.value = await saveAbleSciAccount({ ...accountForm, email: accountForm.email.trim() })
    accountForm.password = ''
    accountVisible.value = false
    ElMessage.success('账号已保存')
  } finally {
    accountSaving.value = false
  }
}

async function refreshTasks() {
  const previous = detailTask.value
  tasks.value = await getMonitorTasks()
  if (!detailVisible.value || !previous) return
  const current = detailTask.value
  if (!current) {
    detailVisible.value = false
  } else if (current.lastRunTime !== previous.lastRunTime || current.lastStatus !== previous.lastStatus) {
    await refreshDetails()
  }
}

function statusLabel(status: string) {
  return ({ never: '未运行', running: '运行中', success: '正常', failed: '失败', skipped: '已跳过' } as Record<string, string>)[status] || status
}

const detailRules = computed(() => {
  const task = detailTask.value
  if (!task) return []
  const config = task.config
  if (task.taskType === 'ablesci_checkin') {
    return [
      { label: '登录账号', value: account.value.accountId === config.accountId ? account.value.email : '账号已更换，请重新编辑任务' },
      { label: '成功通知', value: config.notifyOnSuccess === false ? '关闭' : '开启' },
    ]
  }
  if (task.taskType === 'recruitment') {
    return [
      { label: '招聘网页', value: config.url },
      { label: '公告项选择器', value: config.itemSelector },
      { label: '标题选择器', value: config.titleSelector },
      { label: '链接选择器', value: config.linkSelector || '使用标题元素' },
      { label: '日期选择器', value: config.dateSelector || '未设置' },
      { label: '标题关键词', value: config.keyword || '不限' },
      { label: '首次提醒', value: config.notifyOnFirstRun ? '开启' : '关闭' },
    ]
  }
  const conditions: Record<string, string> = {
    above: '价格高于或等于阈值', below: '价格低于或等于阈值',
    change_up: '较上次上涨达到阈值（%）', change_down: '较上次下跌达到阈值（%）',
    change_absolute: '较上次绝对涨跌达到阈值（%）',
  }
  return [
    { label: '行情接口', value: config.url },
    { label: '标的名称', value: config.symbol },
    { label: '价格字段路径', value: config.pricePath },
    { label: '触发条件', value: conditions[config.condition] || config.condition },
    { label: '阈值', value: config.threshold },
    { label: '提醒冷却', value: `${config.coolDownMinutes ?? 30} 分钟` },
  ]
})

function statusType(status: string) {
  return ({ never: 'info', running: 'warning', success: 'success', failed: 'danger' } as Record<string, any>)[status] || 'info'
}

function formatExecutionTime(value?: string | null, emptyText = '—') {
  // 后端返回本地时间，直接截取到分钟，不进行浏览器时区转换。
  return value ? value.replace('T', ' ').slice(0, 16) : emptyText
}

async function fetchData() {
  loading.value = true
  try {
    const [taskData, recipientData, accountData] = await Promise.all([
      getMonitorTasks(), getMonitorRecipients(), getAbleSciAccount().catch(() => account.value),
    ])
    tasks.value = taskData
    recipients.value = recipientData
    account.value = accountData
  } finally {
    loading.value = false
  }
}

function resetForm() {
  editingId.value = null
  form.name = ''
  form.taskType = 'recruitment'
  form.cronExpression = '0 */15 * * * *'
  preset.value = form.cronExpression
  extraRules.value = false
  form.recipientIds = []
  form.enabled = true
  form.checkin.notifyOnSuccess = true
  Object.assign(form.recruitment, {
    url: '', itemSelector: '', titleSelector: '', linkSelector: '',
    dateSelector: '', keyword: '', notifyOnFirstRun: false,
  })
  Object.assign(form.market, {
    url: '', symbol: '', pricePath: '', condition: 'above',
    threshold: undefined, coolDownMinutes: 30,
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(task: MonitorTask) {
  resetForm()
  editingId.value = task.id
  form.name = task.name
  form.taskType = task.taskType
  form.cronExpression = task.cronExpression
  preset.value = cronPresets.some(p => p.value === form.cronExpression) ? form.cronExpression : 'custom'
  form.recipientIds = [...task.recipientIds]
  form.enabled = task.enabled
  if (task.taskType === 'recruitment') {
    Object.assign(form.recruitment, task.config)
    extraRules.value = !!(task.config.linkSelector || task.config.dateSelector || task.config.keyword)
  } else if (task.taskType === 'market_price') {
    Object.assign(form.market, task.config)
  } else {
    form.checkin.notifyOnSuccess = task.config.notifyOnSuccess !== false
  }
  dialogVisible.value = true
}

function buildPayload(): MonitorTaskPayload {
  if (!form.name.trim()) throw new Error('请输入任务名称')
  if (!form.recipientIds.length) throw new Error('请至少选择一位消息接收人')
  if (!form.cronExpression.trim()) throw new Error('请输入 Cron 表达式')
  const config: Record<string, any> = form.taskType === 'ablesci_checkin'
    ? { accountId: account.value.accountId, ...form.checkin }
    : form.taskType === 'recruitment'
    ? { ...form.recruitment }
    : { ...form.market }
  if (form.taskType === 'ablesci_checkin') {
    if (!account.value.configured) throw new Error('请先设置科研通账号')
  } else if (!config.url?.trim()) throw new Error('请输入数据来源地址')
  return {
    name: form.name.trim(),
    taskType: form.taskType,
    cronExpression: form.cronExpression.trim(),
    recipientIds: [...form.recipientIds],
    enabled: form.enabled,
    config,
  }
}

async function save() {
  let payload: MonitorTaskPayload
  try {
    payload = buildPayload()
  } catch (error: any) {
    ElMessage.warning(error.message)
    return
  }
  saving.value = true
  try {
    if (editingId.value) await updateMonitorTask(editingId.value, payload)
    else await createMonitorTask(payload)
    ElMessage.success(editingId.value ? '任务已更新' : '任务已创建')
    dialogVisible.value = false
    await fetchData()
  } finally {
    saving.value = false
  }
}

async function toggle(task: MonitorTask, enabled: boolean) {
  try {
    await setMonitorTaskEnabled(task.id, enabled)
    task.enabled = enabled
    ElMessage.success(enabled ? '任务已启用' : '任务已停用')
    await fetchData()
  } catch {
    task.enabled = !enabled
  }
}

async function runNow(task: MonitorTask) {
  await runMonitorTask(task.id)
  ElMessage.success('已提交执行，请稍后查看运行记录')
  task.lastStatus = 'running'
}

async function remove(task: MonitorTask) {
  const confirmed = await ElMessageBox.confirm(`确定删除“${task.name}”吗？历史执行记录将保留在数据库中。`, '删除任务', { type: 'warning' }).catch(() => false)
  if (!confirmed) return
  await deleteMonitorTask(task.id)
  ElMessage.success('任务已删除')
  await fetchData()
}

async function refreshDetails() {
  const id = detailTaskId.value
  if (id === null) return
  detailLoading.value = true
  try {
    const [task, logs] = await Promise.all([getMonitorTask(id), getMonitorRunLogs(id)])
    if (detailTaskId.value !== id) return
    const index = tasks.value.findIndex(item => item.id === id)
    if (index !== -1) tasks.value[index] = task
    runLogs.value = logs
  } finally {
    if (detailTaskId.value === id) detailLoading.value = false
  }
}

async function showDetails(task: MonitorTask) {
  detailTaskId.value = task.id
  runLogs.value = []
  detailVisible.value = true
  await refreshDetails()
}

function editFromDetails() {
  const task = detailTask.value
  if (!task) return
  detailVisible.value = false
  openEdit(task)
}

function onVisibilityChange() {
  if (!document.hidden) refreshTasks().catch(() => {})
}

function needsRefresh(task: MonitorTask) {
  if (task.lastStatus === 'running') return true
  if (!task.enabled || !task.nextRunTime) return false
  // 服务端返回北京时间。到点再取结果，避免空闲时反复请求。
  const due = Date.parse(task.nextRunTime.replace(' ', 'T') + '+08:00')
  return Date.now() >= due + 500
}

onMounted(() => {
  fetchData()
  document.addEventListener('visibilitychange', onVisibilityChange)
  refreshTimer = setInterval(() => {
    if (!document.hidden && tasks.value.some(needsRefresh)) refreshTasks().catch(() => {})
  }, 3000)
})
onUnmounted(() => {
  clearInterval(refreshTimer)
  document.removeEventListener('visibilitychange', onVisibilityChange)
})
</script>

<template>
  <div class="monitor-page">
    <div class="task-heading">
      <div>共 {{ tasks.length }} 项任务 <span>已启用 {{ enabledCount }} 项</span>
        <span v-if="failedCount" class="error-text">{{ failedCount }} 项异常</span>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建任务</el-button>
    </div>

    <div v-loading="loading" class="task-table panel">
      <div class="task-row labels">
        <span>任务与接收人</span><span>执行周期</span><span>上次结果</span><span>启用</span><span>操作</span>
      </div>
      <div v-for="task in tasks" :key="task.id" class="task-row">
        <div class="task-info">
          <button class="task-name link-button" @click="showDetails(task)">
            <span>{{ task.name }}</span><el-icon><ArrowRight /></el-icon>
          </button>
          <small>{{ task.recipientNames.join('、') || '未设置接收人' }}</small>
        </div>
        <div class="schedule" :title="task.cronExpression">
          {{ scheduleLabel(task.cronExpression) }}
          <small>{{ !task.enabled ? '已停用' : task.nextRunTime ? '下次 ' + compactTime(task.nextRunTime).replace('今天 ', '') : '下次时间待定' }}</small>
        </div>
        <div class="result">
          <button class="result-label" :class="task.lastStatus" :title="resultLabel(task)" @click="showDetails(task)">
            <span>{{ resultLabel(task) }}</span>
          </button>
          <small v-if="task.lastRunTime" :title="formatExecutionTime(task.lastRunTime)">{{ compactTime(task.lastRunTime) }}</small>
        </div>
        <el-switch :model-value="task.enabled" :aria-label="'启用' + task.name" @change="v => toggle(task, Boolean(v))" />
        <div class="task-actions">
          <el-button text type="primary" :disabled="task.lastStatus === 'running'" @click="runNow(task)">
            {{ task.lastStatus === 'failed' ? '重试' : task.lastStatus === 'running' ? '执行中' : '立即执行' }}
          </el-button>
          <el-dropdown trigger="click">
            <el-button text :icon="MoreFilled" :aria-label="task.name + '更多操作'" />
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="openEdit(task)">编辑任务</el-dropdown-item>
                <el-dropdown-item divided @click="remove(task)"><span class="error-text">删除任务</span></el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
      <el-empty v-if="!loading && !tasks.length" :image-size="90" description="还没有监控任务" />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="680px" top="5vh" class="task-dialog" destroy-on-close>
      <el-form label-width="110px">
        <el-form-item label="任务名称" required>
          <el-input v-model="form.name" maxlength="100" placeholder="输入便于识别的任务名称" />
        </el-form-item>
        <el-form-item label="监控类型" required>
          <el-radio-group v-model="form.taskType" :disabled="!!editingId" @change="selectTaskType">
            <el-radio-button value="recruitment">招聘公告</el-radio-button>
            <el-radio-button value="market_price">金价 / 股票</el-radio-button>
            <el-radio-button value="ablesci_checkin">科研通签到</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="消息接收人" required>
          <el-select v-model="form.recipientIds" multiple filterable clearable
            placeholder="请选择消息接收人（可多选）" style="width:100%">
            <el-option v-for="item in recipients" :key="item.id" :value="item.id" :label="recipientLabel(item)" />
          </el-select>
        </el-form-item>
        <el-form-item label="执行周期" required>
          <el-select v-model="preset" aria-label="执行周期" @change="changePreset">
            <el-option v-for="item in cronPresets" :key="item.value" :label="item.label" :value="item.value" />
            <el-option label="自定义" value="custom" />
          </el-select>
          <div class="form-tip">按北京时间执行</div>
        </el-form-item>
        <el-form-item v-if="preset === 'custom'" label="Cron 表达式" required>
          <el-input v-model="form.cronExpression" maxlength="64" placeholder="0 30 9 * * MON-FRI" aria-label="Cron 表达式" clearable />
          <div class="form-tip">依次填写秒、分、时、日、月、周。例如 0 30 9 * * MON-FRI 表示工作日 09:30。</div>
        </el-form-item>

        <template v-if="form.taskType === 'recruitment'">
          <el-divider content-position="left">网页抓取规则</el-divider>
          <el-form-item label="招聘网页" required>
            <el-input v-model="form.recruitment.url" placeholder="https://example.com/jobs" />
          </el-form-item>
          <el-form-item label="公告项选择器" required>
            <el-input v-model="form.recruitment.itemSelector" placeholder="例如 .notice-list li" />
          </el-form-item>
          <el-form-item label="标题选择器" required>
            <el-input v-model="form.recruitment.titleSelector" placeholder="例如 a.title" />
          </el-form-item>
          <button type="button" class="extra-toggle" :aria-expanded="extraRules" @click="extraRules = !extraRules">
            {{ extraRules ? '收起' : '展开' }}链接、日期与关键词设置
          </button>
          <template v-if="extraRules">
            <el-form-item label="链接选择器">
              <el-input v-model="form.recruitment.linkSelector" placeholder="留空时使用标题元素" />
            </el-form-item>
            <el-form-item label="日期选择器">
              <el-input v-model="form.recruitment.dateSelector" placeholder="例如 .date（可选）" />
            </el-form-item>
            <el-form-item label="标题关键词">
              <el-input v-model="form.recruitment.keyword" placeholder="只监控包含该词的公告（可选）" />
            </el-form-item>
          </template>
          <el-form-item label="首次提醒">
            <el-switch v-model="form.recruitment.notifyOnFirstRun" />
            <span class="inline-tip">{{ form.recruitment.notifyOnFirstRun ? '首次运行也会推送历史公告' : '首次只记录现有公告，之后有新增再提醒' }}</span>
          </el-form-item>
        </template>

        <template v-else-if="form.taskType === 'market_price'">
          <el-divider content-position="left">行情接口规则</el-divider>
          <el-form-item label="行情接口" required>
            <el-input v-model="form.market.url" placeholder="返回 JSON 的 HTTP/HTTPS 地址" />
          </el-form-item>
          <el-form-item label="标的名称" required>
            <el-input v-model="form.market.symbol" placeholder="例如：黄金、AAPL、贵州茅台" />
          </el-form-item>
          <el-form-item label="价格字段路径" required>
            <el-input v-model="form.market.pricePath" placeholder="例如 data.price 或 data.items[0].last" />
          </el-form-item>
          <el-form-item label="触发条件" required>
            <el-select v-model="form.market.condition" style="width:100%">
              <el-option label="价格高于或等于阈值" value="above" />
              <el-option label="价格低于或等于阈值" value="below" />
              <el-option label="较上次上涨达到阈值（%）" value="change_up" />
              <el-option label="较上次下跌达到阈值（%）" value="change_down" />
              <el-option label="较上次绝对涨跌达到阈值（%）" value="change_absolute" />
            </el-select>
            <div class="form-tip">首次运行只记录基准价格，从第二次采样起提醒。</div>
          </el-form-item>
          <el-form-item label="阈值" required>
            <el-input-number v-model="form.market.threshold" :min="0.0001" :precision="4" style="width:100%" />
          </el-form-item>
          <el-form-item label="提醒冷却">
            <el-input-number v-model="form.market.coolDownMinutes" :min="0" :max="10080" />
            <span class="inline-tip">分钟，冷却期内不重复提醒涨跌幅</span>
          </el-form-item>
        </template>

        <template v-else>
          <el-divider content-position="left">科研通签到</el-divider>
          <el-form-item label="登录账号">
            <span>{{ account.configured ? account.email : '尚未设置' }}</span>
            <el-button text type="primary" @click="openAccount">设置账号</el-button>
          </el-form-item>
          <el-form-item label="成功通知">
            <el-switch v-model="form.checkin.notifyOnSuccess" />
            <span class="inline-tip">每天确认后发送一次站内消息</span>
          </el-form-item>
          <el-alert type="info" :closable="false" title="登录过期时自动重登。当天已签到则直接确认。" />
        </template>

        <el-form-item label="启用任务">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="accountVisible" title="科研通账号" width="480px" @closed="accountForm.password = ''">
      <el-form label-width="80px" @submit.prevent="saveAccount">
        <el-form-item label="登录邮箱"><el-input v-model="accountForm.email" autocomplete="username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="accountForm.password" type="password" show-password autocomplete="new-password" :placeholder="account.configured ? '留空保留原密码' : '输入登录密码'" /></el-form-item>
        <p class="form-tip">账号仅保存在服务器私有配置中。修改密码会重新建立登录状态。更换账号后请编辑签到任务并保存。</p>
      </el-form>
      <template #footer><el-button @click="accountVisible = false">取消</el-button><el-button type="primary" :loading="accountSaving" @click="saveAccount">保存账号</el-button></template>
    </el-dialog>

    <el-dialog v-model="detailVisible" :title="`${detailTask?.name || '任务'} · 详情`" width="min(860px, 94vw)" top="5vh" class="task-dialog" destroy-on-close>
      <div v-loading="detailLoading" v-if="detailTask" class="task-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="任务类型">{{ taskTypeLabel(detailTask.taskType) }}</el-descriptions-item>
          <el-descriptions-item label="启用状态">{{ detailTask.enabled ? '已启用' : '已停用' }}</el-descriptions-item>
          <el-descriptions-item label="运行状态"><el-tag :type="statusType(detailTask.lastStatus)">{{ statusLabel(detailTask.lastStatus) }}</el-tag></el-descriptions-item>
          <el-descriptions-item label="接收人">{{ detailTask.recipientNames.join('、') }}</el-descriptions-item>
          <el-descriptions-item label="Cron 表达式" :span="2"><code>{{ detailTask.cronExpression }}</code> <span class="inline-tip">北京时间</span></el-descriptions-item>
          <el-descriptions-item label="上次执行">{{ formatExecutionTime(detailTask.lastRunTime, '尚未运行') }}</el-descriptions-item>
          <el-descriptions-item label="下次执行">{{ formatExecutionTime(detailTask.nextRunTime, detailTask.enabled ? '—' : '已停用') }}</el-descriptions-item>
          <el-descriptions-item label="上次成功">{{ formatExecutionTime(detailTask.lastSuccessTime, '暂无成功记录') }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatExecutionTime(detailTask.createTime) }}</el-descriptions-item>
          <el-descriptions-item v-if="detailTask.taskType === 'ablesci_checkin'" label="最近签到结果" :span="2">{{ detailTask.resultSummary || '暂无已确认签到记录' }}</el-descriptions-item>
          <el-descriptions-item label="异常信息" :span="2"><span :class="{ 'error-text': detailTask.lastError }">{{ detailTask.lastError || '无' }}</span></el-descriptions-item>
        </el-descriptions>
        <el-divider content-position="left">任务配置</el-divider>
        <el-descriptions :column="1" border>
          <el-descriptions-item v-for="rule in detailRules" :key="rule.label" :label="rule.label">{{ rule.value ?? '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-divider content-position="left">最近运行记录</el-divider>
      <el-table :data="runLogs" empty-text="暂无执行记录" max-height="300">
        <el-table-column label="开始时间" width="165">
          <template #default="{ row }">{{ formatExecutionTime(row.startedTime) }}</template>
        </el-table-column>
        <el-table-column label="触发" width="85">
          <template #default="{ row }">{{ row.triggerMode === 'manual' ? '手动' : '定时' }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }"><el-tag :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="detectedCount" label="新事件" width="80" />
        <el-table-column prop="errorMessage" label="说明" min-width="200">
          <template #default="{ row }">{{ row.errorMessage || '—' }}</template>
        </el-table-column>
      </el-table>
      </div>
      <template #footer>
        <el-button v-if="detailTask?.taskType === 'ablesci_checkin'" @click="openAccount">设置账号</el-button>
        <el-button :loading="detailLoading" @click="refreshDetails">刷新</el-button>
        <el-button type="primary" :disabled="!detailTask" @click="editFromDetails">编辑任务</el-button>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.task-heading, .task-actions, .task-name, .result-label { display: flex; align-items: center; }
.task-heading {
  justify-content: space-between; gap: 12px; margin-bottom: 16px; color: var(--text-regular);
  span { margin-left: 16px; }
}
.task-table { padding: 0; overflow: hidden; min-height: 105px; }
.task-row {
  display: grid;
  grid-template-columns: 1.35fr 1fr 1.1fr 68px 116px;
  gap: 16px; align-items: center; padding: 21px 24px;
  & + & { border-top: 1px solid var(--border-color); }
  > * { min-width: 0; }
  small { display: block; font-size: 13px; color: var(--text-secondary); margin-top: 4px; overflow-wrap: anywhere; }
  &.labels { background: #faf9f7; padding-block: 13px; font-size: 13px; color: var(--text-secondary); }
  &.labels span:last-child { padding-left: 10px; }
}
.task-name {
  font-size: 15px; font-weight: 600; text-align: left; gap: 5px; overflow-wrap: anywhere;
  .el-icon { color: var(--text-secondary); font-size: 12px; flex-shrink: 0; }
}
.result-label {
  max-width: 100%; gap: 8px; text-align: left; color: var(--text-secondary);
  &::before { content: ''; width: 7px; height: 7px; border-radius: 50%; background: currentColor; flex-shrink: 0; }
  span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  &.success { color: var(--color-success); }
  &.failed { color: var(--color-danger); }
  &.running { color: var(--color-warning); }
  &:hover span { text-decoration: underline; }
}
.task-actions {
  justify-content: space-between;
  .el-button { padding-inline: 9px; }
  :deep(.el-dropdown .el-button) { font-size: 18px; color: var(--text-secondary); }
}
.extra-toggle { color: var(--color-primary); margin: 0 0 18px 110px; }
@media (max-width: 960px) {
  .task-row { grid-template-columns: 1.2fr 1fr 1fr 48px 112px; gap: 10px; padding: 18px 14px; }
}
@media (max-width: 840px) {
  .task-row { grid-template-columns: minmax(0, 1fr) auto; gap: 12px; }
  .task-row.labels { display: none; }
  .task-row .el-switch { grid-row: 1; grid-column: 2; justify-self: end; }
  .schedule { grid-column: 1/-1; display: flex; gap: 10px; align-items: baseline; flex-wrap: wrap; }
  .schedule small { margin: 0; }
  .task-heading span { display: block; margin: 0; }
}
.task-detail { overflow-wrap:anywhere; }
.task-detail :deep(.el-descriptions__label) { white-space:nowrap; width:110px; }
.task-detail :deep(.el-table .cell) { white-space:normal; overflow-wrap:anywhere; }
.error-text { color:var(--el-color-danger); }
code { color:var(--text-regular); background:var(--bg-page); padding:2px 5px; border-radius:4px; }
.form-tip { color:var(--text-secondary); font-size:12px; margin-top:5px; line-height:1.5; }
.inline-tip { color:var(--text-secondary); font-size:12px; margin-left:10px; }
:deep(.task-dialog .el-dialog__body) { max-height:calc(90vh - 150px); overflow-y:auto; }
@media (max-width: 560px) {
  :deep(.task-dialog .el-form-item) { display: block; }
  :deep(.task-dialog .el-form-item__label) { width: auto !important; }
  :deep(.task-dialog .el-radio-button__inner) { font-size: 12px; padding-inline: 9px; }
  .extra-toggle { margin-left: 0; }
  .inline-tip { margin: 0; flex-basis: 100%; line-height: 1.5; }
}
</style>
