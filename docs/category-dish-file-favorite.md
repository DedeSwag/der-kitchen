# 分类、菜品、文件与收藏闭环基线

> 更新日期 2026-12-19

## 1. 菜单分类与菜系

- `GET /api/v1/categories` 默认只取菜单分类（`kind=menu`）。加 `?kind=cuisine` 取菜系。用户端只返回 `active` 项，按 `sortOrder`、ID 升序。两种类型分别排序，同类型的未删除名称唯一。
- `GET /api/v1/admin/categories` 使用相同的 `kind` 参数，包含隐藏项。`dishCount` 统计该组所有未删除菜品，包括已下架和缺货的菜。
- 创建时省略 `kind` 默认为菜单分类，更新不更改类型。名称去除首尾空白，最长 20 字符。说明 `description` 最长 200 字符。可单独更新显示状态或传空字符串清空说明。
- 仍有未删除菜品引用时删除返回 409。批量排序拒绝重复或不存在的 ID，在事务中原子完成。

## 2. 菜品与食谱

### 查询与维护

| 用途 | 接口 | 约定 |
| --- | --- | --- |
| 用户分页 | `GET /api/v1/dishes/page` | 只查可见菜品。原有 `GET /api/v1/dishes` 保留列表返回格式 |
| 管理分页 | `GET /api/v1/admin/dishes` | 可额外传 `isListed`，可见隐藏分类和下架菜品 |
| 购物车刷新 | `GET /api/v1/dishes/by-ids?ids=1,2` | 传 1 至 100 个正整数 ID，按传入顺序去重，省略当前不可见菜品 |
| 查看详情 | `GET /api/v1/dishes/{id}` 或 `GET /api/v1/admin/dishes/{id}` | 管理端可读隐藏和下架记录。详情有用料和做法，接单页按菜品 ID 读取当前配方 |
| 写入 | `POST /api/v1/admin/dishes` 或 `PUT /api/v1/admin/dishes/{id}` | 更新时省略字段保留原值 |

两种分页都支持 `categoryId`、`cuisineId`、`maxCookingTime`、`status` 和最长 50 字符的 `keyword`。关键词匹配菜名、简介、用料、地域、分类名和菜系名，百分号和下划线按字面量搜索。半角或全角空格分隔的多项条件需同时满足。`DishSearch` 处理省名与菜系、县市和食材别称，扩展结果仍需满足同一组分类、可见性和时长限制。默认从第 1 页开始，每页 20 道，`pageSize` 为 1 至 100。列表批量读取分类、菜系名称和文件元数据，省去用料和步骤正文。

创建必填 `name`、`categoryId` 和 `imageFileId`，菜系 `cuisineId` 可选。两个分组 ID 按类型校验。菜名和地方风味 `region` 各最多 20 字符，简介最多 200 字符。`servings` 为 1 至 50 人，`cookingTime` 为 1 至 1440 分钟。用料 `ingredients` 和做法 `steps` 按行分隔，各最多 2000、4000 字符。传空字符串可清空可选文字。更新时明确传 `null` 可清空 `cuisineId`、`servings` 或 `cookingTime`。

### 可见性与状态

- 用户可见菜品必须未删除、已上架、菜单分类有效。已选菜系时，该菜系也必须有效且显示。旧菜品可以没有菜系和食谱。
- 列表、详情、收藏、购物车、下单和加菜使用同一可见性判断。隐藏分组保留菜品原上下架状态，重新显示后恢复。
- `normal`、`out_of_stock`、`unavailable` 三种状态均可展示；只有 `normal` 可以下单或加菜。
- 菜品名称在未删除数据中唯一。批量上下架去重并使用事务，任一 ID 不存在时整体回滚。
- 删除使用 MyBatis-Plus 逻辑删除；订单明细保存 `dish_name` 快照，菜品删除后历史订单明细仍保留。

## 3. 图片只保存 fileId

持久化链路固定为：

`dish_info.image_file_id → sys_file.id → MinIO bucket/object key`

菜品表不包含 `image_url`、对象键或预签名 URL。创建菜品必须提交 `imageFileId`；后端校验文件存在、为图片且属于当前管理员。`DishVO.imageUrl` 和 `thumbnailUrl` 是读取时生成的短期字段，不允许客户端回传并持久化。

管理端上传接口为 `POST /api/common/file/upload`，multipart 字段名为 `files`，返回数组，其中每项包含稳定的 `fileId` 和用于即时预览的短期 URL。

食谱包的 AI 配图保存在 `images/catalog/` 前缀下，读取时返回 `imageGenerated` 用于提示。替换为管理端普通上传的图片后不再显示此标记。导入方式见[食谱数据包](../server/catalog/README.md)。

## 4. 文件安全与一致性

- 单文件不超过 5MB，单次最多 5 个，文件名不超过 255 字符。
- 支持 jpg/jpeg/png/webp；以文件签名和可解析尺寸为准，不信任扩展名或客户端 Content-Type。
- 图片边长不超过 10000，像素总数不超过 4000 万。
- MinIO 桶在首次上传时按配置自动创建；数据库保存服务端识别后的 MIME 类型。
- 多文件上传失败时补偿删除本次已上传对象，避免数据库事务回滚后遗留对象。
- 文件模块通过 `FileReferenceChecker` 扩展点检查上层业务引用，不反向依赖 app；菜品仍引用文件时删除返回 409。
- 只有上传人可以将文件绑定到新菜品、替换菜品图片或删除未引用文件。

## 5. 收藏语义

- 只有当前用户可见的菜品可以收藏；下架、删除或隐藏分类中的菜品不能新增收藏。
- 收藏记录保留后，菜品暂时不可见时不会出现在收藏列表；恢复可见后自动重新出现。
- 收藏列表返回 `DishVO`，包含动态图片地址和当前状态，支持直接复点。
- 添加收藏使用数据库原子 `INSERT ... ON CONFLICT DO NOTHING`，重复点击或并发请求保持幂等；取消收藏同样幂等。

## 6. 验证

- `RecipeCatalogTest` 覆盖本地食谱数量、分类匹配、配方完整性及图片可解码和去重。
- `ImageTypeDetectorTest` 验证内容识别、扩展名伪装和损坏图片拒绝。
- `DatabaseBaselineIntegrationTest` 使用真实 PostgreSQL 15 与真实 MinIO，覆盖上传/预签名/删除、fileId 持久化、文件归属与引用、分类及菜系隐藏、分组引用保护、食谱字段和搜索分页、按 ID 刷新、上下架、状态、收藏幂等、软删除和历史订单快照保留。
