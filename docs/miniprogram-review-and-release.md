# 小程序代码梳理与微信调试、打包、发布指南

梳理日期：2026-10-04。以当前工作区代码为准，包含工作区内尚未提交的消息中心及监控相关改动。

> **点餐功能更新**　下方保留最初的代码审查记录，其中部分问题已经修复。当前的筛选、食谱、订单、测试步骤及验收范围见[小程序说明](../mp/README.md#77-回归检查)。图片内外网地址的配置见[后端说明](../server/README.md#菜品图片契约)。测试号和隔离账号不覆盖正式微信身份、真机域名校验或订阅消息送达。

## 1. 初次审查结论与验证范围

项目已具备家庭点餐的主要业务页面，前后端接口也已有实现，但还不能将“编译通过”等同于“可以直接上线”。首先需要修复登录、启动时序和若干跳转问题，然后完成真实微信账号、后端与图片域名的联调。

本次实际执行：

| 检查 | 结果 |
| --- | --- |
| `mp` 下 `npm.cmd run type-check` | 通过 |
| `mp` 下 `npm.cmd run build:mp-weixin` | 通过，输出 `mp/dist/build/mp-weixin` |
| 构建提示 | Sass legacy JS API 弃用警告，本次未导致失败 |
| 产物配置 | 包含 `app.json`、`project.config.json`，微信 AppID 与源配置一致 |
| 本机工具 | Node.js 24.9.0、npm 11.8.0；这是本次验证环境，不代表全部版本兼容性承诺 |

未执行微信开发者工具模拟器、手机真机、真实微信登录、后端启动、数据库迁移或平台上传。后端开发配置当前指向远程资源，所以本次没有启动后端触发迁移。本次只新增此说明文档，业务代码问题尚未修复。

## 2. 项目整体结构

| 目录 | 定位 | 运行/部署方式 |
| --- | --- | --- |
| `mp/` | uni-app + Vue 3 + TypeScript + Pinia + Vite 小程序 | 编译为微信小程序代码，开发者工具导入、上传 |
| `server/` | Java 17、Spring Boot 3.2.5、多模块 Maven 后端 | JAR 或 Docker 部署，连接 PostgreSQL 和 MinIO |
| `web/` | Vue Web 管理后台 | 单独构建静态站点，负责菜品、分类、订单、统计、监控配置等 |
| `docs/` | 需求、接口、数据库及部署说明 | 阅读时与当前代码交叉核对 |

数据流：小程序页面 → `api/*.ts` → `utils/request.ts` → Java API → PostgreSQL；菜品图片由 Web 管理端上传，Java 生成 MinIO 短期访问 URL，小程序直接展示图片。

小程序上传到微信只包含客户端代码。Java 服务、数据库、图片存储和 Web 管理后台需要独立部署。

当前点餐不含价格结算或微信支付；无需把商户号、支付证书作为现有流程的必备项。

## 3. 小程序各层职责

| 文件/目录（相对 `mp/src/`） | 说明 |
| --- | --- |
| `main.ts` | 创建 Vue 应用，注入 Pinia |
| `App.vue` | 启动时静默登录；前台每 30 秒拉取消息未读数，隐藏时清理定时器 |
| `pages.json` | 注册 10 个页面；配置“点菜、订单、我的”三个 Tab |
| `manifest.json` | 微信 AppID、项目版本、编译设置；顶层 `appid` 是 uni-app 标识，`mp-weixin.appid` 才是微信 AppID |
| `utils/request.ts` | API 基础地址、Bearer Token、统一响应和错误处理、401 后尝试重登 |
| `utils/order.ts` | 将 `today_lunch` 等选择转换为 `mealDate` 与 `mealType`，格式化用餐日期 |
| `api/` | auth/category/dish/favorite/order/notification 六组接口封装，包含用户端和管理端调用 |
| `stores/user.ts` | Token、用户信息、角色和登录；登录数据写入本地 Storage |
| `stores/cart.ts` | 加减菜、清空、临时加菜、再来一单；购物车仅保存在内存，重启会丢失 |
| `stores/app.ts` | 默认用餐时段和待处理数状态；工作台目前另有本地计数状态 |
| `composables/useAuth.ts` | 登录/管理员检查辅助函数；当前页面未接入 |
| `composables/useLoadMore.ts` | 通用分页辅助函数；当前页面未接入，订单页自己处理分页 |
| `components/` | 菜品卡片、订单卡片、购物车、骨架屏、空态、断网提示、下单动效 |
| `types/index.ts` | 用户、菜品、订单、分页与通知的 TypeScript 类型 |
| `styles/global.scss`、`uni.scss` | 全局样式与主题变量 |
| `static/` | Tab 图标等本地资源；目前缺少代码引用的两个默认图片 |

请求基础地址已支持环境变量：

```ts
const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'
```

接口返回按 `{ code, message, data }` 解包，成功 `code` 为 200；分页按 `records/total/pageNum/pageSize` 处理。除登录接口外，后端 `/api/**` 均要求登录，菜品浏览也不例外；管理接口额外校验管理员角色。

## 4. 十个页面分别做什么

| 页面 | 已实现功能 | 调试关注点 |
| --- | --- | --- |
| `pages/home/index.vue` | 分类筛选、菜品列表、收藏、选餐时段、购物车 | 首屏登录时序、重复加载、收藏回显、图片可访问性 |
| `pages/dish/detail.vue` | 菜品详情、预览大图、加减菜、收藏 | 已收藏状态未初始化；异常目前统一显示“菜品不存在” |
| `pages/order/confirm.vue` | 餐次、口味、忌口、备注、新下单/加菜 | 防重复提交、下架菜校验、加菜完成跳转 |
| `pages/order/list.vue` | 进行中/历史列表、下拉刷新、历史加载更多 | 进行中只取前 50 条；历史加载更多缺少请求互斥 |
| `pages/order/detail.vue` | 状态进度、明细、加菜、撤销、再来一单 | 前台 5 秒轮询，终态停止；再来一单需校验菜品当前状态 |
| `pages/mine/index.vue` | 个人信息、收藏/消息入口、管理员入口 | Web 后台链接仍是占位地址；静默登录不会自动取得微信头像昵称 |
| `pages/mine/favorites.vue` | 收藏列表、取消收藏、直接加菜 | 与首页/详情的收藏状态一致性 |
| `pages/mine/messages.vue` | 最近消息、已读/全部已读、下拉刷新、复制来源链接 | 当前最多 100 条，无历史翻页；未读角标使用本页数量，会低估全量未读 |
| `pages/admin/workbench.vue` | 接单、备菜、烹饪、完成、取消、订阅一次提醒 | 每 3 秒拉待处理数和通知；订单只取前 50 条；管理员入口与通知跳转 |
| `pages/admin/listing.vue` | 按分类显示菜品、单个/批量上下架 | 会拉取所有分页；普通用户应有明确无权限提示 |

## 5. 核心业务闭环

### 5.1 登录和授权

设计链路：`uni.login()` → 微信临时 code → `POST /auth/wx-login` → 后端 `code2session` 换 OpenID → 白名单检查与角色判定 → 返回业务 Token。

`WX_APP_ID` 必须与 `manifest.json` 中 `mp-weixin.appid` 一致。`WX_APP_SECRET` 只在后端配置，不能进入 `VITE_*` 变量或小程序代码。

后端 `application.yml` 用 `ADMIN_OPENID`、`WIFE_OPENID` 配置家庭成员白名单，用 `ADMIN_OPENID` 决定管理员角色。当前默认测试占位值无法授权真实微信用户；没有 AppSecret 时返回“微信登录服务未配置”。

获取真实 OpenID 可在隔离开发环境中用真实 code 调用后端，并在 `AuthController.wxLogin()` 完成 `code2Openid()` 后设置断点查看，再配置允许用户。不要为了取 OpenID 把 AppSecret 放入前端，也不要把无限制登录作为线上默认方案。

### 5.2 点餐、加菜与复刻

- 点餐：首页/详情加购 → 确认页 → `POST /orders` → 清空购物车 → 订单详情。
- 加菜：订单列表/详情 → 购物车绑定 `extraOrderId` → 首页选菜 → 确认页 → `POST /orders/{id}/items`。
- 再来一单：用历史订单菜品 ID、名称和数量重建购物车 → 确认页下单。当前重建时假设菜品正常，最终可售性仍由后端校验。
- 状态：`pending → preparing → cooking → completed`；用户只在待接单时撤销，管理员可在未完成阶段取消；用户在待接单/备菜时加菜。

### 5.3 通知

需区分三种机制：

- 小程序前台轮询：订单详情 5 秒、管理员通知/待处理数 3 秒、我的消息角标 30 秒。
- 站内消息：后端通知表保存，消息中心读取；监控招聘/行情的逻辑运行在 Java 后端，由 Web 后台配置。
- 微信订阅消息：工作台主动点击申请一次提醒，后端异步发送新订单通知。当前加菜、撤单主要为站内通知，监控提醒不能直接等同于微信离线推送。

Web 管理端有独立实时通知实现；不能据此认为小程序也使用了 SSE/WebSocket。

## 6. 上线前应处理的问题

### 6.1 优先处理：影响登录、首屏和网络访问

| 问题 | 代码证据 | 影响和建议 |
| --- | --- | --- |
| Vue 3 登录返回值解构错误 | `stores/user.ts:31`、`utils/request.ts:113` 使用 `[err, res] = await uni.login(...) as any` | 当前运行时 Promise 返回成功对象，数组解构会失败；改为 `const res = await uni.login(...)`，用 try/catch 处理失败。`as any` 掩盖了类型问题 |
| 首屏请求没有等待登录 | `App.vue` 异步登录；`home/index.vue` 在 `onMounted/onShow` 直接请求 | 冷启动可能先发无 Token 请求，出现 401、空列表；建立共享登录 Promise，受保护请求/页面等待登录完成，并防止并发重复登录 |
| 401 重登状态不完整 | `request.ts` 只删 Storage、异步重登、拒绝原请求，重登只写 Storage | Pinia Token/用户可能仍旧，页面数据不会自动恢复；统一由用户 Store 维护会话，失败明确清理状态；成功后重新加载读取数据，写操作避免盲目自动重放 |
| 默认构建访问 localhost | `request.ts` 的兜底地址，本次无生产环境覆盖 | 手机上的 localhost 指手机自身；发布前注入真实 HTTPS API 地址并重新构建 |
| Docker 图片地址 | 存储端点仍可用 `http://minio:9000`，下载签名地址支持单独配置 | 为 `MINIO_PUBLIC_ENDPOINT` 提供手机可达的 HTTPS 文件域名，`MINIO_REGION` 对应桶区域。留空会沿用内网端点。保持代理的 Host、路径和查询参数不变 |
| 开发配置包含明文远程凭据 | `server/.../application-dev.yml` | 迁移到本机环境变量或未跟踪配置；如为有效凭据，应轮换。此文档不复述具体值 |

Vue 3 Promise 语义已经同时对照本项目安装的 `@dcloudio/uni-mp-weixin` 运行时代码与 [DCloud API 文档](https://uniapp.dcloud.net.cn/api/)；这不是仅凭旧 README 作出的推测。

### 6.2 发布前修正：入口、资源和配置

| 问题 | 影响和建议 |
| --- | --- |
| 管理员 Tab 只换文字、图标 | `user.ts` 没有改路由，`pages.json` 第二 Tab 仍为订单列表，列表也无管理员分流。当前可靠入口是“我的 → 接单工作台”。建议先保留订单 Tab 原意，再明确管理员入口，或实现统一 Tab 容器按角色渲染 |
| 默认菜品/头像图片缺失 | 多处引用 `/static/default-dish.png`、`/static/default-avatar.png`，源文件和此次构建目录都未包含；补齐资源或改成可用占位组件 |
| 订阅消息默认跳错页面 | 后端默认 `WX_SUBSCRIBE_PAGE=pages/order/detail?id={orderId}`，但这是用户详情页，接口校验订单所有者。管理员点击其他用户订单通知会遇到 403；可以先指向 `pages/admin/workbench`，后续再提供管理员详情页 |
| Compose 未传订阅配置 | 在 `.env` 中单独写 `WX_SUBSCRIBE_ENABLED` 等不会自动进入容器；需补进 Compose `environment`/`env_file`，同时配置模板 ID、字段映射和落地页面 |
| 后台链接占位 | `mine/index.vue` 复制 `https://your-domain.com/admin`；换成实际 Web 后台地址，并核对部署子路径与路由配置 |
| 白名单会挡住体验者和审核人员 | 微信平台“体验成员”与后端 OpenID 白名单是两套权限；添加体验者后仍需后端授权。正式提审前设计可供审核的受控体验路径，不要仅隐藏入口或跳过审核 |
| 开发域名校验关闭 | `manifest.json` 的 `urlCheck:false` 会进入构建配置；验收时开启合法域名/HTTPS 校验，不能用开发调试豁免代替正式配置 |

### 6.3 可随后完善：体验与边界

- 菜品详情 `isFav` 固定从 false 开始；首页返回时只刷新菜品，不刷新收藏，容易显示不一致。
- 加菜成功执行 `navigateBack()`，而进入首页时使用过 `switchTab()`；实际通常回首页，不能保证回原订单详情。建议使用已知 `extraOrderId` 明确跳转。
- 管理工作台只取前 50 个订单，“今日全部”及进行中可能漏数据，应按业务条件分页查询。
- 消息页只计算当前 100 条内的未读，与全局未读接口可能冲突；角标应以全量未读接口为准，另加历史游标分页。
- 历史订单加载更多增加 loading 锁，防止连续触底重复追加同一页。
- 再来一单时拉取当前菜品状态，剔除不可售菜品并提示；购物车是否持久化需按实际使用习惯决定。
- `NetworkBar` 注册网络监听后未解绑，且 Tab 隐藏不等于组件卸载；可按页面显示状态管理监听和定时器。
- 页面大量空 catch 会让网络错误表现为空列表；区分“确实无数据”“请求失败”“无权限”，提供重新加载入口。
- README 部分描述已落后：管理员 Tab 不会自动跳工作台；修改 API 不必改源码；后端是多模块且根目录直接运行启动插件的说明不够完整；README 提到的 `server/.env.example` 当前不存在。

## 7. 本地调试顺序

### 7.1 准备工具

准备 Node/npm、微信开发者工具、Java 17、Maven，以及可用的 PostgreSQL 和 MinIO。前端已有 `package-lock.json`，新机器优先 `npm ci` 固定安装；不必同时混用 npm/pnpm。

### 7.2 先准备隔离的后端环境

不要直接按当前 dev 配置启动，它指向远程数据库和 MinIO。先通过 IDE 运行配置或进程环境变量设置本地资源：

| 配置 | 用途 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=dev` | 开发模式 |
| `SPRING_DATASOURCE_URL` | 本地 JDBC 地址，例如 `jdbc:postgresql://localhost:5432/der_kitchen` |
| `SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` | 本地数据库账号 |
| `MINIO_ENDPOINT`、`MINIO_ACCESS_KEY`、`MINIO_SECRET_KEY`、`MINIO_BUCKET` | 本地文件存储 |
| `WX_APP_ID`、`WX_APP_SECRET` | 与当前小程序匹配的微信配置 |
| `ADMIN_OPENID`、`WIFE_OPENID` | 获准测试的管理员、普通用户 |

这里特意使用 `SPRING_DATASOURCE_*` 直接覆盖数据源：当前 dev 文件有字面量配置，单独设置 `DB_HOST` 等间接占位变量不足以替换它。

配置完成后，在 PowerShell 执行：

```powershell
Set-Location D:\codep\der-kitchen\server
mvn install -DskipTests
Set-Location .\der-kitchen-app
mvn spring-boot:run
```

上面的跳过测试仅用于快速准备本地模块依赖，发布验收仍需执行后端测试。也可直接用 IDE 启动 `DerKitchenApplication`。

Spring Boot/IDE 默认不会因为目录里存在 `.env` 就自动加载它；应显式导入进程环境。Docker Compose 的 `.env` 主要用于变量替换，只有写进服务配置的项才会传入容器。

确认 `http://localhost:8080/actuator/health` 正常；开发模式接口文档为 `http://localhost:8080/doc.html`。随后启动 Web 管理端录入分类和菜品：

```powershell
Set-Location D:\codep\der-kitchen\web
npm ci
npm run dev
```

Web 开发端口配置为 12000，`/api` 由 Vite 代理到 8080。端口被占用时以实际启动输出为准。

### 7.3 编译并导入小程序

先处理第 6 节的登录和首屏问题，再执行：

```powershell
Set-Location D:\codep\der-kitchen\mp
npm ci
$env:VITE_API_BASE_URL = 'http://localhost:8080/api/v1'
npm run dev:mp-weixin
```

保持编译命令运行，源码变化后会更新开发产物。微信开发者工具导入：

```text
D:\codep\der-kitchen\mp\dist\dev\mp-weixin
```

AppID 使用 `manifest.json` 的 `mp-weixin.appid`，并确认当前微信号已有此小程序的开发者权限。真实登录应使用匹配的真实 AppID 与后端凭据；使用测试号不能替代这一步。

本机模拟器连接 HTTP 本地服务时，可临时启用开发者工具的“不校验合法域名、TLS 版本以及 HTTPS 证书”。开发阶段排查完成后应恢复校验，进入体验版验收。

在 Console 查看脚本错误，在 Network 查看 `/auth/wx-login`、`/auth/me`、`/categories`、`/dishes`。理想顺序是先登录成功拿到 Token，再请求业务数据。

### 7.4 真机调试

优先使用测试环境 HTTPS 域名，它与正式网络条件更接近。局域网调试时将 `VITE_API_BASE_URL` 改成开发机局域网 IP，手机和电脑接入同一网络，开放应用端口，并根据开发者工具/手机调试模式核实域名校验设置；修改后重新编译。

手机不能使用电脑的 localhost，图片地址也不能使用 localhost 或 Docker 服务名。扫码预览、真机调试和平台体验版是不同阶段，必须再用正常网络条件验证体验版。

H5 命令 `npm run dev:h5` 可用于辅助检查布局，但当前没有 H5 登录替代流程，不能验证微信登录、订阅消息或完整业务。无需为验证本项目先去构建其他小程序平台。

### 7.5 最小回归用例

| 场景 | 验收点 |
| --- | --- |
| 清缓存冷启动、旧 Token、后端重启 | 登录成功后首页有数据；不出现并发登录风暴；过期状态可恢复 |
| 管理员、普通用户、未授权微信号 | 角色入口正确；普通用户不能调用管理接口；未授权者得到明确提示 |
| 首页 → 收藏 → 详情 → 返回 | 收藏状态和加购数量一致；所有默认图和远程图片可显示 |
| 下单 → 接单 → 烹饪 → 完成 | 两端状态一致；订单备注、日期和数量正确 |
| 临时加菜、撤单与再来一单 | 按状态限制操作；已下架菜有说明；加菜结束返回正确页面 |
| 连点提交、断网/恢复、后台切前台 | 不重复创建订单；可恢复加载；隐藏页面不持续堆叠轮询 |
| 消息未读、全部已读、超过 100 条 | 全局角标与全量未读数一致；历史可见范围明确 |
| 管理员授权一次订阅 → 用户下单 | 真机能收到通知；点击后进入管理员有权限的页面 |
| iOS/Android | 底部安全区、键盘、滚动列表、长文字、图片预览正常 |

## 8. 生产环境准备

### 8.1 后端、文件和 Web 后台

准备类似以下入口，示例域名需替换：

- API：`https://api.example.com/api/v1`
- 文件：`https://files.example.com`，必须是实际图片访问/签名地址
- Web 后台：`https://admin.example.com`

Java 服务使用 prod profile，配置正式数据库、MinIO、微信凭据、OpenID 白名单、管理员初始密码哈希和 Web 来源。更改初始化环境变量不会自动修改数据库内已有账号密码，应通过现有账号管理流程处理。

启用订阅提醒时补充 `WX_SUBSCRIBE_ENABLED`、模板 ID、字段名与 `WX_SUBSCRIBE_PAGE=pages/admin/workbench` 等配置；微信 access_token 接口所需的服务端出口 IP 白名单也应在微信后台核对。

现有 Dockerfile 复制已构建 JAR，因此先执行 `mvn clean verify`，再构建镜像。使用 Compose 时需提供公开图片域名，并核对订阅变量是否已传入服务。

Web 后台也要独立构建部署。Vite 开发代理不随静态产物上线，需要在 Web 站点的反向代理中转发 `/api` 到 Java 服务。

迁移由 Flyway 启动时执行。现有 V3 迁移按监控表无历史数据设计；升级已有环境前确认数据情况并备份，不要对有历史监控任务的数据直接照搬“空表假设”。

### 8.2 微信平台设置

在 [微信公众平台](https://mp.weixin.qq.com/) 逐项核对：

1. 小程序主体、名称、头像、介绍、开发者/体验成员权限。
2. 与实际功能匹配的服务类目、所需资质以及账号认证状态。
3. 小程序备案状态及平台要求；大陆服务器/域名的备案事项另行核对，二者不要混为一项。
4. `request` 合法域名配置 API 的 HTTPS 域名，填写域名，不填写 `/api/v1` 路径。
5. 图片域名使用有效 HTTPS，核对预览、加载、下载实际行为；如使用下载 API，配置对应 `downloadFile` 合法域名。当前小程序没有上传文件或 WebSocket 调用，无需因 Web 管理端上传就机械增加小程序上传配置。
6. 按实际收集/使用的信息完善用户隐私保护指引。`requiredPrivateInfos: []` 不代表所有隐私事项已完成；现有代码有登录身份和复制链接能力，新增头像昵称、相册或位置能力后也要重新核对。
7. 订阅模板、模板字段与客户端授权功能是否匹配。

消息页目前复制来源链接，没有嵌入 `web-view`。只有后续引入内嵌网页时才涉及相应业务域名和主体能力要求。

网络域名依据可参考 [DCloud 请求文档](https://zh.uniapp.dcloud.io/api/request/request) 和 [腾讯云小程序 request 合法域名配置说明](https://cloud.tencent.com/document/product/1811/123088)。隐私处理原则参考 [腾讯云对微信隐私保护指引的说明](https://cloud.tencent.cn/document/product/1301/97930)，其中微搭特有的自动适配不适用于本项目。

微信开发者文档部分页面本次读取失败，备案、类目、资质和平台菜单应在当前账号后台再次核验；本次未验证该 AppID 的实际平台配置或审核资格。

## 9. 生产打包、上传与发布

### 9.1 构建生产小程序

完成代码修复和测试环境验收后：

```powershell
Set-Location D:\codep\der-kitchen\mp
npm ci
npm run type-check
$env:VITE_API_BASE_URL = 'https://api.example.com/api/v1'
npm run build:mp-weixin
```

或者在 `mp/.env.production.local` 保存 `VITE_API_BASE_URL`。环境变量在构建时写入客户端产物；修改服务端环境变量不会自动更新已经上传的小程序。PowerShell 当前进程中的同名环境变量优先级高于环境文件，切换环境时要清理或覆盖旧值。

生产产物：

```text
D:\codep\der-kitchen\mp\dist\build\mp-weixin
```

调试导入 `dist/dev/mp-weixin`，发布导入 `dist/build/mp-weixin`。不要导入 `mp/src`，也不要把 H5 产物作为微信小程序上传。

检查产物 API 地址、AppID、所有页面和静态图片，恢复域名校验并真机测试。不要直接修改 dist 中的业务代码，下一次编译会覆盖。

当前本次构建仅用于验证，仍包含未修复问题和默认 API 地址，不应直接拿来发布。

### 9.2 上传与体验

1. 微信开发者工具导入生产目录，用有权限的开发者微信登录。
2. 检查项目 AppID 和版本，完成编译/真机检查后点击“上传”，填写版本号和变更说明，例如 `1.0.0`。
3. 微信公众平台版本管理中检查上传的开发版本，设为体验版，添加体验成员。
4. 测试人员在关闭调试豁免、使用正常网络的条件下扫码验收。后端白名单也要允许这些成员。

`manifest.json` 中版本信息与开发者工具上传版本说明应协调管理，但修改前者并不等于完成平台上传或发布。

### 9.3 审核和正式发布

验收通过 → 完善基础资料、类目、隐私、备案及审核说明 → 提交审核 → 根据反馈修正 → 审核通过后在公众平台执行发布。

当前应用默认仅允许两位家庭成员，审核人员可能无法进入。提交前应提供平台认可且能实际体验功能的受控方案，同时保持普通用户和管理员权限边界。不要依靠绕过白名单或伪装功能解决审核问题。

本次新增的招聘/行情监控提醒也属于实际产品功能，应纳入功能说明与类目核对，不能只写“家庭点菜”而忽略这些入口。

构建、上传、审核、发布是四个不同动作，构建成功只覆盖第一步。[DCloud 官方发布说明](https://uniapp.dcloud.net.cn/quickstart) 同样要求把产物导入微信开发者工具，再执行上传、审核和发布流程。

### 9.4 发布之后

观察登录失败率、401/403/5xx、订单创建和图片错误、订阅投递失败；保留对应源码版本和构建记录。后端变更保持旧客户端兼容，因为用户不会同时更新到最新版本。出现严重问题时依照平台可用的回退能力处理，数据库变更另做兼容和恢复预案。

## 10. 推荐执行次序

1. 修复登录返回值、统一会话与首屏等待。
2. 修正管理员入口、通知落地页，补齐默认图片与真实后台链接。
3. 整理本地/测试/生产配置，移除并轮换有效明文凭据，解决外部图片 URL。
4. 用普通用户与管理员两部手机完成点餐闭环、异常和订阅消息回归。
5. 配置微信平台资料、域名、隐私与审核体验方式。
6. 生产构建 → 开发者工具上传 → 体验验收 → 提审 → 发布。

若当前只需要家庭内部试用，可以先做到体验版阶段；是否长期使用体验版应结合平台规则和账号实际能力决定，不能据此省略稳定的后端、真实账号授权和真机验证。
