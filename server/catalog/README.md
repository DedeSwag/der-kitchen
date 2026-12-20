# 家庭食谱数据包

先看[菜系选择、地方资料和使用方法](../../docs/recipe-catalog.md)。本目录与服务代码一起交付，日常改菜请用管理端。原始数据包独立于运行时数据，编辑后台记录不会改动这里的文件。

| 文件 | 用途 |
| --- | --- |
| [catalog.json](catalog.json) | 8 个菜单分类、14 个菜系与风味入口、369 道食谱 |
| [images](images) | 每道菜一张独立 JPEG，文件名为食谱稳定编号，例如 `cn-002.jpg` |
| [image-prompts.md](image-prompts.md) | 41 组 AI 配图的生成说明和原始提示词 |

每条记录有 `key`、`name`、`cuisine`、`region`、`category`、`minutes`、`servings`、`description`、`ingredients` 和 `steps`。用料和步骤各自按数组顺序连成多行纯文本。编号跟随配方，不跟随展示顺序或数据库主键。要补新菜，请使用未占用的 `cn-` 加 3 至 6 位数字编号，提供同编号 JPEG 和完整食谱。分类与菜系按类型和名称精确匹配。

## 校验和导入

脚本入口为 [CatalogImporter](../der-kitchen-app/src/main/java/com/der/catalog/CatalogImporter.java)，使用 Spring Boot 打包好的依赖。它与业务服务独立，运行时不启动 HTTP、定时监控或消息投递。普通应用启动仅执行版本迁移，不会自动导入食谱。以下命令从 `server` 目录运行，需使用项目要求的 JDK 和 Maven。

### 1. 离线检查

```powershell
mvn -pl der-kitchen-app -am package
$launcher = @(
    '-Dfile.encoding=UTF-8'
    '-Dloader.main=com.der.catalog.CatalogImporter'
    '-cp'
    'der-kitchen-app/target/der-kitchen-app.jar'
    'org.springframework.boot.loader.launch.PropertiesLauncher'
)
java @launcher
```

不带参数时只读本地数据。检查同名菜、重复编号、分类引用、时长和份量、简介、用料和步骤的行数与长度，还会逐张解码 JPEG，检查尺寸、大小和内容摘要是否重复。可用 `-Dcatalog.dir` 指定含有 `catalog.json` 和 `images` 的其他目录。例如在 PowerShell 中执行 `java "-Dcatalog.dir=D:/data/recipes" @launcher`。

### 2. 一次性追加

下列命令会连接数据库和对象存储。应用默认 profile 为 `dev`，**会连接项目配置的开发服务**。执行前确认 `SPRING_PROFILES_ACTIVE`、数据源、MinIO 桶和管理员身份，先备份目标库及其关联对象。全新实例还需要满足 [服务配置](../README.md)中的 Flyway 初始账号要求。已导入的环境无需再次执行。

```powershell
java @launcher --apply
```

- 只有一名启用的管理员时用其 ID 作为文件上传人。有多名时，须在 `@launcher` 前指定 `"-Dcatalog.owner=$adminId"`，其中 `$adminId` 是选定的有效管理员 ID。
- `--apply` 启用 Flyway 并执行待应用迁移。V4 保留原菜单和菜品，新增字段和索引。导入时先按 `catalog_key` 跳过已写入的记录，包含已改名和逻辑删除的菜。遇到同名的用户菜品会保留并输出名称。
- 有新菜时按需新建分组，对同名分组沿用原 ID、排序和可见性。仅给简介为 NULL 且由 `system` 创建的分组补简介。没有待导入菜品时不会重新生成分组或上传图片。
- 每批原图和 320 像素宽缩略图先写到新的 `images/catalog/<UUID>/` 前缀下。随后在同一个数据库事务中关联分组、`sys_file` 与 `dish_info`。本批审计来源为 `recipe-catalog`，菜品默认正常上架。没有把临时访问地址写进菜品表。
- 如果失败，工具会先检查数据库是否已引用该批文件。能确认没有引用时才尝试清理本次已上传的对象。遇到网络中断、进程中止等不确定情况，先核对日志中的批次前缀、`sys_file.file_key`、`thumb_key` 和菜品引用，再处理孤立文件。已有业务写入的实例应按批次和稳定编号核对，避免覆盖用户编辑。

### 3. 核对结果

```powershell
java @launcher --verify
```

只读核验不运行迁移。逐个编号比对食谱正文、分组名称、份量和时长，再从配置桶读回原图与缩略图，核对原图的 SHA-256、文件大小、缩略图的文件名和解码宽度。此步骤适合在导入完成、家人开始修改之前执行。用户保留的同名菜、后续手工改名、换图或删菜均可能导致严格比对失败。工具不会自动修复差异，重新执行 `--apply` 也不会覆盖这些改动。

本版完整导入 369 条菜品、369 条文件记录和 738 个对象。以下只读查询可查看当前未删除的导入菜品分布，允许后续手工清空菜系。

```sql
SELECT COALESCE(c.name, '未设菜系') AS cuisine,
       count(*) AS recipes,
       count(*) FILTER (WHERE m.name = '家常菜') AS home_dishes,
       count(*) FILTER (WHERE d.cooking_time <= 30) AS within_30_minutes
FROM dish_info d
JOIN dish_category m ON m.id = d.category_id AND m.kind = 'menu' AND NOT m.deleted
LEFT JOIN dish_category c ON c.id = d.cuisine_id AND c.kind = 'cuisine' AND NOT c.deleted
WHERE d.catalog_key IS NOT NULL AND NOT d.deleted
GROUP BY c.name
ORDER BY recipes DESC, cuisine;
```
