# 小星眠 (LittleStarSleep v2.3.0) — 宝宝睡眠追踪与多模型 AI 育儿顾问

专为多宝宝家庭打造的本地离线安卓应用，采用**卡通奶油渐变 + 毛玻璃**设计，全页面零左右滑动，支持日夜、跟随系统与卧室极暗护眼模式。

## v2.3.0 重点升级内容

1. **CC-Switch 风格多 AI 模型配置与自由切换**：
   - 底层升级为独立多档案存储（`AiModelProfile` 列表 + `activeProfileId`），自动无损迁移 v2.2 已存配置，每个模型档案独立保存配置名称、协议类型、接口地址、API Key、模型名、偏好提示词及最近测速延迟，彻底解决“保存后下次不显示 / 切模板串 Key / 参数被重置”问题。
   - **主列表页**：顶部展示当前主力模型卡片（含实时连通状态与延迟 ms、掩码密钥）；下方列出全部已保存模型，点击卡片一键切换主力/备用，并支持「测试全部模型连通性」。
   - **精简 2×2 快捷新建模板**：仅保留 **DeepSeek 官方 / OpenAI / Google Gemini / 自定义中转** 4 套常用模板，点击后进入独立新建页预填默认值，绝不覆盖任何已存档案。
   - **独立编辑界面**：完整回显已存参数，支持独立删除、双协议切换、最终拼接 URL 实时预览、在线拉取 `/models` 列表点选、单模型连通性测速及未保存离开提醒。
   - **「AI分析」页就地一键切换**：报告页顶部直接展示当前主力模型，点击即可弹出高遮罩毛玻璃模型切换框，遇到单接口限流 1 秒切备用模型重新生成。
2. **Room 数据库无损升级安全加固**：
   - 开启 `exportSchema = true` 与 KSP `room.schemaLocation` 导出表结构快照。
   - 移除泛用 `.fallbackToDestructiveMigration()`，改为仅限定极早期 v1 的 `.fallbackToDestructiveMigrationFrom(1)`，彻底杜绝后续版本迭代误清宝宝生日与历史记录。
3. **版本递增与固定签名直装**：
   - `versionCode = 8`、`versionName = "2.3.0"`，内置 GitHub Secrets（`DEBUG_KEYSTORE_BASE64`）固定签名构建脚本，已装固定签名版手机可直接原地覆盖更新。

## 云端编译 APK（GitHub Actions）

将解压后 `LittleStarSleep` 文件夹内的 `app` 文件夹和 `.github/workflows/build-apk.yml` 上传至你的 GitHub 私有仓库，在 **Actions → Build Android APK** 等待完成，从页面底部 **Artifacts** 下载 **`LittleStarSleep-v2.3-debug-apk`** 解压覆盖安装即可。
