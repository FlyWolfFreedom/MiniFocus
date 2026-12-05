# MiniFocus - 仿 OmniFocus 极简 GTD 安卓任务管理 App

本项目采用 **Kotlin + Jetpack Compose + Material 3 + SharedPreferences/JSON 本地持久化** 构建，无复杂第三方数据库注解处理器依赖，确保在 GitHub Actions 云端环境中 100% 稳定、快速编译生成 `.apk` 安装包。

## 核心功能（还原 OmniFocus 核心体验）
1. **收件箱 (Inbox)**：随时快速记录灵感与杂事，不强制分类，支持一键归档到具体项目。
2. **项目管理 (Projects)**：支持创建不同项目，支持**并行 (Parallel)** 与 **顺序 (Sequential)** 两种推进模式（顺序模式下仅显示当前第一步可执行动作）。
3. **标签筛选 (Tags / 上下文)**：支持自定义标签（如 `@电脑`、`@外出`、`@电话`、`@高精力`），按场景快速过滤可执行任务。
4. **时间维度 (预测 & 推迟)**：
   - **推迟至 (Defer Date)**：未到开始时间的任务自动隐藏，不干扰当前视线。
   - **截止日期 (Due Date)**：支持标记重点旗标（Flag）与截止日期，在“预测”视图中按状态（已逾期 / 今天 / 未来计划）集中查看。
5. **本地离线存储**：所有数据自动保存在手机本地，无需联网、无广告、不依赖外部服务器。

---

## 零本地环境云端打包步骤（交钥匙流程）

1. **创建 GitHub 仓库**：
   - 登录 [GitHub](https://github.com)，点击右上角 `+` -> `New repository`，输入仓库名（例如 `MiniFocus`），点击 `Create repository`。
2. **上传代码**：
   - 解压本压缩包，确保看到 `.github`、`app`、`build.gradle.kts`、`settings.gradle.kts` 等文件。
   - 在 GitHub 仓库页面点击 `uploading an existing file`，将解压后的**所有文件和文件夹（包括隐藏的 `.github` 文件夹）**拖入上传，点击 `Commit changes`。
   - *(提示：Mac/Windows 浏览器拖拽上传时，请确保开启“显示隐藏文件”以一并拖入 `.github` 目录；或者使用 GitHub Desktop / Git 命令行推送)*。
3. **等待自动编译**：
   - 点击仓库顶部的 **Actions** 标签页，你会看到名为 `Build Android APK` 的工作流正在运行（约 2~4 分钟）。
4. **下载安装 APK**：
   - 等图标变成绿色对勾后，点击该工作流记录，拉到页面最底部的 **Artifacts** 区域，点击 `MiniFocus-debug-apk` 下载解压，即可得到 `app-debug.apk`，传到安卓手机直接安装即可。
