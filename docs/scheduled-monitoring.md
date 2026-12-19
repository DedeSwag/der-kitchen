# 定时监控与消息中心设计

> 实现日期：2026-08-31  
> 范围：Spring Boot 后端、Vue 管理后台、UniApp 小程序

## 1. 目标与边界

定时任务模块负责“按配置获取外部数据 → 判断是否出现新事件 → 去重持久化 → 给指定用户生成消息”。首期内置两种执行器：

- `recruitment`：抓取静态 HTML，通过 CSS Selector 提取招聘公告。
- `market_price`：读取 JSON 行情接口，按固定价格或相邻采样涨跌幅触发。

模块不把某个招聘网站或行情供应商写死在业务代码里。后续新增天气、物流、库存等监控时，只需实现 `MonitorExecutor` 并增加相应配置表单，不需要改动调度、运行日志和消息投递主链路。

招聘抓取面向服务端可直接获取内容的网页。依赖浏览器执行 JavaScript、验证码或登录态的网站，需要新增站点适配器或浏览器采集服务，不在通用 HTML 执行器中伪装支持。

## 2. 核心流程

```text
后台保存任务
  → 事务提交后动态注册/刷新 Cron
  → 调度线程触发 MonitorTaskRunner
  → 同任务单实例互斥
  → 对应 MonitorExecutor 获取并解析外部数据
  → 更新 runtime_state（基线/已见公告/上次价格）
  → 新事件写入 sys_monitor_event（task_id + event_key 唯一）
  → 为每位接收人分别写入 sys_notification 站内消息
  → 小程序每30秒刷新未读角标，消息中心读取并标记已读
```

配置增删改后无需重启服务。当前项目明确按单实例部署，因此执行互斥采用进程内任务 ID 锁；未来扩为多实例时，应把它替换成 PostgreSQL 租约或分布式锁，事件唯一键仍作为最后一道幂等保护。

## 3. 数据模型

| 表 | 用途 |
|---|---|
| `sys_monitor_task` | 任务基本信息、Cron、接收人 ID 数组 `recipient_ids`（JSONB）、JSON 配置、运行状态和执行器私有状态 |
| `sys_monitor_run_log` | 每次定时/手动执行的开始、结束、结果、新事件数和错误 |
| `sys_monitor_event` | 已确认的新事件，`(task_id, event_key)` 唯一防重 |
| `sys_notification` | 泛化后的用户消息；订单消息关联 `event_id`，监控消息关联 `monitor_event_id` |

这些关联均使用普通 ID 字段和索引，不创建数据库外键；应用服务负责校验接收人、任务和事件是否存在。

接收人采用多选：任务保存至少一个有效用户 ID，服务端去重并校验用户状态。每个新事件只存一条 `sys_monitor_event`，每位接收人各有一条 `sys_notification`，已读状态彼此独立；运行日志计数为新事件数，不是通知条数。事件本身不保存接收人，实际投递对象由通知记录表示。

当前无历史监控数据，`V3__monitor_multiple_recipients.sql` 直接删除任务与事件的旧 `recipient_id` 字段，不做历史数据兼容；已有 V1/V2 迁移文件保持不变。不要在有历史单人任务的数据库直接使用该脚本。

执行器状态放在 `runtime_state` JSONB 中，这是实现去重和跨重启延续的关键：招聘任务保存最近 300 个公告指纹，价格任务保存上次价格、阈值命中状态和上次提醒时间。

## 4. 触发语义

### 4.1 招聘公告

首次运行默认只建立基线，不把网站已有历史公告全部发给用户。配置 `notifyOnFirstRun=true` 可改变此行为。公告指纹由标题和链接计算 SHA-256；同一任务中已经出现过的公告不会再次通知。

示例配置：

```json
{
  "url": "https://example.com/jobs",
  "itemSelector": ".notice-list li",
  "titleSelector": "a.title",
  "linkSelector": "a.title",
  "dateSelector": ".date",
  "keyword": "招聘",
  "notifyOnFirstRun": false
}
```

### 4.2 金价 / 股票

首次运行只保存基准价格，从第二次采样开始判断。支持：

- `above`：价格大于等于阈值，只在由未命中跨入命中时提醒。
- `below`：价格小于等于阈值，只在由未命中跨入命中时提醒。
- `change_up`：较上次采样上涨百分比达到阈值。
- `change_down`：较上次采样下跌百分比达到阈值。
- `change_absolute`：较上次采样绝对涨跌百分比达到阈值。

涨跌幅条件使用 `coolDownMinutes` 限制重复提醒。`pricePath` 支持 `data.price`、`data.items[0].last` 这类简单 JSON 字段路径。

```json
{
  "url": "https://api.example.com/quote?symbol=AAPL",
  "symbol": "AAPL",
  "pricePath": "data.price",
  "condition": "change_up",
  "threshold": 3,
  "coolDownMinutes": 30
}
```

## 5. API

管理端接口均位于 `/api/v1/admin/monitor-tasks`：

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | `/` | 任务列表和下一次执行时间 |
| POST | `/` | 新建任务 |
| PUT | `/{id}` | 更新任务，监控规则变化时自动重建基线 |
| PUT | `/{id}/status` | 启用/停用，提交后立即注册/取消 Cron |
| POST | `/{id}/run` | 异步立即执行，停用任务也允许测试 |
| GET | `/{id}/runs` | 最近运行日志 |
| DELETE | `/{id}` | 逻辑删除并取消调度 |
| GET | `/recipients` | 可选的有效消息接收人 |

用户消息接口位于 `/api/v1/notifications`，提供列表、未读数、单条已读和全部已读。

新建/编辑请求使用 `recipientIds: [1, 2]`，列表/详情返回 `recipientIds` 和对应的 `recipientNames`，不再使用单值 `recipientId`。仅修改接收人不重建监控基线、不补发历史事件；修改后的接收人从后续新事件开始收到消息。接收人集合变化会递增配置版本，阻止旧执行快照继续向原接收人发消息。

## 6. 消息送达说明

当前完成的是可靠的站内消息：事件和消息持久化，小程序前台每 30 秒刷新角标，消息中心可下拉刷新、全部已读并复制来源链接。小程序完全退出时，微信不会允许普通业务无限制静默推送；真正的系统级微信提醒需要单独申请合适的订阅消息模板，并由用户授权订阅次数或取得长期订阅资格。现有订单订阅模板字段与监控消息不兼容，因此没有错误复用它。

若后续取得监控类模板，可在事件落库时再创建 `channel=wechat` 的投递记录，并为 `WechatSubscribeSender` 增加监控模板分支；站内消息链路无需变化。

## 7. 可靠性与安全

- HTTP 仅接受有效的 HTTP/HTTPS URL，连接超时 10 秒、读取超时 20 秒。
- HTML 响应超过 5MB 停止解析，避免异常页面占用过多内存。
- 任务执行失败不会覆盖上一次成功状态数据；错误保存在任务和运行日志中。
- 服务启动时会把上次进程遗留的 `running` 任务恢复为失败，避免界面永久显示“运行中”。
- 同任务运行互斥，重叠触发写入 `skipped` 日志。
- 每次规则变更递增配置版本；旧版本网络请求即使稍后返回，也只记为 `skipped`，不会覆盖新基线或产生消息。
- 事件唯一索引和通知唯一索引保证重复执行不会重复发消息。
- 配置接口仅管理员可访问，用户只能读取属于自己的消息。
