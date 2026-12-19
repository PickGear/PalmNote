# PalmNote Release 版本 APK 打包检查清单

> v1.0 | 2026-08-16 | 每次打 Release 前逐项核对，确保产出的 APK 完整、可安装、可签名、无回归。
>
> **用法：** 打包前先做「清理 & 环境」，再按 1-9 顺序核对；其中第 8 项（真机回归）必须在 release 包上完成，不能用 debug 包替代。
>
> **校验产物：** 构建后 APK 必须是完整 ZIP（含 `META-INF` 与 `AndroidManifest.xml`）、已用正式证书签名（非 debug 签名）、`mapping.txt` 已生成。
>
> **发布渠道（2026-10-23 定）：**
> - **正式版** → GitHub Release（本清单全量执行）+ 内测群同步。tag 形如 `v1.4.2`。
> - **beta 版** → **不发 GitHub Release，只发内测群**。`versionName` 带后缀（`1.4.2-beta1`），tag 同形（`v1.4.2-beta1`）。
>   `release.yml` 已加拦截：**tag 名含 `-` 视为预发布**，只跑质量门与构建冒烟，不建 Release、不上传资产。
> - ⚠️ beta **不要**手跑 `tools/release-local.sh`——它「Release 不存在就创建」，会绕开 CI 拦截把 beta 发上 GitHub。

---

## 一、版本号

- [ ] `app/build.gradle.kts` 的 `versionCode` 已递增（单调递增，禁止回退，上架场景尤其重要）
- [ ] `gradle/libs.versions.toml` 的 `palmnote` 键与本次发布的语义化版本一致（如 `1.4.0`）——这是唯一手改点，`versionName` 由它派生（界面读 `BuildConfig.VERSION_NAME`）
- [ ] `versionName` 与 Git tag 一致（`app/build.gradle.kts` 只写 `libs.versions.palmnote.get()`，不要手改）
- [ ] `settings_about_version` 为格式串（`版本 %1$s`），版本值由 `BuildConfig.VERSION_NAME` 填充，**不再**写死在 `strings.xml`
- [ ] 输出的 APK 文件名符合 `PalmNote-<version>.apk`（`app/build.gradle.kts` 的 `outputFileName` 自动生成）

### 随包分发的发布元数据（资产与文档要同步）

- [ ] `CHANGELOG.md` 已更新：`[Unreleased]` 收成 `[<version>] - <日期>`，新条目按 Added/Changed/Fixed/Security 分类
- [ ] **应用内版本历史资产已重新生成**：`app/src/main/assets/changelog.txt` 必须与 `CHANGELOG.md` 同步（含新版本号与日期）；`changelog_en.txt` 同步英文版。`ChangelogAssetTest` 会校验当前版本号同时出现在两者中，忘记同步即单测变红
- [ ] **发布说明已同步**：`docs/release-notes/v<version>.md` 按 `CHANGELOG.md` 整理；`tools/release-local.sh` 与 `release.yml` 创建 Release 时优先读取它作为 GitHub Release 说明
- [ ] **README 与安全文档已同步**：`README.md` / `README.en.md` 的下载亮点、功能清单、权限与已知限制，以及 `SECURITY.md` 的支持版本已按本版更新
- [ ] `NOTICE` 与 `app/src/main/assets/NOTICE.txt` 保持**逐字节一致**（`NoticeConsistencyTest` 校验）；依赖有升级时两份都要改
- [ ] `LICENSE` 与 `app/src/main/assets/LICENSE.txt` 逐字节一致（GPL-3.0 全文，`static_gate.py` 校验 sha256）

## 二、签名配置

- [ ] `release.jks` 存在且为**正式发布证书**（`keytool -list -keystore release.jks` 核对别名/指纹）
- [ ] 密码/别名通过 `local.properties`（`RELEASE_STORE_*` / `RELEASE_KEY_*`）注入，**未入库**
- [ ] 构建产物签名验证通过：`apksigner verify --print-certs <apk>`，确认 `Signer #1` 是正式证书而非 debug
- [ ] ⚠️ `release.jks` 已**离线备份**（丢失无法找回，且不能从 git 恢复）
- [ ] 发布资产上传 / 替换：`bash tools/release-local.sh`（构建 → 证书指纹核对 → 覆盖上传 APK / mapping / SHA256SUMS → 服务端 digest 复验）。
      `--dry-run` 只构建与本地核对，`--install` 顺带 `adb install -r` 供真机回归；**Release 不存在时它会创建**，所以新版本也走这里。
- [ ] CI 侧行为：`release.yml` 的发布步骤只在**已签名**时执行，未签名时仅做构建冒烟、不动任何资产（避免把已发布的签名包覆盖成未签名包）。故**发版以本地脚本为准**，CI 负责质量门禁与冒烟。

## 三、Build Types

- [ ] `release`：`isMinifyEnabled = true`、`isShrinkResources = true`
- [ ] `release`：`signingConfig = release`（签名文件存在时）
- [ ] `release` 与 `debug` 的 `abiFilters` 符合预期（本项目 release 仅 arm64-v8a，debug 补 x86_64 供模拟器）
- [ ] `debug` 不应被误用于发布

## 四、ProGuard / R8 规则

- [ ] `app/proguard-rules.pro` 覆盖反射 / 序列化 / Gson / Room / 第三方 SDK 的 keep 规则
- [ ] 构建后已生成 `app/build/outputs/mapping/<variant>/mapping.txt`（证明 R8 混淆已执行）
- [ ] `mapping.txt` 已随本版本**归档留存**（崩溃堆栈反解依赖它）

## 五、清理 & 环境

- [ ] 本地构建前先 `./gradlew clean`，避免增量残留
- [ ] JDK 版本与项目要求一致（JBR/21，与 CI temurin 21 同步）
- [ ] Android SDK / `compileSdk` / AGP 版本匹配
- [ ] （可选）CI 干净环境构建：`assembleDebug assembleRelease` 冒烟通过

## 六、资源检查

- [ ] `lint` 通过（`lintRelease` / CI `lintDebug`），无资源缺失/引用错误
- [ ] `shrinkResources` 未误删运行时依赖的资源（尤其动态引用）
- [ ] 核对 APK 体积：dex / native so / assets 无意外膨胀
- [ ] 多语言/多 density 资源完整（`values-*`、`drawable-*`）

## 七、Manifest 检查

- [ ] `applicationId` / 版本信息正确
- [ ] 权限最小化（联网权限仅用于汇率更新与版本检查/下载，用户可在设置中关闭；其余均为本地功能所需）
- [ ] `lintVital` 通过，无致命 manifest 错误（历史案例：WorkManager 依赖被混淆/移除时 `WorkManagerInitializer` 冲突）

## 八、测试

- [ ] 单元测试通过：`./gradlew testDebugUnitTest`（含 Robolectric 迁移测试）
- [ ] Room schema 与代码一致（CI 已自动校验 `app/schemas` / `core/schemas`）
- [ ] **真机回归（release 包）：** 安装 release APK，走一遍核心流程——启动、账本、物品、生活、搜索、备份、应用锁、密码本（混淆后必须实测，debug 不混淆无法覆盖）
- [ ] 小组件回归：四档尺寸（4×2 / 2×2 / 4×1 / 4×4）逐档添加一枚，桌面渲染与画廊预览一致；卡圆角 28dp 与自定义背景位图同形；金额隐私态遮蔽（金额/占比/涨跌一起藏）
- [ ] 生活演示回归：开启演示 → 生活页各分类有示例（17 个可建模板）、统计页含「字段统计」聚合卡、生活 tab 横幅为互斥口径；关闭演示 → 示例清理、演示期自建记录毕业保留
- [ ] 生活提醒回归：物品维护记录（更换日期 + 周期天数）到周期当天后跑一次每日检查 worker，通知真弹且同周期不重复（v1.4.x 起提醒类首次真机见弹窗）
- [ ] 生日 v2 回归：编辑页粉稿全字段（日期巨字 / 人名 / 关系含自定义 / 提前量 / 礼物清单勾选与就地添加删除、空清单入口、暂存配图网格标「新礼物」/ 头像 / 生日照片相册 / 农历）；详情页 hero 徽标、清单行 ×N 徽标与缩略图大图、就地添加框对齐；列表淡粉卡倒计时徽标；分享卡徽标；深色主题下粉稿压浅色；备份恢复含头像与 images 目录
- [ ] 纪念日 v2 回归：通用编辑表单出现关系 / 提前提醒 / 按农历重复字段且可编辑；存量纪念日记录打开编辑不报错（空值兼容）；列表卡倒计时徽标；提前量每条独立 + 农历反算的提醒真机见弹窗（与生日同口径）
- [ ] MAP 回归：旅行计划「设底图」→ 图上添加/拖动/标注钉点 → 详情页钉点板展示；全程断网可用（零网络红线）

## 九、发布前最后核对（GitHub Releases）

- [ ] APK 上传后，下载并验证：文件大小与本地一致、可正常安装（`packagelnfo is null` 说明 APK 损坏）
- [ ] Release 标签 / 版本号 / 发布说明与 tag 对齐（发布说明来自 `docs/release-notes/v<version>.md`，内容与 `CHANGELOG.md` 一致）
- [ ] 确认上传的是**完整 APK**，不是残缺文件（历史教训：损坏 ZIP 上传后用户安装报 `packagelnfo is null`）

---

## 附录 A：关键命令

```bash
# 签名核对
keytool -list -v -keystore release.jks
apksigner verify --print-certs app/build/outputs/apk/release/PalmNote-<ver>.apk

# 完整性（ZIP 结构）
# APK 是 ZIP 容器，可用压缩工具打开验证

# 全量检查
./gradlew clean assembleRelease lintRelease testDebugUnitTest

# 冒烟（跳过 lint 致命校验时的兜底，正常发布不跳过）
./gradlew assembleRelease -x lintVitalRelease
```

## 附录 B：自动化覆盖对照

| 清单项 | CI（.github/workflows/ci.yml） | 本地必查 |
|---|---|---|
| 版本号 | ✅ `ChangelogAssetTest` / `NoticeConsistencyTest`（testDebugUnitTest 卡版本号与资产同步）；`versionCode` 递增仍需人工核对 | ✅ |
| 随包发布元数据 | ✅ `ChangelogAssetTest`（changelog.txt ↔ CHANGELOG.md）、`NoticeConsistencyTest`（NOTICE 双份 + LicenseScreen 清单） | ✅ |
| 签名 | ❌（CI 无密钥） | ✅ |
| Build Types | ✅ assembleRelease 冒烟 | ✅ |
| ProGuard/R8 | 部分（build 触发） | ✅ mapping 归档 |
| 清理 & 环境 | ✅ 干净环境构建 | ✅ clean |
| 资源 | ✅ lintDebug | ✅ |
| Manifest | ✅ lintDebug/lintVital | ✅ |
| 测试 | ✅ testDebugUnitTest + schema 校验 | ✅ 真机回归 |
| 发布前核对 | ❌ | ✅ |
