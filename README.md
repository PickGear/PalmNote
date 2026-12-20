<p align="center">
  <img src="docs/assets/app-icon.png" width="96" alt="PalmNote 应用图标">
</p>

<h1 align="center">PalmNote</h1>

<p align="center">
  <b>本地优先（local-first）的生活记录应用：记账 · 物品管理 · 生活规划与记录 · 密码本</b>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="https://github.com/PickGear/PalmNote/releases/latest">下载</a> ·
  <a href="CHANGELOG.md">更新日志</a> ·
  <a href="docs/privacy/privacy-zh.md">隐私政策</a> ·
  <a href="CONTRIBUTING.md">参与贡献</a>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2.21-purple.svg" alt="Kotlin 2.2.21">
  <img src="https://img.shields.io/badge/minSdk-26-brightgreen.svg" alt="minSdk 26">
  <img src="https://img.shields.io/badge/targetSdk-34-orange.svg" alt="targetSdk 34">
  <a href="https://github.com/PickGear/PalmNote/releases"><img src="https://img.shields.io/github/v/release/PickGear/PalmNote" alt="GitHub Release"></a>
  <a href="https://github.com/PickGear/PalmNote/actions/workflows/ci.yml"><img src="https://github.com/PickGear/PalmNote/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

> **⚠️ 声明：** PalmNote 正在活跃开发中，可能存在问题和未完善的功能，欢迎反馈与建议！当前 1.5.0 中生活页功能与桌面小组件尚未完成，暂不能正常使用，请等待后续更新。

PalmNote 无需注册，数据全部存储于本地；仅汇率更新与 GitHub 版本检查 / 下载按需联网，均可在设置中关闭。

## 截图

<table>
  <tr>
    <td align="center"><b>首页</b></td>
    <td align="center"><b>物品</b></td>
    <td align="center"><b>添加物品</b></td>
  </tr>
  <tr>
    <td><img src="screenshots/zh/dashboard.jpg" width="240"></td>
    <td><img src="screenshots/zh/items.jpg" width="240"></td>
    <td><img src="screenshots/zh/add_item.jpg" width="240"></td>
  </tr>
  <tr>
    <td align="center"><b>账单</b></td>
    <td align="center"><b>记一笔</b></td>
    <td align="center"><b>生活</b></td>
  </tr>
  <tr>
    <td><img src="screenshots/zh/bills.jpg" width="240"></td>
    <td><img src="screenshots/zh/add_entry.jpg" width="240"></td>
    <td><img src="screenshots/zh/life.jpg" width="240"></td>
  </tr>
</table>

## 下载

[![GitHub Release](https://img.shields.io/github/v/release/PickGear/PalmNote?label=最新版本)](https://github.com/PickGear/PalmNote/releases/latest)

从 [Releases](https://github.com/PickGear/PalmNote/releases) 下载最新 APK（当前正式版 **v1.5.0**），或[自行构建](#构建)。

**v1.5.0 亮点**
- 多币种记账与汇率闭环、周期转账、信用卡账期、应用内检查更新、演示模式
- 生活页、物品页、账户页与桌面小组件全面重做
- 移除截图 OCR，安装包体积由约 71 MB 缩减至约 15 MB

**注意**：生活页功能与桌面小组件尚未完成，暂不能正常使用，请等待后续更新。详见 [更新日志](CHANGELOG.md) 与 [发布说明](docs/release-notes/v1.5.0.md)。

## 功能特性

### 🏠 首页 Dashboard
- 净资产、月度收支概览，净资产卡支持金额隐私开关（隐藏金额、收支与涨跌方向）
- 预算提醒（长期预算模板）、目标进度、生日 / 纪念日倒计时
- 卡片拖拽排序、自定义显隐与卡片内容切换
- 首次启动引导（功能介绍）

### 📦 物品管理
- 物品录入、分类、状态追踪（持有/闲置/已出/丢失/退役）
- 使用记录、日均成本计算、单次成本统计
- 维护周期提醒（按更换日期与周期推算到期日，同周期只提醒一次）
- 添加 / 编辑物品页重做：图片矩阵、获取方式六类分组与自定义、分类色联动、保修精确到天
- 物品清出支持自选日期，重做退役 / 丢失 / 售出弹窗
- 多档网格 / 列表卡片样式与卡片样式预览页
- 保修 / 保险提醒、关联账单、图片附件

### 💰 记账
- 多账本、多账户（钱包）管理；账户支持分组、卡片堆叠 / 平铺视图、自定义卡面、品牌与银行矢量图标
- 账户详情全屏页：月度收支卡、近 6 个月趋势、账户全部账单；信用卡支持额度 / 账单日 / 还款日 / 可用额度与还款倒计时
- 多币种与汇率闭环：本位币、锚点汇率历史、币种与汇率设置页，支持手动录入 / 导入 / 联网更新；记账、转账、报表、预算与资产统一本位币口径
- 周期转账：规则管理、到期自动生成转账账单并同步双边余额，余额不足或账户缺失时记录失败原因
- 「记一笔」重构：金额与账户合并卡片、计算器、收 / 支 / 转账切换、转账手续费与跨币种转账
- 预算升级为长期模板：周期（周 / 月 / 年）× 范围（全部 / 分类 / 账本）自由组合
- 收支分类、月度 / 年度报表
- 报销管理：支出标记「可报销」，支持部分报销、代记收入与撤销，统计页查看「净支出」
- 账单每日小票（明细流水与分类汇总双样式，可保存到相册或分享）
- 回收站：删除钱包 / 账本 / 分类时，账单与物品移入回收站，可随时恢复
- 日历视图、高级筛选
- CSV/XLSX 导入（支持支付宝加密 ZIP 直读；1.5.0 起移除截图识别 OCR）、账单流水导出（CSV，13 列，可选时间范围，UTF-8 带 BOM）
- 导入账单改版为「分拣台」，待复核项一目了然，支持一键撤销
- 演示模式（沙盒）：示例数据与自记内容隔离，关闭演示时清空示例并将自建内容迁回真实账本
- 桌面小组件

### 🌿 生活模块（⚠️ 尚未完成，暂不能正常使用）
- **计划类**（7）：存钱计划、购物计划、待办、旅行计划、阅读、学习计划、物品维护
- **时间类**（4）：倒计时、正数日、生日、纪念日
- **记录类**（6）：打卡（热力图）、心情（日历+趋势图）、日记、订阅记录、专注计时、身体记录
- **通用能力**：自定义模板、目标管理、字段库八项常用预设、多图相册字段、跨模块关联、成就徽章
- **生活首页改版**：日期行、周历条、分类入口、今日概览、逾期独立卡、今日安排、生活事件与最近记录一屏呈现；月历与日期选择改为底部浮层
- **生日 v2**：粉色主题、关系（含自定义）、每条提醒独立提前量、礼物清单、农历生日、头像与照片相册；详情页礼物可勾选、添加删除与多图拖拽
- **纪念日**：可单独关闭提醒，支持关系、提前提醒（0–30 天）与按农历重复
- **地图钉点**：旅行等模板支持离线底图钉点，图上添加 / 拖动 / 命名并在详情页展示
- 统计页「字段统计」按模板聚合数值字段累计、均值与记录次数
- 删除的记录进入回收站，可随时恢复

### 🎨 主题与外观
- 多套主题色包 + 自定义颜色
- 6 款渐变壁纸，支持自定义图片壁纸（模糊/透明度可调）
- 应用图标四档可选（含白青配色）
- 账本 / 分类 / 账户自定义图标上传与卡面背景；图片上传统一裁剪页（旋转、比例、状态恢复）
- 桌面小组件重做（⚠️ 尚未完成，暂不能正常使用）：十族四档尺寸、画廊式添加页、每实例背景与透明度、配色覆盖、统一圆角卡片，适配深色模式

### 🔑 密码本
- 纯离线密码管理：标题/用户名/密码/网址/备注/分类
- 密码生成器（长度与字符集可配、熵强度提示）
- 搜索、分类筛选、密码遮罩查看、一键复制
- 独立主密码或**无锁模式**（可跳过密码），字段级 AES-256-GCM 加密
- **生物识别解锁**（指纹/面部，Keystore 密钥包裹）
- 自动锁定规则可配置（立即 / 跟系统锁屏 / 超时）

### 🔒 安全
- 应用锁（PIN + 生物识别，PBKDF2 加密），自动锁定规则可配置
- SQLCipher 全库加密（AES-256）
- 密码本字段级 AES-GCM 加密 + 密钥包裹
- AES-GCM 加密备份；备份自包含便携密钥，换机 / 重装可直接恢复
- 数据本地存储、离线可用；仅汇率更新与 GitHub 版本检查 / 下载按需联网，均可在设置中关闭
- 应用内「检查更新」：正式版检查、语义版本比较、自动检查间隔（默认关闭）、下载后校验 SHA-256 并拉起系统安装器

## 技术栈

| 层 | 方案 |
|---|------|
| 语言 | Kotlin 2.2.21 |
| UI | Jetpack Compose + Material 3 |
| 数据库 | Room 2.7.2 |
| 偏好存储 | DataStore |
| 图片加载 | Coil 3 |
| 导航 | Navigation Compose |
| 图表 | Compose Canvas 自绘 |
| 依赖注入 | Hilt |
| 备份加密 | AES-GCM + PBKDF2 |
| 数据库加密 | SQLCipher |
| 后台任务 | WorkManager |
| 序列化 | Kotlinx Serialization |
| 农历 | Lunar |
| 生物识别 | AndroidX Biometric |
| 构建 | Gradle（AGP 8.13）+ Kotlin DSL |

## 架构

双模块结构（`:core` + `:app`）：

```
core/                      # 核心库模块（namespace: com.palmnote）
├── src/main/java/com/palmnote/
│   ├── data/              # 数据层
│   │   ├── datastore/     # DataStore 偏好
│   │   ├── db/            # Room DAO/Entity/迁移/schema
│   │   ├── event/         # 事件总线
│   │   ├── lock/          # 应用锁加密
│   ├── domain/            # 领域层
│   │   ├── model/         # 领域模型
│   │   ├── repository/    # Repository 接口
│   │   ├── service/       # 业务服务（TriggerEngine 等）
│   │   └── util/          # 工具类（DateUtils/CurrencyUtils）
│   ├── di/                # Hilt 注入（@Qualifier 等）
│   └── ui/                # 通用 UI：components/theme/lock/notification/widget
├── src/main/res/          # core 资源（字符串/主题）
└── schemas/               # AppDatabase Room schema（v1-v21）

app/                       # 应用模块（namespace: com.palmnote.app）
├── src/main/java/com/palmnote/
│   ├── data/              # 备份/导入导出/repository 实现/worker
│   ├── feature/           # 密码本（字段级加密）+ usecase
│   ├── ui/                # 业务 UI：asset/bills/dashboard/life/settings/search/navigation/backup
│   └── PalmNoteApp.kt     # Application
├── src/main/res/          # app 资源（含与 core 共用的字符串 key）
└── schemas/               # VaultDatabase Room schema（v1-v4）
```

> core 不依赖 app；app 依赖 core（`implementation(project(":core"))`）。
> AppDatabase 由 core 导出 schema 至 `core/schemas`，迁移测试经 assets 读取校验。

## 构建

```bash
# 克隆项目
git clone https://github.com/PickGear/PalmNote.git

# 打开 Android Studio 或命令行构建
./gradlew assembleDebug
```

**环境要求：**
- Android Studio（支持 AGP 8.13）
- JDK 17
- compileSdk 36 / targetSdk 34（自用/侧载；上架时按需升回）

## 设计规范

- 全局设计系统（色彩、字体、间距、组件、动画）：[docs/design-spec.md](docs/design-spec.md)

## 隐私

**数据只存本机、不上传、不收集。** 无账号、无遥测、无广告与统计 SDK，所有账单、物品、笔记数据只存储在本机；
仅在「汇率更新」与「GitHub 版本检查/下载」时访问网络，两项均可在设置中关闭或改为手动导入。

完整说明（数据结构、加密方式、删除与导出）见 [隐私政策](docs/privacy/privacy-zh.md)。

## 权限说明

PalmNote 遵循最小权限原则，申请的全部权限如下：

| 权限 | 用途 |
| --- | --- |
| 网络访问 | 仅用于拉取汇率与检查/下载 GitHub 新版本；不上传任何本地数据，可在设置中关闭自动检查与自动更新汇率 |
| 安装未知应用（Android 8+） | 仅用于 App 内下载新版本 APK 后拉起系统安装器覆盖安装（仍由系统弹窗确认） |
| 通知（Android 13+） | 仅用于生活规划的提醒；首次进入主界面时询问一次，拒绝不影响其他功能 |
| 日历读写 | 仅在打开「日历同步」开关时申请，用于将待办/纪念日写入系统日历 |
| 精确闹钟 | 仅用于提醒准点触发；需要时引导到系统设置页手动开启 |
| 开机自启 | 仅用于重启手机后恢复已设定的提醒，不采集任何数据 |

账单、备份与崩溃日志的导入导出全部通过系统文件选择器（SAF）完成，**无需存储权限**；应用不申请相机权限。

## 已知限制

PalmNote 的数据全部保存在本机，不设云端账户与同步服务。以下限制与这一设计方式有关，使用前请知悉：

- **生活页与桌面小组件尚未完成**：当前 v1.5.0 中生活页功能与桌面小组件仍处于开发中，暂不能正常使用，请等待后续更新。
- **本机是唯一副本**：卸载应用或清除数据后记录无法找回，没有云端可以恢复。
- **数据安全靠习惯**：应用内置自动备份（默认关闭，可在「设置 → 数据与备份 → 备份与恢复」开启）与手动备份；备份位置可选网盘同步文件夹。请定期确认备份状态。
- **主密码无法找回**：密码本与加密备份都由主密码保护，忘记后任何人都无法恢复。
- **应用内更新可选**：可在「设置 → 检查更新」手动检查正式版（自动检查默认关闭），应用内下载会校验 SHA-256 并由系统安装器确认安装；也可到 [Releases](https://github.com/PickGear/PalmNote/releases) 手动下载覆盖安装。
- **解析不猜测**：账单文件缺字段或对不上分类时会进「待复核」，导入页明确列出而不是静默填入猜测值。
- **不含截图 OCR**：1.5.0 起移除截图识别记账及 OCR 原生库，账单导入保留 CSV / XLSX / 支付宝加密 ZIP 文件导入。
- **功能仍在持续打磨**：1.5.0 已完成主要功能闭环，但项目仍处于活跃开发中，部分场景可能不够完善，欢迎通过 Issues 反馈。

## 如何贡献

欢迎提交 Bug、功能建议与代码：

- 提交 Bug 或功能请求 → [Issues](https://github.com/PickGear/PalmNote/issues)
- 提交代码 → [Pull Requests](https://github.com/PickGear/PalmNote/pulls)
- 交流群（QQ）→ 1036958236（学习交流与建议）
- 贡献指南 → [CONTRIBUTING.md](CONTRIBUTING.md)
- 安全漏洞报告 → [SECURITY.md](SECURITY.md)
- 社区行为准则 → [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)

## 开源协议

本项目基于 [GPL-3.0](LICENSE) 许可证发布。第三方组件及依赖的版权与许可证声明见 [NOTICE](NOTICE)。

## 免责声明

PalmNote 与微信、支付宝、各银行及其他第三方支付 / 金融服务的权利人无任何关联、合作或背书关系。对第三方账单文件（CSV/XLSX/加密 ZIP）的导入仅为在本地对用户自有数据作格式兼容处理；界面与账户图标中的第三方品牌名称与标识仅用于识别与描述，相关商标归其权利人所有。账单解析全程在设备本地完成，不联网、不上传任何数据。

本软件按"现状"提供，不附带任何形式的担保；因使用本软件导致的任何数据丢失或损失，开发者不承担责任。完整的担保免责与责任条款见 [GPL-3.0 LICENSE](LICENSE)。

## 联系方式

- GitHub Issues：https://github.com/PickGear/PalmNote/issues
