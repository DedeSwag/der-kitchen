# 项目全局须知

## 换行符

- 整个仓库的文本文件统一使用 CRLF，包括小程序、管理后台、后端、SQL、配置和文档。Codex 新建、修改或生成文件时都要遵守这项约定。
- 保持原有编码和文件末尾换行状态。不要转换二进制文件，也不要批量修改依赖目录和构建产物。
- 编辑或构建完成后，运行 `git ls-files --cached --others --exclude-standard --eol` 检查工作区，尤其注意自动生成的类型声明。将 `w/lf` 和 `w/mixed` 修正为 `w/crlf` 后再交付。
- Git 索引中的 `i/lf` 是正常的。保留根目录的 `.gitattributes` 和 `.editorconfig` 规则，无需修改全局 Git 配置。
