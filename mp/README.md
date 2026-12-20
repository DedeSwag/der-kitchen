# 陈哥厨房 - 微信小程序端

> 家庭私人点餐系统 · 用户端 + 管理员轻量接单  
> 版本：V1.0.0  
> 技术栈：uni-app + Vue 3 + TypeScript + Pinia + Vite

---

## 一、项目简介

「陈哥厨房」是一款极简私密的家庭点菜微信小程序。老婆线上轻松点菜，陈哥后台管理菜品、接收订单、掌控做菜进度，替代口头沟通。

**核心能力：**
- 用户端可按菜系、分类和时间选菜，搜索食材或地方别称，查看食谱、勾选备料、下单及跟踪进度。
- 消息端：接收招聘公告、行情阈值等定时监控提醒
- 管理员端：接单工作台 → 订单状态流转 → 快速上下架

---

## 二、目录结构

```
mp/
├── index.html                # H5 入口
├── package.json              # 依赖管理
├── vite.config.ts            # Vite 配置
├── tsconfig.json             # TypeScript 配置
├── tests/order.test.mjs      # 购物车、餐次、订单摘要和收藏测试
└── src/
    ├── App.vue               # 应用入口组件（静默登录）
    ├── main.ts               # 应用创建（Pinia 注入）
    ├── pages.json            # 路由 & tabBar 配置
    ├── manifest.json         # 小程序 appid、权限声明
    ├── uni.scss              # uni-app 全局变量
    ├── api/                  # API 接口层
    │   ├── auth.ts           # 账号接口
    │   ├── session.ts        # 微信登录和会话校验
    │   ├── category.ts       # 分类接口
    │   ├── dish.ts           # 菜品接口（用户端 + 管理端）
    │   ├── favorite.ts       # 收藏接口
    │   └── order.ts          # 订单接口（用户端 + 管理端）
    ├── components/           # 公共组件
    │   ├── CartBar.vue       # 底部购物车浮层
    │   ├── Confetti.vue      # 下单成功撒花动效
    │   ├── DishCard.vue      # 菜品卡片（双列布局）
    │   ├── DishPhoto.vue     # 缩略图、大图、预览与加载失败回退
    │   ├── DishQuantity.vue  # 共享份数控件
    │   ├── Empty.vue         # 空状态占位
    │   ├── NetworkBar.vue    # 网络状态提示
    │   ├── OrderCard.vue     # 订单卡片
    │   └── Skeleton.vue      # 骨架屏
    ├── composables/          # 组合式函数
    │   ├── useAuth.ts        # 登录守卫 / 权限检查
    │   └── useLoadMore.ts    # 分页加载 + 下拉刷新
    ├── pages/                # 页面
    │   ├── home/index.vue    # 首页（菜品浏览 + 快速点菜）
    │   ├── dish/detail.vue   # 菜品详情页
    │   ├── order/
    │   │   ├── confirm.vue   # 确认下单页
    │   │   ├── list.vue      # 订单列表页
    │   │   └── detail.vue    # 订单详情页
    │   ├── mine/
    │   │   ├── index.vue     # 个人中心
    │   │   └── favorites.vue # 我的收藏
    │   └── admin/
    │       ├── workbench.vue # 接单工作台
    │       └── listing.vue   # 快速上下架
    ├── stores/               # Pinia 状态管理
    │   ├── user.ts           # 用户 token、角色、登录/登出
    │   ├── cart.ts           # 购物车、临时加菜、再来一单、提交状态
    │   ├── favorites.ts      # 首页、详情和收藏页的收藏状态
    │   └── app.ts            # 全局状态（用餐时段、待处理数）
    ├── styles/
    │   └── global.scss       # 全局 CSS 变量 & 重置样式
    ├── types/
    │   └── index.ts          # TypeScript 类型定义
    ├── utils/
    │   ├── transport.ts      # 基础请求和接口错误处理
    │   └── request.ts        # HTTP 请求封装（自动鉴权、401 重登）
    └── static/tab/           # tabBar 图标资源
```

---

## 三、页面路由

| 路径 | 页面名称 | 说明 |
|------|----------|------|
| `/pages/home/index` | 首页 | 菜系与分类组合筛选，支持用时和关键词，默认 Tab 页 |
| `/pages/dish/detail` | 菜品详情 | 预览大图、份量、食材勾选、复制清单、做法和加购 |
| `/pages/order/confirm` | 确认订单 | 选时段、备注口味、提交 |
| `/pages/order/list` | 订单列表 | 进行中/历史，Tab 页 |
| `/pages/order/detail` | 订单详情 | 状态进度、菜品明细、操作按钮 |
| `/pages/mine/index` | 个人中心 | 头像、收藏入口，Tab 页 |
| `/pages/mine/favorites` | 我的收藏 | 收藏列表快速加购 |
| `/pages/mine/messages` | 消息中心 | 监控提醒、未读状态与来源链接 |
| `/pages/admin/workbench` | 接单工作台 | 管理员接单/推进状态 |
| `/pages/admin/listing` | 快速上下架 | 管理员批量上下架菜品 |

**底部 TabBar（用户端）：**
| Tab | 图标 | 页面 |
|-----|------|------|
| 点菜 | home | `/pages/home/index` |
| 订单 | order | `/pages/order/list` |
| 我的 | mine | `/pages/mine/index` |

> 管理员从「我的」进入接单工作台和快速上下架。配置 `VITE_ADMIN_WEB_URL` 后可复制电脑端后台地址。

---

## 四、核心技术方案

### 4.1 登录认证

- 采用微信 `wx.login()` 静默登录，用户无感知
- 页面首次请求时统一登录，已有本地令牌时先校验会话，登录成功后再刷新消息角标
- Token 存储在 `uni.Storage` + Pinia
- 请求拦截器自动带 `Authorization: Bearer <token>`
- 401 时自动尝试重新登录

### 4.2 状态管理（Pinia）

| Store | 职责 |
|-------|------|
| `user` | token、用户信息、角色判断、登录/登出 |
| `cart` | 购物车菜品列表、数量增减、加菜模式、批量添加（复刻） |
| `app` | 用餐时段、菜单更新标记和消息角标 |
| `favorites` | 跨页面同步已收藏菜品，防止连续点击重复提交 |

### 4.3 请求封装

- 基础地址：`http://localhost:8080/api/v1`
- 自动附加 Token
- 统一错误处理（toast 提示）
- 收到 401 后重新登录，GET 最多自动重试一次，下单、加菜等写操作由用户重新确认
- 便捷方法：`http.get / http.post / http.put / http.delete`

### 4.4 数据类型

```typescript
UserInfo { id, nickname, avatarUrl, role }
Category { id, kind, name, description?, sortOrder, status }
Dish { id, name, categoryId, cuisineId?, region?, imageFileId?, thumbnailUrl?, imageUrl?,
       imageGenerated?, description?, cookingTime?, servings?, ingredients?, steps?, status, isListed }
CartItem { dish: Dish, quantity }
Order { id, userId, mealType, mealDate, status, tasteTags, dietaryNotes, specialRequests, items, createTime, updateTime }
OrderItem { id, dishId, dishName, quantity, isExtra }
PageResult<T> { records, total, pageNum, pageSize }
```

### 4.5 订单状态流转

```
pending（待接单） → preparing（备菜中） → cooking（烹饪中） → completed（已完成）
    ↓
cancelled（已取消）
```

### 4.6 设计规范

| 属性 | 值 |
|------|-----|
| 主色 | `#FF6B35` |
| 辅色 | `#2EC4B6` |
| 背景 | `#F8F8F8` |
| 卡片圆角 | `12rpx` |
| 正文字号 | `28rpx` |
| 字体 | PingFang SC / -apple-system |

---

## 五、API 接口清单

### 用户端

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/auth/wx-login` | 微信登录 |
| GET | `/auth/me` | 获取当前用户信息 |
| GET | `/categories` | 菜单分类用 `kind=menu`，菜系用 `kind=cuisine` |
| GET | `/dishes/page` | 首页每页 20 道，支持 `categoryId`、`cuisineId`、`maxCookingTime`、`keyword` |
| GET | `/dishes/by-ids` | 以逗号分隔的 ID 批量查当前可见菜品，核对购物车、订单图片和再来一单 |
| GET | `/dishes` | 兼容原有列表接口 |
| GET | `/dishes/:id` | 获取菜品详情 |
| GET | `/favorites` | 获取收藏列表 |
| POST | `/favorites` | 添加收藏 |
| DELETE | `/favorites/:dishId` | 取消收藏 |
| POST | `/orders` | 创建订单 |
| GET | `/orders` | 获取订单列表（支持 status 筛选、分页） |
| GET | `/orders/:id` | 获取订单详情 |
| POST | `/orders/:id/items` | 临时加菜 |
| POST | `/orders/:id/cancel` | 取消订单 |
| GET | `/notifications` | 获取当前用户消息 |
| GET | `/notifications/unread-count` | 获取未读消息数 |
| POST | `/notifications/:id/read` | 标记单条消息已读 |
| POST | `/notifications/read-all` | 全部标记已读 |

### 管理端

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/dishes` | 获取全部菜品（含下架） |
| PUT | `/admin/dishes/:id/listing` | 单个菜品上下架 |
| PUT | `/admin/dishes/batch-listing` | 批量上下架 |
| GET | `/admin/orders` | 管理端订单列表 |
| PUT | `/admin/orders/:id/status` | 按状态机更新订单状态 |
| GET | `/admin/orders/pending-count` | 获取待处理订单数 |
| GET | `/admin/notifications` | 使用 `afterId` 增量获取站内通知 |
| GET | `/admin/notifications/subscription-config` | 获取微信一次性订阅模板配置 |
| POST | `/admin/notifications/:id/read` | 标记通知已读 |

小程序请求基础地址默认是 `http://localhost:8080/api/v1`，可使用 `VITE_API_BASE_URL` 覆盖；因此表中路径均会拼接为最终 `/api/v1/...` 路径。分页请求统一使用 `pageNum/pageSize`。

---

## 六、环境要求

| 工具 | 版本要求 |
|------|----------|
| Node.js | >= 18.x |
| pnpm / npm | pnpm >= 8.x 或 npm >= 9.x |
| 微信开发者工具 | 最新稳定版 |
| 后端服务 | Java Spring Boot（`server/` 目录） |

---

## 七、如何测试运行

### 7.1 安装依赖

```bash
cd mp
npm install
# 或使用 pnpm
pnpm install
```

### 7.2 H5 模式运行（浏览器快速调试）

```bash
npm run dev:h5
```

启动后浏览器访问 `http://localhost:12001`，可直接在浏览器中预览页面和交互。

> ⚠️ H5 模式下微信登录 API 不可用，需要后端提供 mock 或跳过登录。

### 7.3 微信小程序模式运行（推荐）

```bash
npm run dev:mp-weixin
```

编译产物输出到 `dist/dev/mp-weixin/` 目录，然后：

1. 打开 **微信开发者工具**
2. 选择「导入项目」
3. 项目目录选择：`mp/dist/dev/mp-weixin`
4. AppID 填写：`wx5101c76e51193c94`（或使用测试号）
5. 点击确定，即可在模拟器中预览

### 7.4 后端服务启动

按[后端说明](../server/README.md)准备本地 PostgreSQL、对象存储和登录配置。默认开发环境可能指向共享数据，做下单、加菜和上下架测试前确认连接的是隔离测试库、独立的存储桶和测试账号。食谱数据可通过[菜谱导入工具](../server/catalog/README.md)载入。

微信开发者工具登录、测试号 AppID 和应用内登录是三个独立环节。开发者工具使用测试号时，业务后端仍需识别对应的账号。请保持正式包使用微信静默登录。

### 7.5 接口和图片地址

构建时通过环境变量 `VITE_API_BASE_URL` 指定包括 `/api/v1` 的完整接口前缀。未设置时使用 `http://localhost:8080/api/v1`，仅适合同机调试。使用 PowerShell 可在 `mp` 目录执行以下命令，将示例替换为当前环境实际地址。

```powershell
$env:VITE_API_BASE_URL = "https://api.example.com/api/v1"
npm run dev:mp-weixin
```

手机需能访问接口域名和图片域名。对象存储位于容器或内网时，在后端配置 [`MINIO_PUBLIC_ENDPOINT`](../server/README.md#菜品图片契约)。确认菜单返回的缩略图和原图都能从手机网络访问。不要在前端拼接域名或改写签名地址。

### 7.6 生产构建

```bash
# H5 生产包
npm run build:h5

# 微信小程序生产包
npm run build:mp-weixin
```

微信小程序生产包位于 `dist/build/mp-weixin/`，通过微信开发者工具上传发布。

### 7.7 回归检查

```bash
npm test
npm run type-check
npm run build:mp-weixin
```

`npm test` 在 Node 中运行真实的 Pinia store，模拟网络、弹窗和导航，无需账号、数据库或开发者工具。它覆盖加购上限、切换筛选、提交中返回、加菜草稿、重复菜品、下架、收藏状态和跨日餐次。界面与接口按下表单独复核。

| 检查 | 操作与预期 |
| --- | --- |
| 筛选 | 用[家庭食谱](../docs/recipe-catalog.md)的 369 道示例数据，选「客家菜」有 63 道，叠加「家常菜」有 24 道，再搜「福建客家菜」有 17 道。重置筛选保留购物车，翻页后可回到顶部 |
| 图片与食谱 | 首屏和后续分页均能显示缩略图，点开可预览大图。模拟原图失败时回退缩略图，两者都失败时显示占位图和重试入口。重试保留已勾食材 |
| 点餐 | 跨菜系选菜，调整份数、餐次与忌口，连点提交只生成一笔订单。提交时返回首页再加菜，后选的菜仍在购物车中 |
| 厨房 | 管理员从「我的」进入接单工作台，看食谱、接单、备菜。家人追加菜品后能看到加菜标记，开始烹饪后禁止继续追加，完成后移入历史 |
| 历史 | 浏览第二页、点开详情再返回，应保留刚查看的订单及滚动位置。复点时合并原单和追加的同一道菜，保留下单时的菜名快照 |
| 异常 | 确认期间下架菜品应提示移除且保留备注。断网时订单页、工作台及收藏页有重试入口。再次点单会核对当前上架状态和原单份数 |

切换整包或新增组件后，如开发者工具仍显示旧模块的热重载错误，先执行一次完整编译。若提示新增文件被依赖分析忽略，检查构建目录与组件路径，再尝试仅清除项目文件列表缓存和编译缓存。

---

## 八、业务流程

### 8.1 用户点菜流程

```
首页筛选或查看食谱 → 点击 [+] 加入购物车 → 点击「确认菜单」
→ 确认订单页（选时段 / 口味 / 备注） → 提交订单
→ 显示成功回执 → 跳转订单详情页，查看制作状态
```

### 8.2 临时加菜流程

```
订单列表或详情 → 点击「临时加菜」 → 首页选菜
→ 确认加菜（沿用原单餐次、口味和备注） → 返回原订单详情
```

### 8.3 历史订单复刻

```
订单列表/详情 → 点击「再来一单」 → 对照当前菜单合并同一道菜的份数
→ 如有不能点或合计超出 20 份的菜品，确认调整后再加入购物车
→ 跳转确认下单页 → 修改/提交
```

### 8.4 管理员接单流程

```
接单工作台 → 查看新订单 → 接单（待接单→备菜中）
→ 开始烹饪（备菜中→烹饪中） → 完成（烹饪中→已完成）
```

---

## 九、注意事项

1. **微信 AppID**：`manifest.json` 中已配置 `wx5101c76e51193c94`，如使用自己的 AppID 需修改
2. **静默登录**：首次使用需在微信开发者工具中模拟微信环境，或使用 H5 模式配合后端 mock
3. **图片上传**：菜品图片由管理端 Web 上传，小程序端仅展示
4. 家人和管理员共用底部导航。管理员可在「我的」查看工作台和快速上下架。
5. 上线前请使用正式 AppID 和真实微信账号在手机上核实登录、接口、图片预览与订单状态同步。
