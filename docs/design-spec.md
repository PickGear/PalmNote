以下是调整后的完整 **PalmNote 设计规范 v6.0**：

---

# PalmNote 设计规范

> v6.0 | 2026-12-19 | Material3 + Jetpack Compose | 纯本地存储 | Hilt DI
> 本规范涵盖全局设计系统 + 生活模块 + 密码本模块专属规范。生活模块以 `[Life]` 标记，密码本模块以 `[Vault]` 标记。
>
> **v6.0 变更说明（对齐 1.5.0 现状）：** §6.12 底栏第 3 个 Tab 文案「账本」→「账单」；§8 权限表按 `AndroidManifest.xml` 重写（`INTERNET` / `ACCESS_NETWORK_STATE` 已声明，仅用于汇率更新与 GitHub 版本检查；`REQUEST_INSTALL_PACKAGES` 用于应用内更新安装；OCR 与 PaddleOCR / ONNX Runtime / OpenCV 已移除）；§12 补充 1.5.0 记一笔改版要点；§15.1 生活首页按 v10 看板（`LifeHomeBoard.kt`）重写；§15.2 路由更正为 10 个目的地、`LifeCreateRecord` 改按 `templateId`；§16 更新备份 / 网络现状；新增 §十七 汇总 1.5.0 新增与改版模块。**注：1.5.0 发布说明标注生活页与桌面小组件尚未完成、暂不可用，相关状态以发布说明为准。**
>
> **v5.2 变更说明：** 生活模块规范**回写至 v1.40 现状**（纯文档校准，未改一行代码）。§15.1 首页树按 `LifeScreen.kt` 重写（v4.6 动态分类蓝图作废，保留为历史）；§15.2 路由按 `LifeRoute.kt` 更正为实际 11 个目的地（原稿 13 个目的地名全部作废）；§15.3.1 `FieldType` 枚举更正为 35 常量 / 34 逻辑类型；§6.12 与 §5.3.2 `BarChart` 行的统计入口改为「顶栏图标」；§5.3 标注「`AppIcon` 规范在、生活模块零接线」；§6.5 标注生活页 FAB 为自绘胶囊、`StaggeredFabMenuItem` 全仓未使用。依据：本轮回写时逐条对照代码的审计记录 §7 / §12.4（第 37、42 项）；现状以代码为准（`LifeScreen.kt` / `LifeRoute.kt`）。
>
> **v5.1 历史变更说明：** 安全与 OCR 升级——**数据库 SQLCipher 全库加密**（`EncryptedOpenHelperFactory`，明文库自动迁移）；**OCR 引擎由 ML Kit 替换为 PaddleOCR PP-OCRv6**（`OcrEngine` 接口抽象 + `PaddleOcrEngine`，ONNX Runtime 离线推理，模型打包 assets，release 仅 arm64-v8a）。**（该 OCR 链路已于 1.4.2–1.5.0 整体下线，本节仅作历史记录。）**
>
> **v5.0 变更说明：** 架构对齐当前实现——依赖注入从手动 DI（AppContainer）回归 **Hilt**（KSP 编译期）；密码本模块 v1.3.0 已实现（`feature/vault`，字段级 AES-256-GCM + 独立主密码密钥包裹，DB v5 Migration4To5）；15.4 动态分类标注为规划中（当前 `LifeTemplate.category` 保持 `String`）；版本号升 1.3.0。
>
> **v4.7 变更说明：** 取消模块化架构（PalmModule / ModuleRegistry / Tab 动态配置），底栏恢复为固定 4 Tab（首页/物品/账本/生活）。新增模块（密码本、未来 AI/云备份）均通过 Dashboard 卡片入口，不占用底部 Tab。删除第 17 章模块化架构相关内容。
>
> **v4.6 变更说明：** 分类系统重构（规划）：静态三分类 → 用户可定义分类（LifeCategory 实体 / categoryId FK / 动态 Section 渲染 / 分类管理 UI）；FieldType 类型系统统一（enum 扩展至 19 种 / Wizard 全部可用 / DECIMAL 移除）；卡片渲染解耦（基于 layoutType 而非分类）；分类色重命名（时间→纪念）。详见 15.4 节标注。
>
> **v4.5 变更说明：** 生活模板字段类型扩充（TOGGLE / RATING / IMAGE / URL / CURRENCY / TAG）。
>
> **v4.4 变更说明：** 新增密码本模块设计文档（feature-vault.md，后移出仓库）；权限章节补充 INTERNET 运行时请求规范；架构章节补充 Vault + 未来 AI/Cloud 模块引用。
>
> **v4.3 变更说明：** 对齐代码实际实现；修正颜色值（ExpenseRed/IncomeGreen/Amber/底部导航选中色）；修正组件命名（开关组件统一命名为 CapsuleSwitch）；修正模板颜色引用方式（composable 函数 → val 属性）；修正备份方式（WebDAV → 本地 ZIP）；补全技术栈（Paging3/Biometric/Lunar）；修正 AppIcon 查询方式（valueOf → fromName）。

---

## 一、色彩

### 1.1 主题系统与亮色主题

品牌主色由**主题包系统**驱动（`ThemePackages`），用户可在设置页切换：

| 主题包 id | Light primary | Dark primary |
|-----------|---------------|--------------|
| **cyan（默认）** | **`#0891B2`** | **`#22D3EE`** |
| green | `#2D4A3E` | `#7BC4A0` |
| blue | `#1565C0` | `#64B5F6` |
| purple | `#6A1B9A` | `#BA68C8` |
| orange | `#E65100` | `#FF8A65` |
| red | `#C62828` | `#EF5350` |
| teal | `#00695C` | `#4DB6AC` |
| pink | `#AD1457` | `#F06292` |

`primaryContainer = lightPrimary.copy(alpha = 0.12f)`，`onPrimaryContainer = lightPrimary`。
自定义 HEX 色值以 `#` 前缀存储，暗色侧自动提亮 1.3 倍。

固定中性 token（不随主题包变化）：

| Token | 色值 | Material3 通道 |
|-------|------|---------------|
| AccentOrange | `#FF8C42` | secondary |
| StatusActive / Success | `#34A853` | tertiary |
| Warning | `#FFBD44` | 自定义（`ColorScheme.warning()`） |
| ErrorLight | `#EA4335` | error |
| BackgroundLight | `#F8F6F3` | background |
| SurfaceLight | `#FFFFFF` | surface |
| SurfaceVariantLight | `#F2EFE9` | surfaceVariant |
| TextPrimaryLight | `#1C1B1F` | onSurface |
| TextSecondaryLight | `#7A7570` | onSurfaceVariant |
| OutlineLight | `#D0CBC5` | outline |

### 1.2 暗色主题

`primary` 取所选主题包的 `darkPrimary`（见 1.1 表）。其余固定：

| Token | 色值 | Material3 通道 |
|-------|------|---------------|
| DarkSecondary | `#F0A060` | secondary |
| DarkSuccess | `#66D98D` | tertiary |
| DarkWarning | `#E8B94A` | 自定义 |
| ErrorDark | `#FF6B6B` | error |
| BackgroundDark | `#121212` | background |
| SurfaceDark | `#1E1E1E` | surface |
| SurfaceVariantDark | `#2A2A2A` | surfaceVariant |
| TextPrimaryDark | `#E8E8E8` | onSurface |
| TextSecondaryDark | `#ABABAB` | onSurfaceVariant |
| OutlineDark | `#4A4540` | outline |

### 1.3 模块色调

模块品牌色常量（图标底色、选中态等）：

| 常量 | 色值 | 模块 |
|------|------|------|
| ModuleHome | `#0891B2` | 首页（与默认主题包一致） |
| ModuleItem | `#2A6BAB` | 物品 |
| ModuleBill | `#A67A00` | 账单 |
| ModuleLife | `#C2185B` | 生活 |
| ModuleSettings | `#607D8B` | 设置 |

页面浅色容器色调：

| 模块 | Light 色值 | Dark 色值 | tint 函数 |
|------|-----------|----------|----------|
| 资产 Asset | `#E8EFF5` | `#1A2A36` | `assetTint()` |
| 账单 Bill | `#FFF8EE` | `#2E261A` | `billTint()` |
| 目标 Goal | `#EAF4EC` | `#1A2E20` | `goalTint()` |
| 纪念日 Anniversary | `#FFF0EE` | `#2E1A1C` | `anniversaryTint()` |
| 瞬间 Moment | `#F4EFFE` | `#221A30` | `momentTint()` |
| **密码本 Vault** | **`#6750A4`** | **`#D0BCFF`** | **`vaultTint()`** |

### 1.4 语义色

| 场景 | 通道 |
|------|------|
| 打卡/Checkbox 选中 | tertiary |
| 进度条/完成态 | tertiary |
| 高紧急（≤1天） | error |
| 中紧急（≤3天） | secondary |
| 低紧急（≤7天） | warning() |
| 预算超支警告 | error（暗色 `#FF8A8A`） |

### 1.5 自定义颜色（Color.kt 定义）

| 名称 | 色值 | 用途 |
|------|------|------|
| ModuleHome / ModuleItem / ModuleBill / ModuleLife / ModuleSettings | 见 1.3 | 各模块品牌色 |
| InfoBlue | `#4285F4` | 资产模块蓝色、设置项图标 |
| ModuleLife | `#C2185B` | 生活模块、设置项图标 |
| StatusLost | `#FF6B6B` | 状态丢失 |
| StatusActive | `#34A853` | 状态活跃、设置项图标 |
| IncomeGreen | `#34A853` | 收入（绿） |
| IncomeGreenLight | `#8FE8C0` | 彩底卡面（品牌青）上的收入数值与上涨方向 |
| ExpenseRed | `#EA4335` | 支出（红） |
| Amber | `#FBBC04` | 缓存、设置项图标 |
| Purple | `#9C27B0` | 搜索分类图标 |

### 1.6 Switch 颜色

`CapsuleSwitch` 的 `checkedTrackColor` 默认取 `MaterialTheme.colorScheme.primary`（随主题包），调用方可显式覆盖。

### 1.7 `[Life]` 生活模块色彩体系

#### 1.7.1 预置分类色

预置 3 个分类（用户可新增/重命名/删除），每个分类有独立色调：

| 预置分类 | Light 色值 | Dark 色值 | tint 函数 | 说明 |
|---------|-----------|----------|----------|------|
| 🎯 计划 | `#E8F0FC` | `#121E33` | `lifePlanTint()` | 亮蓝基调：蓝图、秩序、远见 |
| 📅 时间 | `#F3EAF9` | `#231830` | `lifeTimeTint()` | 亮紫偏品红基调：时光、节奏、永恒 |
| 📓 记录 | `#E6F5EF` | `#132822` | `lifeRecordTint()` | 亮绿基调：记忆、档案、积累 |

> **判定规则：** 每条模板仅唯一命中一个分类。
> - **计划**：有明确完成状态的模板（存款/学习/待办/旅行/阅读/购物）
> - **时间**：锚定在一个日期上的模板（生日/纪念日/倒计时/正数日）
> - **记录**：持续累积、无自然终态的模板（日记/心情/打卡/订阅/报告）
>
> 用户创建自定义模板时可自由选择任一分类，也可新增自定义分类。

#### 1.7.2 预设模板专属色

每个预设功能模板拥有独立色彩，用于图标、进度条、Tag、左侧彩色条等。

> ⚠️ **本表原值已过时，勿据此实现。** 身份色的唯一真源是
> `core/src/main/java/com/palmnote/ui/theme/Color.kt` 的 `LifeTemplateIdentityHex`
> （`LifeSaving` 等 val 一律由它 `identity(...)` 派生，不再各写一份字面量）。
> 下表已按该真源更正 —— **原表 16 项里有 11 项与真源不同**（如购物 `#7C8CF0`→`#FF7043`、
> 打卡 `#FF7043`→`#3F51B5`、倒计时 `#F07070`→`#FFCA28`），原表还把「旅行」与「购物」、
> 「学习」与「日记」等写成了同色。

| 模板 | 图标 key | 色值（§5.2 定案） |
|------|---------|------|
| 存钱计划 | `savings` | `#EC407A` |
| 购物计划 | `shopping_cart` | `#FF7043` |
| 订阅记录 | `subscriptions` | `#FFB300` |
| 待办 | `checklist` | `#5C6BC0` |
| 打卡 | `calendar_month` | `#3F51B5` |
| 纪念日 | `celebration` | `#EF5350` |
| 生日 | `cake` | `#F06292` |
| 倒计时 | `timer_off` | `#FFCA28` |
| 正数日 | `trending_up` | `#AB47BC` |
| 日记 | `book` | `#7E57C2` |
| 心情 | `mood` | `#FFA726` |
| 阅读 | `menu_book` | `#26A69A` |
| 旅行计划 | `flight` | `#66BB6A` |
| 学习计划 | `school` | `#29B6F6` |
| 周报月报 | `BarChart` | `#42A5F5` |
| 专注 | `timer` | `#00ACC1` |
| 身体记录 | `fitness_center` | `#00897B` |
| 物品维护 | `build` | `#8D6E63` |

#### 1.7.3 自定义模板颜色选择器

用户创建自定义模板时可从预设色板中选择，或输入自定义 HEX。色板按色相排列（红→橙→黄→绿→青→蓝→紫→灰棕），共 16 色：

```kotlin
val lifeColorPalette = listOf(
    // 红色系
    "#EC407A",  // 存钱计划
    "#F07070",  // 倒计时/纪念日
    "#E53935",  // 深红
    // 橙色系
    "#FF7043",  // 旅行计划/打卡记录
    "#FF8C42",  // AccentOrange
    // 黄色系
    "#FFCA28",  // 生日/心情记录
    // 绿色系
    "#66BB6A",  // 订阅记录
    "#50C890",  // 正数日
    "#26A69A",  // 阅读计划
    // 青蓝色系
    "#00ACC1",  // 专注记录
    "#42A5F5",  // 周报月报
    "#5C6BC0",  // 待办任务
    // 紫色系
    "#AB47BC",  // 学习计划/日记
    "#7C8CF0",  // 购物计划
    // 灰棕色系
    "#78909C",  // 中性灰
    "#8D6E63"   // 暖棕
)
```

**颜色选择器组件规格：**

| 属性 | 规则 |
|------|------|
| 色块尺寸 | 36dp × 36dp，圆角 medium（12dp） |
| 选中态 | 外边框 2dp `primary`，内部对勾图标 16dp 白色 |
| 排列 | 水平 6 个一行，间距 xs（8dp） |
| 自定义输入 | OutlinedTextField，HEX 格式，右侧预览色块 36dp × 36dp |

#### 1.7.4 心情专属色

| 心情 | Emoji | 色值 | 用途 |
|------|-------|------|------|
| HAPPY | 😄 | `#FFCA28` | 心情日历背景、趋势图柱色 |
| NORMAL | 🙂 | `#78909C` | — |
| UPSET | 😔 | `#5C6BC0` | — |
| SAD | 😢 | `#EF5350` | — |
| ANGRY | 😡 | `#E53935` | — |

---

## 二、字型（Typography）

12 级 Material3 Typography：

| Style | 字号 | 行高 | 字重 | 场景 |
|-------|------|------|------|------|
| displaySmall | 24sp | 30sp | Medium | 大号计数器、App 标题 |
| headlineLarge | 22sp | 28sp | Bold | 页面大标题 |
| headlineMedium | 20sp | 26sp | Medium | 问候语、统计数字、记账金额 |
| titleLarge | 18sp | 24sp | Medium | 列表标题、Dialog 标题 |
| titleMedium | 16sp | 22sp | Medium | 卡片标题、BottomSheet 标题、Tab 选中态 |
| titleSmall | 14sp | 20sp | Medium | 设置页 SectionHeader |
| bodyLarge | 16sp | 24sp | Normal | 列表项标题、设置项标题、内容正文 |
| bodyMedium | 14sp | 20sp | Normal | 名称、次要内容、表单占位文字 |
| bodySmall | 12sp | 16sp | Normal | 日期、摘要、副标题、提示文字 |
| labelLarge | 14sp | 20sp | Medium | 按钮文字、键盘保存按钮 |
| labelMedium | 12sp | 16sp | Medium | 标签、Snackbar 操作按钮 |
| labelSmall | 10sp | 14sp | Medium | 分类文字、星期、底部导航文字 |

`[Life]` 生活模块无额外字体，全部复用上述 12 级 Typography。

---

## 三、圆角（Shape）

| Token | 值 | 场景 |
|-------|-----|------|
| extraSmall | 4dp | 进度条圆角 |
| small | 8dp | 图标选择项、输入框圆角、Snackbar、Tag/Chips |
| medium | 12dp | 按钮、输入框、SettingRow 点击区、设置弹窗选项行 |
| large | 16dp | Card 卡片、分类药丸标签、FAB、ModuleCard |
| extraLarge | 24dp | Dialog、BottomSheet |

`[Life]` 生活模块无额外圆角 Token，全部复用上述 5 级 Shape。

---

## 四、间距（4dp 基准网格）

| Token | 值 | 场景 |
|-------|-----|------|
| xxs | 4dp | 文字与图标间、键盘按键间距 |
| xs | 8dp | **卡片间距（统一）、** 表单字段间距、标签间距 |
| sm | 12dp | 并列模块间距、表单字段间距、卡片内容区垂直间距 |
| md | 16dp | Card padding、页面边距、SettingRow 水平内边距、BottomSheet 内容区内边距 |
| lg | 24dp | 大区块间距、Dialog 内边距 |
| xl | 32dp | 页面顶部间距、底部垫底 |

> **v4.2 变更：** 卡片间距统一从 16dp 改为 8dp（包括 Dashboard、Asset、Bill、Life、Detail 页等所有页面的卡片列表）

`[Life]` 生活模块无额外间距 Token，全部复用上述 6 级间距。

---

## 五、图标

### 5.1 全局图标库

**统一使用 `AppIcon` 枚举（120+ 个），定义在 `ui/theme/AppIcon.kt`。**

存储策略：数据库存枚举 name 字符串，UI 层通过 `AppIcon.fromName(name)` 转为 `ImageVector`（带 fallback，不会抛异常）。

### 5.0 应用启动图标（launcher icon）

**应用启动图标为项目原创矢量设计**（`res/drawable/ic_launcher_foreground_bw.xml` / `_wb` / `_wc`），非第三方素材：

- 前景/背景配对变体：青白（cyan-white，**默认**，`ic_launcher_background_cyan` + 白色前景
  `ic_launcher_foreground_bw`）、白青（`ic_launcher_background` 白底 + 青前景
  `ic_launcher_foreground_wc`）、黑白（`ic_launcher_background_bw` + 白前景）、
  白黑（`ic_launcher_background` + 黑前景 `ic_launcher_foreground_wb`），由
  `AppIconManager` 通过 activity-alias 切换，用户可在「通用设置 → 应用图标」选择。
  旧的「绿白」样式已下线，老用户偏好值 `green_white` 归一化为白青
  （alias 组件名仍为 `IconGreenWhite`，避免桌面图标消失）
- 自适应图标（`mipmap-anydpi-v26`），无位图素材、无外部下载资源，不存在版权/授权问题

（注：`AppIcon` 枚举基于 AndroidX `material-icons-extended` 的 Material Symbols 线性图标，Apache 2.0，用于应用内 UI，与启动图标无关。）

### 5.2 图标尺寸规范

| 场景 | 容器 | 图标大小 |
|------|------|---------|
| 分类标签（IconPicker 网格） | 40dp 圆角方形 | 24dp |
| 分类标签（CategoryGrid） | 44dp 圆角方形 | — |
| 列表项图标 | 40dp 圆形衬底 | 20dp |
| 设置项图标 | 40dp 圆形彩色衬底 | 20dp |
| 弹窗选项图标 | 36dp 圆形彩色衬底 | 20dp |
| FAB 图标（标准） | — | 24dp |
| 空状态图标 | — | 64dp |

### 5.3 `[Life]` 生活模块图标规范

> **⚠️ 规范在、代码零接线（v1.40 现状，2026-09-29 核对）**：`app/src/main/java/com/palmnote/ui/life` 下
> **0 处** `AppIcon` 引用 —— 生活页一律直接用裸 `Icons.Outlined.*` / `Icons.Filled.*`
> （顶栏三图标即 `Outlined.BarChart` / `Outlined.Search` / `Outlined.GridView`）。
> 本小节列出的 `AppIcon` 枚举**确实都已经存在**（§5.3.2 的表不是空头规划），只是生活模块**没有接线**。
> **待拍板**：是「按本节把生活模块接到 `AppIcon`」，还是「把本节改成反映裸图标的现状」——
> 两种都是一次成型，不要各改一半。

#### 5.3.1 总体规则

生活模块延续全局 `AppIcon` 枚举体系，新增图标全部添加到 `AppIcon.kt`，风格与现有图标保持一致（Material Symbols 线性风格，Rounded）。

存储策略：数据库存枚举 name 字符串，UI 层通过 `AppIcon.fromName(name)` 转为 `ImageVector`（带 fallback，不会抛异常）。

#### 5.3.2 新增 AppIcon 枚举

**功能入口图标：**

| AppIcon 枚举名 | 用途 |
|---------------|------|
| `Assignment` | 预置分类：「计划」图标 |
| `CalendarMonth` | 预置分类：「时间」图标 |
| `AutoStories` | 预置分类：「记录」图标 |

**预设模板图标：**

| AppIcon 枚举名 | 用途 |
|---------------|------|
| `Savings` | 存钱计划 |
| `ShoppingCart` | 购物计划 |
| `Flight` | 旅行计划 |
| `MenuBook` | 阅读计划 |
| `School` | 学习计划 |
| `EditNote` | 待办任务 / 日记 |
| `HourglassTop` | 倒计时 |
| `TrendingUp` | 正数日 |
| `Cake` | 生日 |
| `Favorite` | 纪念日 |
| `CheckCircle` | 打卡记录 |
| `Timer` | 专注记录 |
| `Autorenew` | 订阅记录 |
| `BarChart` | 统计与报告（v1.27：原「周报月报」模板已退役，报告归**统计页**）。**v1.40 起生活页统计入口回到顶栏右侧图标**（`Icons.Outlined.BarChart`）；v1.34 的「全部视图搜索条右侧」随「全部」三视图退役作废） |

**心情模块图标：**

| AppIcon 枚举名 | 用途 |
|---------------|------|
| `SentimentSatisfied` | 心情模块入口（导航/标题等） |
| `Lightbulb` | 心情洞察卡片 |
| `LocalFireDepartment` | 连续打卡 / 热度 / 七日连击 / 月度坚持 / 百日达人 |

**成就徽章图标：**

| AppIcon 枚举名 | 对应成就 code | 成就名称 |
|---------------|-------------|---------|
| `Spa` | FIRST_CHECKIN | 新手入门 |
| `LocalFireDepartment` | STREAK_7 / STREAK_30 / STREAK_100 | 七日连击 / 月度坚持 / 百日达人 |
| `Bolt` | TOTAL_100 / TOTAL_500 | 闪电侠 / 超级坚持 |
| `EventAvailable` | PERFECT_MONTH | 月度全勤 |
| `Verified` | PERFECT_RATE | 百分达标 |
| `Stars` | MULTI_HABIT | 全能选手 |
| `GpsFixed` | GOAL_ACHIEVED | 目标达成 |
| `EmojiEvents` | ANNUAL_KING | 年度王者 |
| `MilitaryTech` | QUARTER_HERO | 季度标兵 |
| `Nightlight` | NIGHT_OWL | 夜猫子 |

#### 5.3.3 图标颜色规则

| 状态 | 颜色 |
|------|------|
| 默认 | `onSurfaceVariant` |
| 激活/选中 | 模板专属色（如存钱用 `LifeSaving`） |
| 禁用 | `onSurfaceVariant` + 0.3f alpha |
| 强调 | `warning()` |

#### 5.3.4 通用操作图标（生活模块复用全局）

| 操作 | 图标枚举 |
|------|---------|
| 新建/添加 | `AppIcon.Add` |
| 编辑 | `AppIcon.Edit` |
| 删除 | `AppIcon.Delete` |
| 归档 | `AppIcon.Archive` |
| 搜索 | `AppIcon.Search` |
| 筛选 | `AppIcon.FilterList` |
| 排序 | `AppIcon.Sort` |
| 关联 | `AppIcon.Link` |
| 分享 | `AppIcon.Share` |
| 更多 | `AppIcon.MoreVert` / `AppIcon.MoreHoriz` |
| 返回 | `AppIcon.ArrowBack` |
| 关闭 | `AppIcon.Close` |
| 确认/完成 | `AppIcon.Check` |
| 展开 | `AppIcon.ExpandMore` |
| 收起 | `AppIcon.ExpandLess` |
| 图片 | `AppIcon.Image` |
| 拍照 | `AppIcon.PhotoCamera` |
| 日期 | `AppIcon.CalendarToday` |
| 金额 | `AppIcon.AttachMoney` |
| 通知/提醒 | `AppIcon.Notifications` |
| 趋势图 | `AppIcon.ShowChart` |
| 饼图 | `AppIcon.PieChart` |

#### 5.3.5 心情图标——唯一使用 Emoji 的场景

心情场景是整套图标系统的唯一例外。原因：Emoji 面孔比线性图标更能传递情绪温度和直觉性。

**使用 Emoji 的场景（仅以下 4 个）：**

| 场景 | Emoji | 尺寸 |
|------|-------|------|
| 心情选择器 | 😄 🙂 😔 😢 😡 | 32dp（紧凑时 24dp） |
| 心情日历格子内 | 😄 🙂 😔 😢 😡 | 16dp |
| 心情趋势图 X 轴标签 | 😄 🙂 😔 😢 😡 | 18dp |
| 日记底部心情标注 | 对应心情 Emoji | 20dp |

**不使用 Emoji 的场景（仍用 AppIcon）：**

| 场景 | 使用图标 |
|------|---------|
| 心情模块导航入口 | `AppIcon.SentimentSatisfied` |
| 心情统计概览标题 | `AppIcon.SentimentSatisfied` |
| 心情记录按钮/FAB | `AppIcon.Add` |
| 心情洞察卡片 | `AppIcon.Lightbulb` |
| 触发因素·工作 | `AppIcon.Work` |
| 触发因素·健康 | `AppIcon.Favorite` |
| 触发因素·家庭 | `AppIcon.FamilyRestroom` |
| 触发因素·财务 | `AppIcon.AccountBalanceWallet` |
| 触发因素·天气 | `AppIcon.Cloud` |
| 触发因素·社交 | `AppIcon.Groups` |
| 触发因素·睡眠 | `AppIcon.Bedtime` |
| 触发因素·运动 | `AppIcon.FitnessCenter` |
| 触发因素·其他 | `AppIcon.MoreHoriz` |

**心情触发因素交互规范：**

| 属性 | 规则 |
|------|------|
| 选择模式 | 多选（可同时选择多个触发因素） |
| 标签样式 | 水平 Chips 排列，`labelMedium`（12sp） |
| 未选中态 | 边框 1dp `outline`，背景透明，文字 `onSurfaceVariant` |
| 选中态 | 边框 1dp `tertiary`，背景 `tertiary` 12% 透明度，文字 `tertiary` |
| 图标 | 左侧 16dp AppIcon（见上方映射表），跟随选中态变色 |
| 数据存储 | 存储 AppIcon 枚举 name 字符串的 JSON 数组，如 `["WORK","EXERCISE","SOCIAL"]` |
| 自定义因素 | 不支持（固定 9 个预设因素 + "其他"） |

---

## 六、组件

### 6.1 ModuleCard

```kotlin
Card(
    shape = MaterialTheme.shapes.large,          // 16dp
    colors = CardDefaults.cardColors(containerColor = tint),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
) {
    Column(Modifier.padding(12.dp), content)
}
```

| 属性 | 规则 |
|------|------|
| 圆角 | large（16dp） |
| 阴影 | 无（0.dp） |
| 边框 | 1dp `outlineVariant` |
| 内边距 | 12dp |
| 背景色 | `colorScheme.surface`（部分卡片使用模块 tint） |

**点击处理：** `.clip(MaterialTheme.shapes.large).clickable(onClick)`，确保 ripple 裁剪到圆角。

### 6.2 BottomSheet

| 属性 | 规则 |
|------|------|
| 实现 | `AppBottomSheet` 封装（`CommonComponents.kt`）→ `ModalBottomSheet` |
| 展开模式 | `skipPartiallyExpanded = true` |
| 标题 | 左对齐，`titleMedium`（16sp），Bold |
| 内容区内边距 | 水平 24dp，底部 32dp |
| 表单字段间距 | 12dp |
| 背景色 | `colorScheme.surface`，`tonalElevation = 0.dp` |
| 圆角 | 顶部 `RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)` |
| 拖拽手柄 | `BottomSheetDefaults.DragHandle()` |
| 遮罩 | 半透明黑色 scrim |

### 6.3 Dialog（AppDialog 封装）

| 属性 | 规则 |
|------|------|
| 实现 | `AppDialog` 封装（`CommonComponents.kt`），内置 `scaleIn`/`scaleOut` 入场动画 |
| 弹窗形状 | `RoundedCornerShape(20.dp)` |
| 最大宽度 | 560dp |
| 标题 | `titleLarge`（18sp），Bold，距下 8dp |
| 正文 | `bodyMedium`（14sp），距下 16dp |
| 按钮 | `TextButton`，`labelLarge`（14sp） |
| 内边距 | 24dp |
| 按钮间距 | 8dp，`Row(Arrangement.End)` 右对齐 |
| 确认按钮 | 右侧 |
| 取消按钮 | 左侧 |
| 危险操作 | 确认按钮使用 `error` 色 |
| 输入适配 | `.imePadding()` |
| 按钮文案 | 遵循用途（"确认"/"取消"/"清除"/"前往授权"/"完成"） |

### 6.4 Snackbar

| 属性 | 规则 |
|------|------|
| 圆角 | small（8dp） |
| 背景色 | `colorScheme.inverseSurface` |
| 单行提示字号 | `bodyMedium`（14sp） |
| 操作按钮字号 | `labelMedium`（12sp），主题色 |
| 默认时长 | 短操作 3 秒，保存/删除 5 秒 |

### 6.5 FAB

> **⚠️ v5.4 规则修订（2026-10-04 二次定稿）：三层色。**
> 颜色按"这层东西属于谁"分三层，互不越界：
>
> | 层级 | 用什么色 | 覆盖范围 |
> |---|---|---|
> | **app 级** | 主题色 `colorScheme.primary`（随主题包切换） | 设置、引导、关于、全局按钮与开关 |
> | **模块级** | **模块身份色**（生活 `ModuleLife #C2185B`、记账 `ModuleBill #A67A00`） | 该模块自己的页面框架：顶栏标题、FAB、链接、进度条、空态 |
> | **内容级** | 分类色（计划蓝 / 时间紫 / 记录绿）或模板身份色 | 分类详情页框架、条目行、模板卡 |
>
> 为什么模块级不跟主题：模块色承担"我在哪个模块"的识别职责（红=生活、琥珀=记账），
> 它是**固定身份**而非主题皮肤；把它换掉会丢掉模块辨识度（v5.3 曾按"动作色跟主题"
> 统一过一版，真机上看生活页失去红色身份，已回退）。
>
> **模块身份色表**（`core/.../theme/Color.kt`）：`ModuleHome` #0891B2（首页/概览）、
> `ModuleItem` #2A6BAB（物品）、`ModuleBill` #A67A00（记账）、`ModuleLife` #C2185B（生活）、
> `ModuleSettings` #607D8B（设置）。使用位置：底部导航项选中态（`BottomNavItem.activeColor`）、
> 模块页面框架、仪表盘该模块的卡片、设置里**归属该模块**的分区标题。
>
> **设置分区色的归属规则**：分区标题色 = 该分区数据的归属。属于某模块的分区用该模块色
> （「记账」→ `ModuleBill`）；跨模块或全局分区用 `ModuleSettings`（数据传输、示例数据、
> 外观、通用、提醒）；**语义色**（存储与清理用 `Amber`、错误/成功等）按语义选，不参与归属判断。
>
> **设置页「多巴胺」装饰色（2026-10-04 定稿，用户裁定「还是彩色好看」）**：
> 设置模块的图标与分区标题改用一组**专用装饰色** `DopamineCoral / DopamineAmber /
> DopamineMint / DopamineSky / DopamineViolet / DopaminePink`（定义在 `theme/Color.kt`）——
> 每处一个稳定色，纯视觉节奏，**不表达归属也不表达状态**。这样既保住活泼观感，
> 又不再出现"设置里冒出生活分类色"的层次错乱。**语义色仍优先**：清除数据/清除缓存用
> `ErrorLight`/`Amber` 表达风险，回收站用 `StatusActive`，这些不受装饰色影响。
>
> **历史（已作废）**：本表更早还写过生活页 FAB 为 `ModuleLife`、物品/账本为
> `AccentOrange`、待办/习惯为 `secondary` —— 与代码不符，勿据此实现。

| 类型 | 尺寸 | 颜色 | 使用页面 |
|------|------|------|---------|
| 标准 `FloatingActionButton` | 56dp | 模块级页面用模块身份色，app 级页面用 `primary` | 记账、物品、生活各二级页 |
| 扩展 `ExtendedFloatingActionButton` | 含文字 | 同上 | 物品、账单、生活（自绘圆角矩形同色） |
| 圆角 | large（16dp） | — | 全部 |
| 位置 | 右下角，距底部 16dp，距右侧 16dp | — | — |
| 阴影 | Material3 默认（约 6dp） | — | — |

#### `[Life]` FAB（生活页）

> **现状（1.5.0 核对，2026-12-15 改版）**：生活页**不用** Material `FloatingActionButton` /
> `ExtendedFloatingActionButton`（它不支持长按），也**不使用 `StaggeredFabMenuItem`**（全仓 0 命中）。
> 实际是**自绘**的圆角矩形「+ 新建」按钮：`Box` + `combinedClickable` + 56dp 高 + `MaterialTheme.shapes.large` +
> `background(ModuleLife)`，内含 24dp `Icons.Filled.Add`、12dp 间距与 `labelLarge Medium` 文案，
> 横 16dp 内边距，与物品 / 账单页 ExtendedFAB 同款；**无交错动画、无 0.3f 遮罩**。

交互：

| 手势 | 行为 |
|------|------|
| 单击 | 打开 `ModalBottomSheet`（`skipPartiallyExpanded = true`）**模板宫格** |
| 长按 | 直达**上次使用**的模板表单（未选过则退化为单击） |

创建面板（`FabSheet`，`LifeScreen.kt`）的实际内容：标题「新建记录」→ **最近使用胶囊行**（≤3 个按上次记录时间排序，全新用户整行隐藏，单击直达表单）→ **搜索框常驻**（不再设 ≥6 个模板的门槛）→ **分类图标 tab**（全部 + 各分类，选中 = 类别 tint 底 + 类别色描边，与首页分类卡身份色同源）→ **三列模板卡网格**（tint 图标容器 + 名称 +「上次记录」短文案；卡片回归 §6.6：1dp 边框、无阴影）。**过滤掉 `isSpecial` 的系统型模板**（如专注），
模板列表来自用户实际拥有的模板，**不是**固定 8 个意图。长按 FAB 直达上次使用模板的手势保留。

> **历史（已作废）**：原稿写「生活页使用 `StaggeredFabMenuItem`，展开动画 `fadeIn` + `slideInVertically`，
> 每项间隔 50ms，背景 0.3f 黑色遮罩」，并给出 8 个固定菜单项（新建待办 / 打卡 / 存一笔 / 记心情 /
> 专注 / 记阅读 / 写日记 / 更多）。该形态是 v4.6 蓝图，**已作废**。

### 6.6 Card

| 属性 | 规则 |
|------|------|
| 圆角 | Dashboard 卡片 extraLarge（24dp），其他 large（16dp） |
| 阴影 | 无（0.dp） |
| 边框 | 1dp `outlineVariant` |
| 内边距 | 16dp |
| 背景色 | `colorScheme.surface` |

#### Dashboard 拖拽排序

- 实现：`Column` + `verticalScroll`（无内部 Scaffold）+ 浮层覆盖 + `positionInWindow()` 全局坐标追踪
- 长按触发：`detectDragGesturesAfterLongPress` + 触觉反馈
- 浮层：缩放 1.04x，阴影 40dp，`zIndex: 200f`
- 原位卡片：`alpha = 0`，`zIndex: 100f`
- 位置公式：`overlayTopPx = cardGlobalY + fingerOffset - boxGlobalY - initialTouchOffset`
- 交换判定：浮层中心越过相邻卡片中心
- 连续跨越依赖：`key(config.type)` 保证手势绑定原卡片
- 防抖动：50ms 节流阀

### 6.7 按钮

| 类型 | 样式 | 圆角 | 高度 |
|------|------|------|------|
| 主操作 | `FilledButton`，`secondary` 色 | medium（12dp） | 48dp |
| 次要操作 | `OutlinedButton`，边框 `secondary` | medium（12dp） | 48dp |
| 文字按钮 | `TextButton`，`secondary` 色 | — | — |
| 危险操作 | `FilledButton`，`error` 色 | medium（12dp） | 48dp |
| 字号 | `labelLarge`（14sp） | — | — |

**例外：** 记账键盘"保存"按钮（84×48dp，圆角 12dp）。

### 6.8 列表项

| 属性 | 规则 |
|------|------|
| 行高 | 单行 56dp，双行 72dp |
| 左侧图标/头像 | 40dp 圆形彩色衬底 + 20dp 图标 |
| 右侧操作图标 | 24dp（ChevronRight 等） |
| 内边距 | 水平 16dp |
| 标题 | `bodyLarge`（16sp） |
| 副标题 | `bodySmall`（12sp），`onSurfaceVariant` |

### 6.9 输入框

| 属性 | 规则 |
|------|------|
| 样式 | `OutlinedTextField`（非填充） |
| 圆角 | medium（12dp） |
| 内边距 | 水平 12dp，垂直 8dp |
| 标签/输入字号 | `bodyMedium`（14sp） |
| 占位文字 | `bodyMedium`，`onSurfaceVariant` |
| 字段间距 | 12dp |

**例外：** 记账页备注输入框 44dp 高，商家入口 36dp 高。

### 6.10 空状态（EmptyState）

| 属性 | 规则 |
|------|------|
| 图标 | 64dp，`onSurfaceVariant` 40% 透明度 |
| 主标题 | `titleMedium`（16sp），Bold，`onSurfaceVariant` |
| 副标题 | `bodyMedium`（14sp），`onSurfaceVariant` 70% 透明度 |
| CTA 按钮 | `GradientButton`（可选），距上 16dp |

#### `[Life]` 空状态差异化文案

每个预设模板有独立的空状态图标和引导文案：

| 模板 | 空状态图标 | 主标题 | 引导文案 |
|------|-----------|--------|---------|
| 存钱计划 | `Savings` | 暂无存钱计划 | 设定一个目标，开始攒钱吧 |
| 购物计划 | `ShoppingCart` | 心愿单是空的 | 添加想买的东西，管理购买计划 |
| 旅行计划 | `Flight` | 暂无旅行计划 | 规划一次旅行，记录美好回忆 |
| 阅读计划 | `MenuBook` | 书架是空的 | 添加想读的书，开始阅读之旅 |
| 学习计划 | `School` | 暂无学习计划 | 添加课程，追踪学习进度 |
| 待办任务 | `EditNote` | 没有待办事项 | 享受轻松时刻，或添加新任务 |
| 倒计时 | `HourglassTop` | 没有倒计时 | 添加一个重要的日子 |
| 正数日 | `TrendingUp` | 暂无正数日 | 记录一个值得纪念的起点 |
| 生日 | `Cake` | 暂无生日记录 | 添加重要的人的生日 |
| 纪念日 | `Favorite` | 暂无纪念日 | 记录那些值得铭记的日子 |
| 打卡记录 | `CheckCircle` | 开始你的第一个习惯 | 选择一个习惯，每天打卡 |
| 心情记录 | `SentimentSatisfied` | 今天还没记录心情 | 记录此刻的感受 |
| 日记 | `AutoStories` | 还没有日记 | 写下今天发生的事 |
| 专注记录 | `Timer` | 暂无专注记录 | 开始一段专注时光 |
| 订阅记录 | `Autorenew` | 暂无订阅记录 | 管理你的订阅服务 |

> **v1.27 移除**：「周报月报」不再是模板（报告归统计页），此表原有的那一行已删除。

### 6.11 Tab

| 属性 | 规则 |
|------|------|
| 选中态 | 下划线 3dp + `primary` 文字 + Bold |
| 未选中态 | 普通字重 + `onSurfaceVariant` |
| Tab 高度 | 40dp |
| 下划线宽度 | 24dp |

`[Life]` 特殊规则：
- 预置分类 Tab 选中色使用对应分类色（`LifePlan` / `LifeTime` / `LifeRecord`）；用户新增的分类使用其自定义色
- 模板内 Tab（如阅读计划的"想读/在读/已读"）选中色使用模板专属色

### 6.12 底部导航栏

`Scaffold.bottomBar` 实现，4 个 Tab：

| Tab | 路由 | 选中色 | 图标大小 |
|-----|------|--------|----------|
| 首页 | `dashboard` | ModuleHome `#0891B2` | 26dp |
| 物品 | `asset` | InfoBlue `#4285F4` | 22dp |
| 账单 | `bill` | AccentOrange `#FF8C42` | 24dp |
| 生活 | `life` | ModuleLife `#C2185B` | 24dp |

#### 尺寸规范

| 属性 | 值 |
|------|-----|
| 内容高度 | 60dp |
| 内部上边距 | 5dp |
| 图标与文字间距 | 2dp |
| 文字样式 | `labelSmall`（10sp） |
| 图标容器 | 26dp Box 居中 |
| 选中态 | filled 图标 + 主题色 |
| 未选中态 | outlined 图标 + `onSurfaceVariant` |
| 对齐 | `CenterVertically` |
| 系统导航栏 | 缓存固定值 `navBarBottomDp`，通过 `Modifier.padding(bottom = ...)` 设置 |
| 入场动画 | **无**（与页面同步出现） |
| 容器 | `Surface` + `background` 色，无阴影 |

#### 架构变更

- 使用 `contentWindowInsets.exclude(WindowInsets.navigationBars)` 防止 Scaffold 双重 inset
- 使用 `WindowInsets.navigationBars.getBottom()` 转换为 Dp 并缓存为固定值，避免双 Scaffold 嵌套时 recomposition 导致的 inset 波动
- 移除了 Dashboard 内部 Scaffold，消除嵌套 Scaffold 的 inset 冲突

#### `[Life]` 生活模块内部导航

当用户处于生活模块内部页面（分类页、模板列表页、详情页等）时，底部导航栏保持全局 4-Tab 结构不变，"生活" Tab 保持选中态。**生活模块内部不替换底部导航栏。**

生活主页（LifeScreen）的内容区域**没有**模块内部二级导航：顶栏（标题 + 统计 / 搜索 / 模板管理三图标）之下是 v10 首屏看板（日期行、周历条、生活管理分类入口、逾期提示条、今日安排、生活事件、最近记录）+ FAB「+ 新建」。点分类入口进入 `LifeCategoryDetail(category)` 二级页。**（v1.40 的「三张分类卡 + 今日看板 + 快捷添加条 + 待办卡」与 v4.6 动态分类入口均已作废，详见 §15.1。）**

### 6.13 TopAppBar

`CompactTopAppBar`，`background` 色。

| 区域 | 规则 |
|------|------|
| 标题 | `displaySmall`（24sp），Bold，`primary` 色 |
| 右侧操作图标 | 按模块色调上色（首页 `primary` / 物品 `InfoBlue` / 账本 `AccentOrange` / 搜索 `primary`） |
| 返回按钮 | 默认 `onSurfaceVariant`（搜索页使用 `primary`） |

**例外：** 搜索页顶栏使用自定义 Surface + Row 布局（非 CompactTopAppBar），搜索框胶囊样式 48dp 高。

### 6.14 CapsuleSwitch（胶囊开关）

| 属性 | 值 |
|------|-----|
| 轨道尺寸 | 46×26dp |
| 滑块尺寸 | 20dp 圆形 |
| 选中色 | `colorScheme.primary`（随主题包，调用方可覆盖） |
| 未选中色 | `surfaceVariant` |

### 6.15 设置页组件

| 组件 | 规则 |
|------|------|
| `SettingsCard` | 设置页所有卡的**唯一容器**：零上下内边距，水平留白由内部元素各自提供（16dp） |
| `SettingRow` | **最小行高 56dp** + **16dp 上下** + 16dp 左右内边距，`clip(medium)` + `clickable` |
| `SettingRowContent` | 标题 `bodyLarge` + 副标题 `bodySmall`，右侧可选值 + ChevronRight |
| `SettingsMenuItem` | 带 40dp 圆形彩色衬底 + 20dp 线性图标，同样 **16dp 上下** + 16dp 左右 |
| `SectionHeader` | `titleSmall`，Bold，`onSurfaceVariant`，距上 8dp |

**行高按标准三档取（2026-11-01 定）：**

列表类行的高度由**行内最高的元素**决定，落到三个标准高度之一：**56dp / 72dp / 88dp**。
我们的排版只会用到前两档：

| 行类型 | 高度 | 构成 |
|------|------|------|
| 纯标题 / 标题 + 控件（开关、值 + 箭头） | **56dp** | 文字 24 + 上下 16×2，取 `heightIn(min = 56.dp)` |
| 标题 + 副标题 | **72dp** | 文字 40 + 上下 16×2 |
| 带 40dp 圆形图标 | **72dp** | 图标 40 + 上下 16×2 |
| 副标题折两行 | **88dp** | 内容自然撑开，不主动使用 |

元素在行内垂直居中（只有 88dp 那档才需要顶部对齐，我们不用）。

> **行高不能用字号算式倒推，但必须给下限。** 真机实测过：行高完全由内容撑开时，
> 同一张卡里会出现「仅标题 46dp / 标题 + 开关 51dp / 标题 + 副标题 62dp」三种高度，看着参差。
> 加 `heightIn(min = 56.dp)` 后单行统一 56dp、双行 72dp，档位清晰。

**卡片与行的分工（2026-11-01 定，机制化）：**

边缘留白**只能由一方负责**。`ModuleCard` 四周各 12dp，`SettingRow` 上下还有 16dp，两者一叠
卡片上边到第一行文字就是 28dp；卡里只有一行时，这两圈空白会显得凭空多出来。

因此：**设置页的卡一律用 `SettingsCard`**（`contentPadding = PaddingValues(horizontal = 0.dp)`，即零内边距）：

```
SettingsCard   → 边缘 16dp（由行/内容自己给），与卡里有几行无关
ModuleCard     → 12dp(卡) + 16dp(行) = 28dp，且随行数变化
```

这样**行数变化不影响卡片边缘**——「应用锁」卡在开关关闭时一行、开启后三行，两种状态边缘一致，
不需要任何条件判断。

卡里的非行内容（按钮、脚注、状态块）**自己带 16dp 水平内边距**，与行对齐；垂直间距按各自语义给。

**分隔线规则：**
- SettingRow 之间：`HorizontalDivider(padding(horizontal = 16.dp))`
- SettingsMenuItem 之间：`HorizontalDivider(padding(vertical = 4.dp))`
- 弹窗选项行之间：`HorizontalDivider(padding(horizontal = 52.dp))`

**页面组装约定（2026-11-01 定）：**
- **箭头 = 进下一层**（选值、选择器、二级页）；**立即执行的动作 = 按钮**——「立即备份」点了就执行、不进下一层，不能做成带箭头的行
- 按钮配色跟页面词汇走：整页淡主色的页面用 FilledTonalButton（primary@12% 底 + primary 文字），不用实心 Button
- 页面结构：摘要 Hero 卡（非可点）+ 分区 SectionHeader + 行式入口；脚注挂卡外（`SettingsSectionFooter`），卡片只装可点行

**选择弹窗规范：**
- 每行：36dp 圆形彩色衬底 + 20dp 图标 + 12dp 间距 + 文字 + RadioButton
- 行高：8dp 上下内边距
- 圆角：medium（12dp）

### 6.16 选择弹窗（Picker Dialog）

| 属性 | 规则 |
|------|------|
| 选项布局 | 36dp 圆形彩色衬底 + 20dp 线性图标 + 12dp 间距 + `bodyLarge` 文字 + RadioButton |
| 行高 | 8dp 上下 + 8dp 左右内边距 |
| 点击行 | `clip(medium)` + `clickable`，确认后关闭弹窗 |
| 分隔线 | `padding(horizontal = 52.dp)`（对齐图标后文字起始位置） |

### 6.17 `[Life]` 生活模块专属组件

#### 6.17.1 列表卡片（生活条目）

复用 ModuleCard 基础规范，扩展如下：

| 属性 | 规则 |
|------|------|
| 最小高度 | 72dp |
| 内边距 | 16dp |
| 圆角 | large（16dp） |
| 卡片间距 | xs（8dp） |
| 左侧彩色条 | 3dp 宽，颜色=模板专属色，圆角 extraSmall（4dp） |
| 状态 Tag | `labelMedium`（12sp），`padding(2.dp, 8.dp)`，圆角 small（8dp），背景=模板色 12% 透明度 |
| showInCard 字段 | 最多展示 3 个 |
| 进度条 | 高度 extraSmall（4dp），圆角 extraSmall（4dp），背景 `surfaceVariant`，填充=模板色 |
| 关联标签 | 最多 2 个，超出显示"+N" |

**左滑操作：** `SwipeToDismissBox`，背景 `errorContainer`。
**长按：** `HapticFeedback.LongPress`，进入多选模式。

**条目数量预警：**

| 阈值 | 行为 |
|------|------|
| 8,000 条 | Snackbar 提示"该模板已有 {count} 条数据，建议归档旧条目" |
| 9,500 条 | 创建时弹窗提醒"即将达到上限（{count}/10,000），建议归档" |
| 10,000 条 | 创建按钮禁用，提示"已达上限，请归档或删除旧条目" |

#### 6.17.2 关联选择器（BottomSheet）

复用 AppBottomSheet 基础规范：

| 属性 | 规则 |
|------|------|
| 标题 | "关联到" |
| 搜索框 | OutlinedTextField，48dp 高 |
| 分组标题 | `titleSmall`，Bold，`onSurfaceVariant`，左侧分类图标 20dp |
| 搜索结果 | 列表项 56dp 行高，左侧图标 + 标题 + 副标题 |
| 已关联项 | Tag 样式展示，可点击移除 |

**关联类型 Tag 展示文案：**

| linkType | 用户可见 Tag 文案 |
|----------|------------------|
| PURCHASED_FROM | 计划购买 |
| BUDGET_FOR | 预算 |
| SAVED_TO | 存入 |
| BELONGS_TO | 来自计划 |
| USED_FOR | 使用 |
| PART_OF | 关联计划 |
| TRIGGERED_BY | 触发 |
| SUBSCRIPTION_BILL | 订阅扣费 |
| WISH_ACHIEVED | 心愿达成 |
| BIRTHDAY_GIFT | 生日礼物 |
| BIRTHDAY_GIFT_ASSET | 礼物物品 |

#### 6.17.3 关联展示组件

在详情页底部展示：

| 属性 | 规则 |
|------|------|
| 分组标题 | `titleSmall`，Bold，左侧图标 + 分类名 + 有效关联数量 |
| 折叠/展开 | 默认折叠，点击展开，动画 200ms `FastOutSlowInEasing` |
| 条目 | 列表项样式，左侧图标 20dp + 标题 `bodyMedium` + 关联类型 Tag |
| 点击 | 跳转到关联实体详情页 |
| 空状态 | "暂无关联" |
| 数量规则 | 只统计有效关联（metadata 不含 `"deleted": true`），超过 99 显示"99+"，0 个时不显示分组标题 |
| 已删除实体 | 关联条目展示"关联的{类型}已删除"提示文字，灰色 `onSurfaceVariant` |

#### 6.17.4 环形进度（存钱计划/学习计划等）

| 属性 | 规则 |
|------|------|
| 尺寸 | 64dp × 64dp（列表卡片内）/ 96dp × 96dp（详情页） |
| 线宽 | 6dp |
| 圆角端点 | `StrokeCap.Round` |
| 背景环 | `surfaceVariant` |
| 填充环 | 模板专属色 |
| 百分比文字 | `headlineMedium`（20sp），Bold，居中 |

#### 6.17.5 热力图（习惯打卡）

| 属性 | 规则 |
|------|------|
| 网格 | 7 行（周一到周日）× N 列（周数，最多 52） |
| 单元格 | 正方形，最小 12dp × 12dp，圆角 extraSmall（4dp） |
| 颜色映射 | `tertiary` 色，透明度 0.08（无数据）到 1.0（达标） |
| 行标签 | `labelSmall`（10sp），`onSurfaceVariant` |
| 列标签 | `labelSmall`（10sp），`onSurfaceVariant`，每月 1 日所在周左侧标注月份名（如"1月""2月"），空间不足时只标注奇数月 |
| 空单元格 | `surfaceVariant`，透明度 0.3 |
| 渲染策略 | 一次性渲染全部单元格（最多 364 个 Composable，无性能问题） |

#### 6.17.6 专注计时器

| 属性 | 规则 |
|------|------|
| 进度环 | 120dp × 120dp，线宽 8dp |
| 时间数字 | `displaySmall`（24sp），Bold，`onSurface` |
| 副标题 | `bodySmall`（12sp），`onSurfaceVariant` |
| 操作按钮 | 标准 FilledButton / OutlinedButton，48dp 高 |
| 预设时长选择 | Chips 水平排列，间距 xxs（4dp） |

#### 6.17.7 成就徽章

| 属性 | 规则 |
|------|------|
| 已解锁 | 图标 32dp，`tertiary` 色，背景 `tertiary` 12% 透明度，圆角 large（16dp） |
| 未解锁 | 图标 32dp，`onSurfaceVariant` 30% 透明度 + grayscale 滤镜，背景 `surfaceVariant`，圆角 large（16dp） |
| 间距 | 网格布局，间距 sm（12dp） |
| 标题 | `bodySmall`（12sp），`onSurfaceVariant` |
| 点击 | 展示 `AppDialog`，包含图标 48dp + 名称 + 描述 + 解锁时间（已解锁）或解锁条件（未解锁） |

#### 6.17.8 日历视图

多个模板支持 CALENDAR 布局（待办、倒计时、生日、纪念日、心情日历）。

| 属性 | 规则 |
|------|------|
| 月份导航 | 左右箭头按钮（`AppIcon.ChevronLeft` / `AppIcon.ChevronRight`）+ 水平滑动手势 |
| 切换动画 | 300ms 水平滑动（左滑下一月，右滑上一月） |
| 月份标题 | `titleMedium`（16sp），Bold，居中 |
| 星期标题 | 7 列，`labelSmall`（10sp），`onSurfaceVariant`，文字：一 二 三 四 五 六 日 |
| 日期格子 | 圆角 small（8dp），padding 6dp，`bodyMedium`（14sp） |
| 今天高亮 | `primary` 色圆形背景（32dp） + 白色文字，Bold |
| 有数据标记 | 日期下方 4dp 圆点，颜色 = 模板专属色 |
| 点击行为 | 底部展开当日条目列表（BottomSheet，200ms 动画） |
| 非当月日期 | `onSurfaceVariant` 40% 透明度 |
| 空格子 | `visibility: invisible` |

**心情日历特殊规则：**
- 日期格子背景色 = 心情专属色 12% 透明度
- 格子内显示 16dp 心情 Emoji（非圆点标记）
- 无心情记录的日期显示普通格子样式

#### 6.17.9 关联展示区布局（详情页底部）

```
详情页底部关联区
├── 默认状态：折叠，仅显示分组标题 + 数量
├── 展开状态：
│   ├── 账本关联（图标 + "账本" + 数量）
│   │   ├── 关联条目 1（20dp 图标 + title + linkType Tag）
│   │   └── 关联条目 2 ...
│   ├── 物品关联（图标 + "物品" + 数量）
│   │   └── ...
│   ├── 生活条目关联（图标 + "生活条目" + 数量）
│   │   └── ...
│   └── "+ 添加关联" 按钮
└── 空状态："暂无关联" + "添加关联" 按钮
```

### 6.18 图片裁剪（所有上传位共用）

物品图片、账单图片、密码本头像、「我的」页头像、首页壁纸五处「选图 → 落盘」都先经过同一个全屏裁剪页
（`ImageCropDialog`，实现见 `core/.../ui/components/ImageCrop*.kt`）。**交互一致，只有比例与输出不同**。

**交互（与主流相册同形态：选区定在屏幕中部，图片在下面动）**

| 操作 | 行为 |
|---|---|
| 单指拖动图片 | 平移图片；**停在 1x 也能拖**（整图可见 ≠ 不能动），拖动全程实时夹取，图片始终盖住选区 |
| 双指缩放图片 | 1x（整张图可见）～ 6x，**以双指中心为锚**（手指下的内容不跑）；缩回 1x 时图片重新居中，**选框保持不动**（框是固定的，且恒不超过图片范围） |
| 双击图片 | 1x ↔ 2.5x 切换，以点击处内容为锚点放大/还原（再双击回 1x，同样只把图片归中、框不动） |
| 拖动四角（56dp 热区） | 缩放选区：**选框恒居中**，手指位移对称映射（移 dx 宽变 2dx，被拖的那条边正好跟手）；锁比例等比、自由比例宽高独立 |
| 顶栏「旋转」 | 位图顺时针 90°，可连点四次回到原方向；**方向会带进最终产物**（裁剪与「用原图」都按旋转后的方向落盘）；旋转后缩放级别保留、图片重新居中；选框超出新方向可用范围时同比例收进 |
| 顶栏「重置」 | 选区回初始、图片回 1x 居中、**方向复原** |
| 底部比例胶囊（**仅自由比例场景**） | 可选「自由比例 / 1:1 / 4:3 / 3:4 / 16:9 / 9:16」；切换后选区按新比例取**图片内最大内接矩形并居中**，同时回到 1x |
| 顶栏「取消」/ 系统返回 | 直接返回上一页，**不产生任何文件** |
| 「使用这张」 | 按选区在**原图**上的位置裁切 → 缩放到目标尺寸 → JPEG 88 落盘，回传路径 |
| 「用原图」 | 仅自由比例场景出现：未旋转时原样拷贝字节（不重编码、不缩放、保留扩展名）；转过方向则按原始分辨率重解 → 旋转 → 落盘（仍不裁剪、不缩小） |

**开不开放比例由场景决定**

- 头像 / 物品首图 / 壁纸：比例是产品规格（圆形头像不该出现 16:9），底部只显示静态标签，不给改。
- 账单附件 / 物品附加图：本来就自由，给一排常见比例省得手动拖；选「自由比例」则不锁定。

**选图入口与遮罩形状**

- 五处「选图」统一走系统照片选择器（`PickVisualMedia` ImageOnly：Android 13+ 原生最近照片网格，
  旧系统自动回退文档选择器），与生活模块一致；小组件背景图例外——它需要 `takePersistableUriPermission`
  跨重启读图，照片选择器的 URI 做不到，保持 `OpenDocument`。
- **拍照入口**（物品图/账单附件网格标题行的相机按钮）：`TakePicture` 让系统相机把 JPEG 写进
  `cache/camera/`（FileProvider camera 根），拍完直接进裁剪页；拍摄件是一次性的，裁剪结束
  （确认/取消）即删，相机画面期间旋转/进程重建靠 saveable 路径接住结果。小票/物品常常就在
  眼前，不必先经相册中转。
- 遮罩形状（`CropMaskShape`）跟随**最终显示形态**：头像（密码本 /「我的」）输出后按圆形显示 →
  裁剪页挖圆洞、不画三分线，方形边界淡化保留（四角手柄仍在方框角上）；其余场景矩形 + 三分线。
  只影响预览绘制，裁切数学不变（仍是方形选区）。

**顶栏版式**：标题相对**整条顶栏**居中（`Box` + `align(Center)`）。不能用 `Row.weight` 分剩余空间居中——右侧有两个动作（旋转 + 重置）、左侧只有一个，那样会整体偏左。

**为什么不做「拖选框」**

- 选框贴边时四角手柄会落进系统返回手势热区，拖动会被系统抢走（真机实测被吃掉过）；
- 精修小目标（票面数字、合影里的某张脸）必须能把图放大了再框。

**边界**

- 选区可活动范围四周留 24dp：手柄永远够不到屏幕边缘。
- 选区最小边 64dp（且不超过可活动范围的 20%）；锁比例时宽高同时满足。
- 夹取规则：图片平移/缩放全程实时钳位，图片始终盖住选区、不露白边；**选框尺寸恒不超过「图片 1x 适配矩形 ∩ 可用区域」内该比例的最大矩形**——旋转、换比例或容器变化让上限变小时，选框同比例收进新上限（`clampFrameSizeInside`），裁切永不会取到图外像素；拖角把选框撑大或几何入参变化后，图片平移按新选框**重新夹取**（先前贴边停放的图片不会在框里露出一圈图外背景）。
- **并发指针口径**：四角手柄**按下即认领指针**（consume down）——图片层的整体手势遇到任何已消费 change 会整事件退出，这个指针从此只归手柄。否则慢速拖角时预滑距阶段的移动会先漏给图片层被抢成平移，框会「跑出去」（真机实测）。
- **手势层只读状态、不读组合期捕获值**：检测器闭包（`pointerInput` 只创建一次）可能停留在旧组合，`fit` 走 `rememberUpdatedState`、选框尺寸由状态现算（`currentFrame()`）；`frameSize` 的 remember **不带 key**（key 变化会重建 State 对象，检测器握着旧对象会造成 UI/手势两边状态分裂）。

**比例与输出**

| 场景 | 比例 | 裁剪是否可选 | 输出 | 落地位置 |
|---|---|---|---|---|
| 物品首图（卡片缩略图） | 1:1 锁定 | 必须裁 | 1024×1024 | `files/images/asset_*.jpg` |
| 物品附加图（非首图） | 自由 | **可选**，默认「用原图」 | 裁剪 → 长边 ≤1600；原图 → 原样拷贝 | `files/images/asset_*.jpg` |
| 账单附件 | 自由 | **可选**，默认「用原图」 | 同上 | `files/images/bill_*.jpg` |
| 密码本头像 | 1:1 锁定 | 必须裁 | 512×512 | `files/vault_avatars/avatar_*.jpg` |
| 「我的」页头像 | 1:1 锁定 | 必须裁 | 512×512 | `files/avatars/profile_avatar_*.jpg` |
| 首页壁纸 | 9:16 锁定 | 必须裁 | 1080×1920 | `files/wallpaper_custom.jpg`（固定覆盖） |

- 解码统一先按 2048 长边降采样并应用 EXIF 方向（拍照图不校正会躺倒）。
- **落盘时按选区占比重解码**：显示图只有 2048，裁小区域再放大会虚；确认时按「输出尺寸 ÷ 选区占比」重解一次（上限 4096），拿原生像素。
- **旋转必须与重解码对齐**：重解码拿到的是未旋转原图，而选区坐标是相对已旋转的显示图算的；落盘前要把原图补转到同一方向（`rotateBitmapQuarter(decoded, turns)`），否则裁到错误区域、输出还是原方向。
- 源图带透明通道且非固定文件名 → 输出 PNG（头像/图标裁成 JPEG 会把透明区变黑底）。
- 「用原图」遇到 HEIC/HEIF → 转 JPEG（Android 8.0/8.1 不解 HEIF）。
- 界面底部显示比例标签：锁比例「1:1 / 9:16」，自由比例显示「自由比例」。
- 小票用自由比例：强行方正会裁掉票面内容；其余定框展示位一律锁比例，保证不同来图在卡片里观感一致。

**取消与重选**

- 取消只关页面，不改原图、不删已有文件。
- 确认前可反复「重置」重来；确认后不留原图，要换图重新从相册选或拍照（避免存储翻倍，也不二次裁切损画质）。
- 「已确认但页面未保存」的临时文件由各页面既有清理逻辑处理（如账单表单的 `pendingNewFiles`、密码本编辑页的 `DisposableEffect`）。

---

### 6.19 预算（v21 起为「长期模板」）

预算不是「一个月一行」，而是**一条长期生效的规则**。一条预算 = 周期 × 范围：

| 维度 | 取值 | 说明 |
|---|---|---|
| 周期 `period` | 周 / 月 / 年 | 周与全 App 口径一致：周一起始的自然周；月/年为自然月/自然年 |
| 范围 `scope` | 全账本 / 指定账本 / 指定分类 | 分类预算跨账本合计；账本预算只算该账本 |

同一维度组合最多一条（重复设置走「先查再改」，原地更新，不新建）。
金额一律**分**，与账单同口径。

**周期窗口**由 `BudgetCalculator.windowOf` 统一计算；「已用」= 窗口内支出，
按「账本 × 分类」一次聚合后按口径切分（`BudgetCalculator.spentOf`）：

- 全账本 = 全部行求和；账本 = 按 `accountBookId` 过滤；分类 = 按 `category` 过滤（跨账本）。
- 演示模式只统计示例账本的账单（真实账本支出在生成中不可见，绝不能算进示例预算）。

**进度与提醒**

- 每条预算自带提醒阈值（50%–100%，默认 80%），进度条颜色与提醒都读同一个值——
  v20 之前首页预警硬编码 80% 的问题就此消掉。
- 进度排序：超支 > 达阈值 > 正常，同级按比例降序。首页预警卡取**第一条**，
  全部正常时自动隐藏。
- 通知：达到阈值（1）与超支（2）各提醒一次，**每条预算每一期每一级只提醒一次**
  （键 = `预算id:本期开始`，值 = 已提醒到的严重度）；进入新一期自然重新提醒。
  即时检查挂在「保存账单之后」，每日 Worker 兜底（与记账提醒 Worker 分开，互不影响）。
- 开关分层：设置 → 记账里的「预算提醒」管**首页预警卡**；「预算通知」管**系统通知**。

**界面（预算页）**

- 顶部周期胶囊：本周 / 本月 / 本年。
- 总预算卡：进度、已用/总额、剩余或超支；未设置时显示「尚未设置本期预算」。
- 分类预算 / 账本预算分区：每行一条进度，点击编辑；右上「添加」选择分类或账本。
- 编辑弹窗：金额、提醒阈值滑杆、是否通知、删除（仅编辑态）。
- 空状态：分区标题下显示「还没有分类预算 / 账本预算」，不隐藏分区本身。

**数据与迁移**

- `budgets` 表（DB v21）：`period` / `scope` / `bookId` / `category` / `totalBudget` /
  `reminderThreshold` / `reminderEnabled` / 时间戳 / `demoOrigin`。
- v20 → v21 重建表：旧「按月」行折成 `MONTH/TOTAL`，真实与演示口径**各留最近一条**。
- 交换包：新增 period/scope/bookId/category/reminderEnabled 列；导入兼容旧包
  （只有 `yearMonth` 的按 MONTH/TOTAL 处理），判重键改为维度组合。
- 小组件：全部账本视图用「月/全账本」预算；选中具体账本时用该账本的月度预算
  （没有则隐藏），不再拿全账本预算去除单账本支出。

---

## 七、页面过渡与动画

### 7.1 页面切换

| 场景 | 动画 | 参数 |
|------|------|------|
| Tab 切换 | fade 淡入淡出 | `tween(200)` |
| Push 进入子页面 | fade 淡入 | `tween(200)` |
| Pop 返回 | fade 淡出 | `tween(200)` |

> 所有页面切换统一使用 fade，无滑动方向。

### 7.2 微交互

| 场景 | 时长 | 缓动 |
|------|------|------|
| 折叠/展开 | 200ms | `FastOutSlowInEasing` |
| 进度条动画 | 800ms | Linear |
| 卡片入场 | 300ms slideUp(20dp) + fadeIn，每项 50ms 交错 | `FastOutSlowInEasing` |
| 记账金额跳动 | 300ms | scale 1.0→1.1→1.0 |
| 错误抖动 | 200ms | `FastOutSlowInEasing` |
| 预算提示行展开 | 200ms | `animateContentSize()` |
| 拖拽浮层缩放 | 逐帧 | `graphicsLayer { scaleX/Y = 1.04f }` |
| FAB 菜单展开 | fadeIn + slideInVertically | 每项延迟 50ms |

`[Life]` 生活模块补充：

| 场景 | 时长 | 缓动 |
|------|------|------|
| 存钱进度环动画 | 800ms | `FastOutSlowInEasing` |
| 热力图单元格入场 | 600ms fadeIn，每格 20ms 交错 | Linear |
| 成就解锁动画 | 500ms scale(0→1) + fadeIn | OvershootInterpolator |
| 倒计时数字变化 | 200ms | `FastOutSlowInEasing` |
| 关联区域折叠/展开 | 200ms | `animateContentSize()` |
| 模板创建向导步骤切换 | 300ms fade | `FastOutSlowInEasing` |
| 日历月份切换 | 300ms 水平滑动 | `FastOutSlowInEasing` |
| 日历当日条目展开 | 200ms | `animateContentSize()` |

### 7.3 手势

| 手势 | 实现 | 反馈 |
|------|------|------|
| 左滑删除 | `SwipeToDismissBox` | 背景 `errorContainer` |
| 长按 | `HapticFeedback.LongPress` | 触觉反馈 |
| 长按拖拽换位 | `detectDragGesturesAfterLongPress` | 跟随手指无延迟 |
| 点击防抖 | 300ms | — |
| 返回确认 | 表单有未保存数据时弹出 Dialog | — |
| 日历左右滑动 | `detectHorizontalDragGestures` | 切换月份 |

---

## 八、权限请求

按 `app/src/main/AndroidManifest.xml` 现状（1.5.0）：未申请相机、存储与位置权限——选图走系统 Photo Picker / SAF，图片裁剪本地完成；应用内不申请 `ACCESS_FINE_LOCATION`（生活模块无自动定位，`location` 字段为文本）。

| 权限 | 用途 | 触发时机 / UI 流程 |
|------|------|--------------------|
| `INTERNET`、`ACCESS_NETWORK_STATE` | 汇率更新（ExchangeRate-API）与 GitHub 版本检查 / 下载 | 仅在用户于「币种与汇率 / 检查更新」发起联网操作时使用；汇率更新可在设置切换为手动维护，应用无云同步、无账号体系 |
| `REQUEST_INSTALL_PACKAGES` | 应用内下载新版本后拉起系统安装器 | 用户确认下载并点击安装时触发 |
| `READ_CALENDAR`、`WRITE_CALENDAR` | 生日 / 纪念日同步到系统日历 | 打开「同步到系统日历」开关 → 说明弹窗 → 系统权限弹窗 → 授权后写入 |
| `POST_NOTIFICATIONS` | 记账提醒、预算提醒、订阅 / 待办通知（Android 13+ 运行时权限） | 首次开启通知类开关时请求 |
| `SCHEDULE_EXACT_ALARM` | 定时提醒准点触发 | 系统设置页按需引导 |
| `RECEIVE_BOOT_COMPLETED` | 重启后恢复提醒调度 | 无常驻弹窗 |

> **说明：** `[Vault]` 无独立联网权限用途，密码本数据仅保存在本机（含独立加密库）；1.5.0 起已移除截图识别记账（OCR）及 PaddleOCR / ONNX Runtime / OpenCV 原生库，应用不再包含离线 OCR 引擎。

---

## 九、日期/数字格式化

通过 `DateUtils` / `CurrencyUtils` 统一调用。

- 货币符号与数字间无空格：`¥1,234`
- 数字与中文间无空格：`3天` 非 `3 天`
- 日期格式：`yyyy-MM-dd HH:mm`
- 紧凑格式：`MM/dd`

`[Life]` 补充——倒计时/正数日展示规则：

| 场景 | 展示格式 | 示例 |
|------|---------|------|
| COUNTDOWN 剩余 > 0 | "还剩 N 天" | 还剩 27 天 |
| COUNTDOWN 剩余 = 0 | "今天" | 今天 |
| COUNTDOWN 剩余 < 0 | "已过 N 天" | 已过 3 天 |
| TIMER 已过天数 | "已 N 天" | 已 365 天 |
| 日期差计算 | 使用 `java.time.LocalDate` 计算日历天数差，避免时区和夏令时问题 | — |
| 同一天判定 | 两个日期在用户本地时区的 `LocalDate` 相等即为同一天 | — |

`[Life]` 补充——金额字段存储与展示：

| 环节 | 格式 | 说明 |
|------|------|------|
| 用户输入 | `KeyboardType.Decimal` 系统数字键盘（复用记账页金额输入方案） | 统一输入体验 |
| 存储 | Long 类型，以**分**为单位 | ¥599.00 → 59900 |
| 展示 | `CurrencyUtils` 格式化为 ¥X.XX | 千分位 + 两位小数 |
| 统计聚合 | Long 类型直接求和 | 结果再格式化展示 |

---

## 十、文案规范

| 规则 | 示例 |
|------|------|
| 语调 | 友好、简洁、直接 |
| 人称 | 不用"您"，直接说事 |
| 删除确认 | "确认删除？此操作不可撤销" |
| 清除数据确认 | "确定要清除${label}吗？此操作不可恢复！" |
| 缓存清除确认 | "确定要清除图片缓存和临时文件吗？不会影响你的个人数据。" |
| 按钮文案 | 遵循用途（"确认"/"取消"/"清除"/"前往授权"/"完成"/"恢复"/"删除"） |
| 备注占位 | "点击输入备注...（可选）" |
| 商家占位 | "商家名称（可选）" |
| 加载中 | "加载中..." |
| 空状态 | "暂无备份" / "还没有生活瞬间" / "今天还没记录" 等具体文案 |
| 密码本术语 | 一律「密码」，不用「主密码」；生物识别文案只提指纹 |

`[Life]` 生活模块补充：

| 场景 | 文案 |
|------|------|
| 存钱达成 | "恭喜达成心愿！是否创建对应物品？" |
| 购物查重 | "你已拥有同类物品「${name}」（购于 ${date}，${price}）" |
| 记账匹配购物计划 | "这笔消费和你的「购物计划·${name}」匹配，是否标记为已购？" |
| 生日提醒礼物历史 | "去年你送了 ${gift}（${price}），今年预算多少？" |
| 订阅扣费提醒 | "${name} 订阅今日扣费 ${price}" |
| 模板删除确认 | "该模板下有 ${count} 条数据，删除后数据将归档，你可以在回收站中恢复。" |
| 预算结余建议 | "本月预算省了 ${amount}，要转入心愿单吗？" |
| 成就解锁 | "🎉 成就解锁：${name}！${description}" |
| 自定义模板字段上限 | "最多添加 20 个自定义字段" |
| 正数日里程碑 | "🎉 你的「${title}」已经坚持了 ${days} 天！" |
| 条目数量预警 | "该模板已有 ${count} 条数据，建议归档旧条目" |
| 条目数量上限 | "已达上限（10,000 条），请归档或删除旧条目" |
| 关联实体已删除 | "关联的${type}已删除" |

---

## 十一、图表

| 类型 | 场景 | 颜色 |
|------|------|------|
| 折线图 | 净资产、收支趋势 | 单系列 `primary` |
| 柱状图 | 分类对比、年度总览 | 双系列 `error`+`tertiary` |
| 环形图 | 分类占比 | 多系列按顺序取色 |
| 热力图 | 习惯打卡密度 | `tertiary` 透明度渐变 |

`[Life]` 生活模块补充：

| 类型 | 场景 | 颜色 |
|------|------|------|
| 柱状图 | 心情月度分布 | 5 级心情色（HAPPY/NORMAL/UPSET/SAD/ANGRY） |
| 柱状图 | 习惯完成率趋势 | 模板专属色 |
| 折线图 | 专注时长趋势 | `lifeFocusColor()` |
| 环形图 | 阅读分类占比 | 多系列按顺序取色 |
| 条形图 | 订阅月度支出 | `lifeSubscriptionColor()` |
| 条形图 | 心情触发因素频率 | `onSurfaceVariant` |
| 双轴折线图 | 心情 vs 消费趋势 | 左轴心情色、右轴 `ExpenseRed` |

---

## 十二、记账页面

专用布局，不受以上组件规则覆盖：

| 元素 | 尺寸 |
|------|------|
| 备注输入框 | 44dp 高 |
| 商家入口 | 36dp 高（展开后） |
| 保存按钮 | 84×48dp，圆角 12dp |
| 金额输入 | `KeyboardType.Decimal`（系统数字键盘） |

`[Life]` 生活模块中的金额输入：

| 场景 | 输入方案 |
|------|---------|
| 存钱记录存入金额 | 复用记账页金额输入方案（`KeyboardType.Decimal` 系统数字键盘 + `CurrencyUtils` 格式化） |
| 购物计划参考价格 | 同上 |
| 订阅记录扣费金额 | 同上 |

> **说明：** "复用记账键盘"指的是复用记账页的金额输入方式（`KeyboardType.Decimal` 系统数字键盘 + 格式化逻辑），不是复用某个自定义键盘组件代码。

**1.5.0 记一笔改版要点（2026-12-19 对齐）：**

- 顶部为「支出 / 收入 / 转账」三段切换；金额区与账户卡合并为一张卡（金额 + 币种选择 + 账户卡，卡面按账户品牌色，转账时左右两张账户卡并带余额摘要）。
- 内置计算器（顶部结果 / 底部键盘，支持 `+ - × ÷` 与百分比），金额输入不再依赖系统键盘。
- 转账支持手续费；跨币种转账按汇率折算并显示两侧金额。
- 账户选择改为底部弹层（堆叠卡 / 列表两种视图，可按分组筛选），选中即回到表单；分类、日期时间、更多信息（商家 / 地点 / 备注 / 图片等）分区排布，图片入口复用统一裁剪页（§6.18）。
- 底部固定主色「保存」按钮（全宽、随主题包主色），表单视觉组件由 FormKit 统一提供。

---

## 十三、编码约定

### 13.1 禁止事项

```kotlin
// ❌ 硬编码颜色
private val MyColor = Color(0xFF...)

// ❌ 绕过主题形状
shape = RoundedCornerShape(16.dp)

// ❌ 硬编码白色背景
containerColor = Color.White

// ❌ 直接格式化日期
SimpleDateFormat("yyyy-MM-dd")

// ❌ 直接拼接货币
"¥${amount}"

// ❌ 混用按钮文案
"确定" / "OK" / "好的"  // 统一用"确认"

// ❌ 硬编码间距
.padding(15.dp)  // 使用 4dp 网格

// ❌ clickable 前缺 clip（ripple 溢出）
.clickable(onClick)  // 改为 .clip(shapes.medium).clickable(onClick)

// ❌ LazyColumn items() 缺 key
items(list)  // 改为 items(list, key = { it.id })

// ❌ 粉彩卡用渐变（指标卡 / 总览卡 / 入口卡）
Brush.verticalGradient(...)  // 改为平涂：lerp(accent, surface, 0.90f)
// 说明：渐变并排多卡时会出现「每卡一条斜向色带」的噪声，且与扁平卡片语言不一致。
// 例外：交易流水/钱包一类的「卡面装饰」渐变（饱和色 + 白字）是另一种语言，不在此列。
```

### 13.2 颜色引用

```kotlin
MaterialTheme.colorScheme.primary          // 品牌主色（主题包，默认 cyan #0891B2）
MaterialTheme.colorScheme.secondary        // AccentOrange
MaterialTheme.colorScheme.tertiary         // Success/完成态
MaterialTheme.colorScheme.error            // 错误/删除
MaterialTheme.colorScheme.background       // 页面背景
MaterialTheme.colorScheme.surface          // 卡片背景
MaterialTheme.colorScheme.onSurface        // 主要文字
MaterialTheme.colorScheme.onSurfaceVariant // 次要文字
MaterialTheme.colorScheme.outline          // 边框
MaterialTheme.colorScheme.warning()        // 警告色
LocalSwitchColor.current                   // 开关选中色
```

### 13.3 `[Life]` 生活模块颜色引用

```kotlin
// 预置分类色（val 属性，非 composable）
LifePlan = Color(0xFF2B6FE0)       // 预置分类「计划」（亮蓝）
LifeTime = Color(0xFF9A4FD0)       // 预置分类「时间」（亮紫偏品红）
LifeRecord = Color(0xFF1FA870)     // 预置分类「记录」（亮绿）

// ⚠️ 本段已过时，勿据此实现。身份色唯一真源：
//   代码：core/src/main/java/com/palmnote/ui/theme/Color.kt 的 LifeTemplateIdentityHex
// LifeSaving / LifeShopping / … 等 val 一律由 identity("<icon key>") 从该表派生，
// 不再各写一份字面量（这正是「身份色只存一份」的设计要求，已实施）。
// 原段 15 项里有 11 项与真源不同，且把「旅行/购物」「学习/日记」等写成了同色。

// 心情色（val 属性）
LifeMoodHappy = Color(0xFFFFCA28)   // 开心
LifeMoodNormal = Color(0xFF78909C)  // 平静
LifeMoodUpset = Color(0xFF5C6BC0)   // 心烦
LifeMoodSad = Color(0xFFEF5350)     // 难过
LifeMoodAngry = Color(0xFFE53935)   // 生气
```

---

## 十四、数据备份

| 属性 | 规则 |
|------|------|
| 备份目标 | 本机私有目录 / 用户自选文件夹（SAF）/ 自动快照，三处只决定文件放哪 |
| 备份格式 | ZIP 打包（DB + DataStore + 图片），**三种备份格式完全相同**，任何一份都能恢复 |
| 文件名 | 自动备份 `palmnote_auto_{timestamp}.palmnote`（旧版 `palmnote_backup_*` 同按轮转清理） |
| 便携密钥 | `db_key.txt` 无条件随包写入——换机/重装/任何设备可直接恢复；可选备份密码，设置后整包加密（PNB2） |
| 轮转 | 自动备份保留份数 3/7/15/30（默认 7）；恢复前快照独立保留 3 份，不与自动备份抢名额；文件夹侧只清理自动备份，按文件名内嵌时间戳排序删旧 |
| 恢复方式 | 文件列表中选择 → 确认弹窗 → 关闭 Room → 解压覆盖 → 强制重开 Room |
| 存储权限 | 无需额外权限（使用 `getExternalFilesDir`） |

`[Life]` 生活模块备份扩展：

**新增备份表：** life_templates、life_items、cross_links、achievements、focus_records

**恢复规则：**

| 表 | 恢复策略 |
|-----|---------|
| life_templates | 按 `name + category` 去重，已存在则跳过 |
| life_items | 按 `templateId` 匹配恢复后 template 的新 ID 重新映射 |
| cross_links | 按 `targetType` 区分处理：BILL/ASSET 类型直接插入不修改 ID；ITEM 类型按 `createdAt` 匹配恢复后的 LifeItem 重新映射 ID |
| achievements | 按 `code` 去重，已存在则跳过 |
| focus_records | 直接插入 |

**图片处理：**

| 操作 | 图片处理策略 |
|------|------------|
| 备份 | `filesDir/images/life/` 下所有图片纳入 ZIP 打包 |
| 恢复 | 图片解压到 `filesDir/images/life/`，路径中的 `{itemId}` 按新 ID 重建目录结构 |
| 归档 | 图片保留不删除 |
| 物理删除条目 | 同步删除 `filesDir/images/life/{itemId}/` 整个目录 |

**图片存储约束：**

| 约束 | 值 |
|------|-----|
| 存储路径 | `filesDir/images/life/{itemId}/{filename}` |
| 压缩方式 | `BitmapFactory.Options.inSampleSize` 初步降采样 + `Bitmap.compress(JPEG, quality=85)` |
| 尺寸限制 | 长边最大 1080px（按比例缩放短边） |
| EXIF 处理 | 保留旋转信息，移除 GPS 坐标（隐私保护，除非用户明确开启日记位置记录） |
| 压缩线程 | 异步执行在 IO 线程 |
| 单条目上限 | `config.maxImages`，默认 9 张 |

---

## 十五、`[Life]` 生活模块导航结构

### 15.1 生活主页（LifeScreen）

> **2026-12-19 对齐 1.5.0：生活首页为 v10 首屏看板**（2026-11-20 定稿，实现见 `LifeHomeBoard.kt`；`LifeScreen.kt` 只保留壳层：顶栏 / 搜索态 / 创建面板 / 月历浮层）。
> 下方「现状」树按代码与真机截图核对；v1.40 与 v4.6 的首页蓝图均已作废，保留在文末历史区。

**现状（1.5.0 / v10 看板）**

```
LifeScreen（壳层：LifeScreen.kt）
├── LifeTopBar：标题「生活」+ 右侧三图标（统计 / 搜索 / 模板管理）
├── LifeHomeBoard（首屏看板：LifeHomeBoard.kt）
│   ├── 日期行：选中日期 + 「今天」徽标，点击打开月历浮层 DatePickerSheet（本月 / 近三月 / 今年 / 自定义）
│   ├── 周历条（WeekStripRow）：周切换 + 每日圆点标记（calendarDayMap）
│   ├── 生活管理：计划 / 时间 / 记录 三张分类入口（计数走真实 category）
│   ├── 逾期提示条：有逾期时显示，点「立即处理」进 LifeFullList(OVERDUE)
│   ├── 今日安排：选中日条目时间序列表（可就地勾选完成），「查看全部」进 LifeFullList(AGENDA)
│   ├── 生活事件：生日 / 纪念日倒计时卡片
│   └── 最近记录：最近更新的条目，「查看全部」进完整列表
├── 搜索态：LifeSearchContent（顶栏切换，可搜条目正文 snippet）
├── 创建面板：FabSheet（模板宫格 + 分类筛选 + 上次记录读数）
└── FAB「+ 新建」圆角矩形（56dp、ModuleLife 底、加号 + 文字，与物品 / 账单页同款）：
    ├── 单击 → FabSheet 模板选择
    └── 长按 → 直达上次使用的模板表单（未选过则退化为单击）
```

- 日期上下文统一：日期行 / 周历条 / 今日安排 / 逾期共用同一 `selectedDate`（持久化）；月历浮层确认后才生效。
- 分类仍为硬编码三分类（`计划` / `时间` / `记录`），**没有** `life_categories` 表；点分类入口进入 `LifeCategoryDetail(category)`。
- 数据仍由 `LifeCalendarViewModel` 派生（`boardRows` / `scheduledItems` / `calendarDayMap` / `overdueItems` 等），演示感知互斥；搜索不再常驻，点顶栏搜索图标进入。
- 1.5.0 同步加入：生日粉色主题、目标管理（目标列表 / 新建编辑）、字段库 8 项常用预设等。
- ⚠️ 1.5.0 发布说明标注生活页功能尚未完成、暂不可正常使用；状态以发布说明为准。

#### `[Life]` 分类详情页（CategoryDetailScreen，2026-10-04 重设计）

- **两层颜色**：页面框架（顶栏标题 / 头部卡 tint / FAB / 加载与空态）用**分类身份色**（计划蓝 `LifePlan` / 时间紫 `LifeTime` / 记录绿 `LifeRecord`，自定义分类退回 `ModuleLife`）；条目行图标容器用**模板身份色**（`identityColor(tpl.color)` 的 tint 语言）——首页入口卡 → 详情页 → 条目，颜色链路连续。
- **头部统计 badge 组**：`N 条` / `今日到期 N` / `逾期 N`（error 色，仅 >0 显示）/ `本周 +N`，全部由 `firstActionEpoch` 现算（与排序口径一致，不改 DB）。
- **行内 meta 徽标**：`已逾期 N 天`（error）/ `今天 HH:mm`（身份色 tint）/ `MM-dd` / `每年` / 清单 `n/m`——把排序语义（actionBucket）视觉化；条目行不再重复模板描述。
- **已完成**：灰 + 删除线沉底；分区已完成 ≥3 自动折叠成「已完成 N」行（可展开）。
- **交互**：分区标题点击折叠/展开该模板；**长按条目 = 快捷操作**（完成 ⇄ 未完成 / 推迟到今天 / 删除，AppBottomSheet；年度重复不参与推迟，与看板守卫一致）；空态补「去模板库创建」按钮。
- **卡片**：全部回归 §6.6（surface + 1dp `outlineVariant` 边框、无阴影）；分类 DB 值经 `categoryLabel` 本地化展示（原实现直接显示中文 DB 值，英文界面漏翻）。

**历史（已作废，保留备查）**

```
LifeScreen（动态 Section 渲染）  ← v4.6 蓝图，未实施
├── TopAppBar：标题 "生活"，primary 色，右侧搜索图标
├── 问候区：日期 + 问候语 + 心情快捷入口（AppIcon.SentimentSatisfied）
├── 概览区：3 个数据卡片（待办数 / 习惯完成率 / 今日专注时长）
├── 通知区：订阅提醒 / 生日提醒 / 预算结余提醒
├── 动态分类区：遍历所有 LifeCategory，每个渲染一个可折叠 LifeSection
└── FAB：展开式 8 个菜单项
```

> **原分类区渲染规则（作废）：** LifeScreen 从 `life_categories` 表读取全部分类，按 `sortOrder` 排序遍历渲染；卡片样式由模板 `layoutType` 决定（PROGRESS→PlanCard, DATE_COUNT→TimeCard, TIMELINE→TimelineCard, STATS→StatsCard），不再依赖分类名称硬编码。**该表与机制均未实现。**

### 15.2 路由定义

`[Life]` 模块内嵌 NavHost，使用类型安全路由（`app/src/main/java/com/palmnote/ui/life/LifeRoute.kt`，`@Serializable`）。
**以下为 1.5.0 实际存在的 10 个目的地**（路由类名**不带** `Route` 后缀）：

```kotlin
@Serializable data object LifeHome                                    // 生活主页
@Serializable data class LifeDetail(val itemId: Long)                 // 条目详情
@Serializable data object LifeStats                                   // 统计页
@Serializable data object LifeMonthlyReview                           // 月度 / 年度回顾
@Serializable data class LifeCategoryDetail(val category: String)     // 分类详情（计划 / 时间 / 记录）
@Serializable data class LifeFullList(val mode: String, val dateEpochDay: Long? = null) // 逾期 / 今日安排 / 待安排共用一页
@Serializable data object LifeTemplateManage                          // 模板管理
@Serializable data class LifeTemplateEdit(val templateId: Long = 0L)  // 模板编辑器（0 = 新建）
@Serializable data object LifeFieldLibrary                            // 字段库全屏页
@Serializable data class LifeCreateRecord(val templateId: Long = 0L, val itemId: Long = 0L) // 记录填写（itemId > 0 = 编辑）
```

> **与 v1.40 稿的差异**：
> - `LifeDayRead`（单日回读）已移除，首屏日期上下文由 `selectedDate` 在 LifeScreen 内维护；
> - `LifeCreateRecord` 改为按 **templateId** 传参（不再使用 `templateIconKey`：图标是显示属性、可撞车，id 才是身份）；
> - 专注 / 打卡 / 心情 / 日记 / 待办 / 报告 / 成就**都没有独立路由** —— 它们都是**模板**，统一走 `LifeDetail` + `LifeCreateRecord`；
> - `LifeFullList` 的三种 `mode` 为 OVERDUE / AGENDA / UNSCHEDULED；`LifeCategoryManage` 未实现；目标管理归属生活模块内既有模板体系，无独立路由。

### 15.3 模板字段类型系统

`[Life]` 自定义模板使用统一的 `FieldType` enum 作为单一数据源。所有渲染组件（`FieldComponents.kt` / `FieldInputComponent.kt`）和创建 Wizard 均从此 enum 派生，消除三方并行定义。

> **✅ 本节蓝图已实施（v1.26 起），下表数字为历史记录。** 当前实现（`core/src/main/java/com/palmnote/domain/model/FieldType.kt`）
> 为 **35 个枚举常量 / 34 个逻辑类型**：原子 26 + 复合 4（`CHECKLIST/TABLE/RANGE/PERSON`）+ 派生 4（`FORMULA/REMAINING/STREAK/ELAPSED`）。
> `PERCENTAGE` 是 `PERCENT` 的旧别名，**仅为读取旧数据保留**，契约层两者同槽。
> 原记的「当前实现 11 种」及「`SHORT_TEXT/SLIDER/URL/EMAIL/PHONE/COLOR/DURATION/TAG` 规划中」均已过时。
> **✅ 表单控件已全覆盖（2026-11-10 复核）**：输入侧 `LifeCreateFieldKit` 显式接全部 31 个
> 非派生类型——14 个单行控件（文本/数字/日期/时间/评分/开关等 Row）+ 各类型专属卡
> （SELECT/TAG/MULTI_SELECT/PERCENT/SLIDER/COLOR/媒体/CHECKLIST·MAP·TABLE·RANGE/PERSON/RICH_TEXT）；
> 四个派生类型（`FORMULA/REMAINING/STREAK/ELAPSED`）设计上零输入，详情页只读派生（`LifeDetailModel`）。
> 详情渲染 35/35，卡片渲染按设计排除重内容型（TABLE/IMAGE/VIDEO/AUDIO/FILE 等）。
> 旧 `FieldComponents.kt` 的「九类显式 + 其余降级文本框」口径已随重构作废。

#### 15.3.1 统一 FieldType 枚举

```kotlin
enum class FieldType {
    // 原子 26（+ PERCENTAGE 为 PERCENT 的旧别名，见下）
    TEXT, NUMBER, DATE, BOOLEAN, SELECT, MULTI_SELECT, IMAGE, LOCATION, TIME, PERCENT, RATING,
    SHORT_TEXT, SLIDER, PERCENTAGE, URL, EMAIL, PHONE, COLOR, DURATION,
    CURRENCY, DATETIME, RICH_TEXT, FILE,
    VIDEO, AUDIO, TAG, MAP,
    // 复合 4（E 组）
    CHECKLIST, TABLE, RANGE, PERSON,
    // 派生 4（F 组）
    FORMULA, REMAINING, STREAK, ELAPSED
}
```

> **红线：序列化名即存储名，只增不改不删**（改枚举名 = 静默丢掉存量数据）。
> `PERCENTAGE` 已并入 `PERCENT`（§3.2），枚举值保留**只为读取旧数据**，契约层两者同槽。
> 上表是**契约**；三层覆盖现状见 15.3 顶部注记（2026-11-10 复核：输入侧 31 类型全量专属控件，派生 4 类零输入）。

**变更要点：**

| 变更 | 说明 |
|------|------|
| 新增 | `SHORT_TEXT`, `SLIDER`, `URL`, `EMAIL`, `PHONE`, `COLOR`, `DURATION`, `TAG` |
| 移除 | `DECIMAL`（NUMBER 已覆盖，原 Wizard 中的 DECIMAL 实际 fallback 到 TextInput） |
| 保持 | `TEXT`, `NUMBER`, `DATE`, `TIME`, `BOOLEAN`, `SELECT`, `MULTI_SELECT`, `RATING`, `IMAGE`, `LOCATION`, `PERCENT` |

#### 15.3.2 字段配置（FieldConfig）

```kotlin
data class FieldConfig(
    val key: String,              // 唯一标识
    val label: String,            // 显示标签
    val type: FieldType,          // 字段类型
    val required: Boolean = false,
    val defaultValue: String = "",
    val options: List<String> = emptyList(),  // 仅 SELECT / MULTI_SELECT
    val placeholder: String = "",
    val validation: String = "",             // ⚠️ 目前无消费方（键位保留，启用需先定校验语法）
    val unit: String = "",
    val min: Double? = null,                 // 进度分母
    val max: Double? = null,
    val step: Double? = null,                // 步进器步长（CURRENCY 默认步长由模板给，如存钱 500）
    val showInCard: Boolean = false,
    val showInList: Boolean = false,         // ⚠️ 目前无消费方（列表行是固定 44dp 胶囊）
    val showAsProgress: Boolean = false,
    val disabled: Boolean = false,           // 停用字段：内置模板有数据的字段不能删，只能停用
    val progressStyle: String? = null,       // 进度形态覆盖（null = AUTO 按语义推导，认不出回落 AUTO）
    val progressTargetKey: String = "",      // 进度分母字段的 key（空 = 用 min/max）
    val progressStartKey: String = "",       // 进度起始值字段：方向写在数据里（起始 > 目标 = 递减）
    val sortOrder: Int = 0
)
```

#### 15.3.3 Wizard 字段创建 UI

**Step 2（FieldStep）** 改造：

```
字段 #1   ☰  [×]               ← 拖拽把手 + 删除按钮
┌──────────────────────────────┐
│  字段名称                      │
└──────────────────────────────┘
类型分组 Tab: [文本] [数值] [选择] [时间] [媒体]
┌──────────────────────────────┐
│  TEXT  SHORT_TEXT  URL       │  ← FilterChip 水平排列
│  EMAIL  PHONE                │
└──────────────────────────────┘
必填  □    卡片显示  □
占位提示: [________]
─── 类型专属选项 ───               ← 根据类型动态显示
单位: [____]  最小: [__] 最大: [__]  (仅 NUMBER)
选项: [编辑 ▼]                    (仅 SELECT / MULTI_SELECT)
```

**SELECT / MULTI_SELECT 选项编辑弹窗：**

```
┌── 编辑选项 ──────────────────┐
│  选项 1    [×]               │
│  选项 2    [×]               │
│  [+ 添加]                    │
│                              │
│        [取消]  [确认]        │
└──────────────────────────────┘
```

#### 15.3.4 IMAGE 字段实现规格

| 规格项 | 规则 |
|--------|------|
| 触发 | 点击 → 底部菜单（📷 拍照 / 🖼️ 从相册选择） |
| 相册选择 | `ActivityResultContracts.PickVisualMedia`（系统默认图片选择器） |
| 拍照 | `ActivityResultContracts.TakePicture`（FileProvider URI） |
| 存储 | 复制到 `filesDir/images/life/{itemId}/{uuid}.jpg` |
| 缩略图 | Coil `AsyncImage` + `BitmapFactory.inSampleSize` 降采样 |
| 尺寸限制 | 长边最大 1080px |
| 单条目上限 | 最多 9 张 |
| EXIF | 保留旋转信息，移除 GPS 坐标 |

#### 15.3.5 字段类型与 rendering 对照

> **2026-11-10 全表重写，对齐当前实现**（控件名 = `LifeCreateFieldKit` / 显示侧 = `LifeDetailModel`）。
> 历史表中 8 处「文本框（降级）」与 `FieldComponents.kt`/`FieldInputComponent.kt` 已不存在。

| 类型 | 输入组件 | 显示组件 |
|------|---------|---------|
| TEXT | InlineTextRow（单行） | 纯文本 / 长文段落 |
| SHORT_TEXT | InlineTextRow | 纯文本 |
| URL | InlineTextRow | 链接样式 |
| EMAIL | InlineTextRow | 链接样式 |
| PHONE | InlineTextRow | 链接样式 |
| LOCATION | InlineTextRow | 纯文本 |
| PERSON | PersonChipsField（chips） | 纯文本 |
| NUMBER | NumberPillRow（min/max/step 生效） | 数值 + 单位（LifeNumFormat 千分位） |
| CURRENCY | NumberPillRow | 金额（¥ + 千分位，LifeNumFormat.money） |
| DURATION | NumberPillRow（原值无换算） | 数值 + 单位 |
| PERCENT / PERCENTAGE | PercentSection | 百分比 |
| RATING | RatingRow（5 星） | 5 星显示 |
| SLIDER | SliderSection（min/max/step） | 值 + 单位 |
| SELECT | SelectSection（心情/天气 emoji chips，其余 FlowChips；值→标签经 selectOptionLabel 本地化） | 选项文字（心情热力双语匹配） |
| MULTI_SELECT | MultiSelectSection（chips 多选） | 逗号分隔 |
| TAG | TagSection（chips） | Chips 排列 |
| BOOLEAN | BoolRow（胶囊开关） | ✓/✗ |
| DATE | DatePillRow（DatePicker，落库 ISO） | yyyy-MM-dd（毫秒/ISO 双兼容读取） |
| DATETIME | DateTimePillRow | 日期 + 时间 |
| TIME | TimePillRow | HH:mm（统计按分钟） |
| COLOR | ColorSection（InlineColorPicker） | 色块 |
| RICH_TEXT | FormTextField（多行） | 段落 |
| IMAGE | MediaControl（相册/拍照，多图+标题） | 缩略图 Grid / 相册 Pager |
| VIDEO / AUDIO / FILE | MediaControl | 媒体占位 |
| CHECKLIST | CompoundControl（子项勾选） | 勾选统计 / 时间线 |
| TABLE | CompoundControl（类型化列 `名:标签:类型`） | 明细表（带图带价，合计行） |
| RANGE | CompoundControl（区间两端） | 区间展示 |
| MAP | CompoundControl（GPX/KML 导入 + 轨迹抽稀） | 离线轨迹图（零网络，红线见 §14.5） |
| FORMULA / REMAINING / ELAPSED / STREAK | 不进表单（零输入） | LifeDetailModel 只读派生（STREAK 取打卡连击聚合同源） |

#### 15.3.6 模板编辑功能

自定义模板创建后可编辑（TemplateManageScreen 增加编辑按钮）：

| 可编辑属性 | 限制 |
|-----------|------|
| 名称/描述/图标/颜色 | 无限制 |
| 添加字段 | 无限制 |
| 删除字段 | 已有数据该字段值丢失 |
| 重排字段 | 无限制 |
| 修改字段配置（label/required/options 等） | 无限制 |
| 修改字段类型 | ❌ 不允许（已有数据解析可能失败） |
| 修改分类归属 | 无限制 |

### 15.4 动态分类系统

> **⛔ 已作废（2026-10-11 用户拍板，不再实施）**：与两处既有定案冲突——① v1.40 首页回退已作废其 UI 蓝图（§15.1）；② 模板编辑器「封闭三选一」是针对真机反馈（自造分类在首页无入口）的修复性定案，`normalizedCategory` 有意把自造分类归一回三分类。**当前实现**：`LifeTemplate.category` 保持 `String`（值域 `计划`/`时间`/`记录`），LifeScreen 按硬编码三分类分组。以下蓝图保留作历史。

#### 15.4.1 设计目标

将 LifeScreen 的 Section 展示从硬编码 3 分类改为「用户可定义 N 分类」，消除"模板不知道该放哪"的困惑。分类仅用于 UI 分组，不绑定渲染逻辑。

#### 15.4.2 数据模型

```kotlin
@Entity(tableName = "life_categories")
data class LifeCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,              // 用户可自定义
    val icon: String = "",         // AppIcon 枚举名
    val color: String = "",        // HEX 色值
    val sortOrder: Int = 0,        // Section 显示顺序
    val isBuiltin: Boolean = false // 预置分类不可删除
)
```

`LifeTemplate` 变更：

| 变更 | 旧 | 新 |
|------|----|----|
| 分类引用 | `category: String` | `categoryId: Long`（FK → life_categories.id） |
| 默认值 | `"计划"`、`"时间"`、`"记录"` | `1`（目标）、`2`（纪念）、`3`（记录） |

#### 15.4.3 预置数据

App 首次运行时自动插入 3 条预置分类（`isBuiltin = true`）：

| id | name | 规则 | 包含内置模板 |
|----|------|------|------------|
| 1 | 🎯 目标 | 有明确完成状态的追踪 | 存款/学习/阅读/待办/购物/旅行 |
| 2 | 📅 纪念 | 锚定在一个重要日期上 | 生日/纪念日/倒计时/正数日 |
| 3 | 📓 记录 | 持续累积，无自然终态 | 日记/心情/打卡/订阅/报告 |

**判定规则：** 每个模板唯一命中一个分类。规则互斥性验证：

| 模板 | 有终态？ | 单日期锚定？ | 持续累积？ | → 分类 |
|------|---------|-------------|-----------|--------|
| 存款/学习/阅读/待办/购物/旅行 | ✅ | ❌ | ❌ | 🎯 目标 |
| 生日/纪念日/倒计时/正数日 | ❌ | ✅ | ❌ | 📅 纪念 |
| 日记/心情/打卡/订阅/报告 | ❌ | ❌ | ✅ | 📓 记录 |

#### 15.4.4 UI 变化

**Wizard Step 0（分类选择）** — 从硬编码 3 选项改为动态读取 `life_categories` 表：

```
┌──────────────────────────────────┐
│  ○ 🎯 目标                        │
│     有完成状态，追踪进度到 100%     │
│     例：存款计划、待办、阅读        │
│                                   │
│  ○ 📅 纪念                        │
│     锚定在一个重要日期，计算天数     │
│     例：生日、倒计时               │
│                                   │
│  ○ 📓 记录                        │
│     持续累积，没有结束的那一天       │
│     例：日记、打卡、订阅            │
│                                   │
│  [+ 新建分类]                     │  ← 新增分类入口
└──────────────────────────────────┘
```

**LifeScreen — 动态 Section 渲染：**

```kotlin
// LifeViewModel — 从硬编码 3 分组改为动态分组
val categories: Flow<List<LifeCategory>> = categoryRepo.getAll()
val groupedTemplates: Flow<Map<Long, List<LifeTemplate>>> =
    combine(templates, categories) { tpls, cats ->
        tpls.groupBy { it.categoryId }
    }

// LifeScreen — 遍历分类渲染 Section
categories.forEach { category ->
    val catTemplates = groupedTemplates[category.id] ?: emptyList()
    if (catTemplates.isNotEmpty() || category.isBuiltin) {
        LifeSection(
            title = category.name,
            icon = iconFromName(category.icon),
            color = category.color,
            cardType = deriveCardType(catTemplates),  // 基于 layoutType
            ...
        )
    }
}
```

**卡片渲染解耦：** 不再根据分类名判断用 PlanCard 还是 TimeCard，改为根据 `template.layoutType`：

| layoutType | 卡片组件 |
|------------|---------|
| `PROGRESS` | PlanCard（进度条 + 数值摘要） |
| `DATE_COUNT` | TimeCard（天数计算 + 倒计时/正数） |
| `TIMELINE` | TimelineCard（时间线条目） |
| `STATS` | StatsCard（统计摘要） |

**FunctionSheet（FAB 底部弹出）** — 同样改为动态分组：

```
┌── 选择创建类型 ─────────────────┐
│                                 │
│ 🎯 目标                         │
│   [存款计划] [学习计划] [阅读]    │
│                                 │
│ 📅 纪念                         │
│   [生日] [纪念日]               │
│                                 │
│ 📓 记录                         │
│   [日记] [打卡] [心情]          │
│                                 │
│ 🏥 健康（用户新增分类）          │
│   [体重记录] [健身计划]         │
└─────────────────────────────────┘
```

#### 15.4.5 分类管理

| 操作 | 入口 | 规则 |
|------|------|------|
| 新建分类 | TemplateManageScreen → 管理分类 → 新建 | 输入名称、选择图标、颜色 |
| 重命名 | 分类管理列表 → 点击编辑 | 修改名称 |
| 重排 | 分类管理列表 → 拖拽排序 | 调整 Section 顺序 |
| 删除 | 分类管理列表 → 左滑/长按 | 预置分类不可删；删除时弹窗选择模板迁移目标分类 |

**分类管理 Screen 原型：**

```
┌── 管理分类 ───────────── [完成] ┐
│                                 │
│  当前分类                       │
│  1  🎯 目标               [✎]  │
│  2  📅 纪念               [✎]  │
│  3  📓 记录               [✎]  │
│  4  🏥 健康（用户新增）  [✎][×] │  ← 可删除
│                                 │
│         [+ 新建分类]            │
└─────────────────────────────────┘
```

#### 15.4.6 迁移方案（规划）

| 步骤 | 操作 |
|------|------|
| 1 | DB 新建迁移：创建 `life_categories` 表 |
| 2 | 插入 3 条预置分类（id=1 目标 / id=2 纪念 / id=3 记录） |
| 3 | `LifeTemplate` 新增 `categoryId` 列，根据当前 `category` 值映射：`"PLAN"/"计划" → 1`，`"TIME"/"时间" → 2`，`"RECORD"/"记录" → 3` |
| 4 | 删除旧 `category` 列 |
| 5 | `LifeDataSeeder` 改为写入 `categoryId` |
| 6 | `LifeViewModel` 移除 name-based fallback 分组逻辑 |

---

## 十六、架构与性能

### 16.1 技术栈

| 层 | 方案 |
|-------|------|
| UI 框架 | Jetpack Compose + Material 3 |
| 依赖注入 | **Hilt（KSP 编译期代码生成）** — `@HiltViewModel` / `@Inject` / `@Module @Provides` |
| 数据库 | Room（预热：onCreate 时调用 `openHelper.writableDatabase`） + SQLCipher 全库加密 |
| 偏好存储 | DataStore Preferences |
| 图片加载 | Coil 3 |
| 导航 | Navigation Compose（fade 动画） |
| 图表 | Compose Canvas 自绘（无第三方库） |
| 状态管理 | ViewModel + StateFlow |
| 备份 | AES-GCM + PBKDF2（本地 ZIP 备份，含便携密钥 `db_key.txt`；可选密码整包加密） |
| 网络 | 仅汇率更新（ExchangeRate-API）与 GitHub 版本检查 / 下载；均可在设置关闭，无云同步 / 无账号 |
| 已移除 | 截图识别记账（OCR）、PaddleOCR / ONNX Runtime / OpenCV 原生库（1.4.2–1.5.0 下线） |
| 后台任务 | WorkManager |
| 序列化 | Kotlinx Serialization |
| 农历 | Lunar |
| 生物识别 | AndroidX Biometric |
| 分页 | Paging3（预留；账单月度聚合视图不适用，LIMIT 5000） |
| 密码本加密 | AES-256-GCM + 密钥包裹（独立密码 → PBKDF2 → 数据密钥 DK） |

### 16.5 功能模块架构

`[Vault]` 密码本代码位于 `com.palmnote.feature.vault`，v1.3.0 已实现，独立于四大 Tab，作为外层 NavHost 路由（同级 Settings），入口为 Dashboard 卡片（可显隐）。依赖通过 Hilt 提供（`@Singleton`）。

所有非 Tab 功能模块（密码本、未来 AI、云备份等）统一采用 Dashboard 卡片入口模式，不占用底部 Tab。

> 密码本模块实现细节以 `feature/vault` 代码与本文 §16 为准。

### 16.2 依赖注入架构（Hilt）

| 维度 | 方案 |
|------|------|
| DI 框架 | **Hilt**（KSP 代码生成，编译期安全） |
| 初始化 | `@HiltAndroidApp`（PalmNoteApp）/ `@AndroidEntryPoint`（MainActivity） |
| 依赖提供 | `@Module @Provides @Singleton`（AppModule / RepositoryModule） |
| ViewModel | `@HiltViewModel` + `hiltViewModel()` |
| Worker | `@HiltWorker`（Hilt-Work 集成） |
| 作用域 | `@ApplicationScope`（SupervisorJob + Dispatchers.Default） |

### 16.3 性能优化

| 优化项 | 说明 |
|--------|------|
| **Baseline Profile** | 规则覆盖 Home/Startup 路径（Compose/Hilt/Room/导航），消除首帧 JIT 编译 |
| **Room 预热** | Application.onCreate 时调用 `database.openHelper.writableDatabase` 强制初始化 |
| **@Immutable 实体** | Entity 数据类标注 `@Immutable`，减少 Compose 不必要的重组 |
| **DataStore 读取** | 统一的 `prefsFlow`（`catch` 兜底空偏好）派生各属性 flow，避免重复订阅 `data` 流 |
| **ViewModel 创建** | `hiltViewModel()` 编译期绑定，零反射 |
| **WorkManager 延迟** | 非关键 Worker 调度延迟到后台协程，不阻塞主线程 |
| **账单列表** | LazyColumn 惰性渲染，LIMIT 5000 消除静默截断（月度聚合视图不适用 Paging） |

### 16.4 启动流程优化

```
Application.onCreate()  (@HiltAndroidApp)
├── Hilt 注入（AppModule/RepositoryModule）→ 所有依赖就绪
├── applySavedLanguage()     → 语言设置
├── NotificationChannels     → 通知渠道
└── applicationScope.launch {
    ├── database.openHelper  → Room 预热
    ├── scheduleDailyCheck() → Worker 调度
    ├── scheduleAutoBackup() → 自动备份
    └── seedIfEmpty()        → 模板种子
}

MainActivity.onCreate()  (@AndroidEntryPoint)
└── setContent {
    ├── collectAsState(combine) → DataStore 批量读取（1 次重组）
    ├── PalmNoteTheme()
    └── NavHost(fade 动画)
        └── 当前页面（导航栏同步出现，无动画延迟）
}
 
---

## 十七、1.5.0 新增与改版模块（2026-12-19 对齐）

本节汇总 1.5.0 界面与交互现状，细节以代码和发布说明（`docs/release-notes/v1.5.0.md`）为准：

- **账户与钱包**：账户支持分组、堆叠 / 平铺 / 列表视图切换、自定义卡面背景与品牌矢量图标、用途标签与预设快捷槽位；账户详情为全屏页（卡面 + 余额操作 + 本月收支 / 趋势 + 最近账单 + 账户信息）。
- **多币种与汇率**：本位币设置、币种与汇率管理页；汇率可手动录入、导入或联网更新（ExchangeRate-API，可在设置关闭）；跨币种账户与转账按汇率折算。
- **记一笔**：见 §12 的 1.5.0 改版要点；金额 + 账户合并卡、计算器、支出 / 收入 / 转账、转账手续费、跨币种、账户选择底部弹层（堆叠卡 / 列表）。
- **周期转账与预算**：周期转账规则管理（账户 / 金额 / 周期 / 下次执行）；预算为「长期模板」（§6.19），首页预算卡与预算通知口径不变。
- **物品**：物品卡片样式预览页（小图浅底 / 无面板、大图、自适应大图、沉浸大图、列表）；物品详情重做（头部 + 属性 + 维护记录）；添加 / 编辑物品页重构（预览卡、分类色板、图标选择、日期 / 周期字段）；维护周期到期提醒与归档逻辑。
- **表单与图片**：FormKit 统一表单视觉（实时预览卡、8 列色板、统一图标选择器、固定主色保存栏）；所有上传位统一走裁剪页（§6.18），支持自定义上传图标（账本 / 分类 / 钱包）。
- **生活模块**：见 §15.1 / §15.2；新增生日粉色主题、目标管理、字段库 8 项常用预设。
- **演示模式与设置**：演示模式为独立示例数据空间（切换 / 退出 / 清除，真实数据与演示数据互斥）；设置新增「币种与汇率」「检查更新」，移除首启动隐私同意拦截页与独立用户服务协议；应用图标保留青白 / 白青 / 黑白 / 白黑四套（§5.0）。桌面小组件快捷入口第 5 格由「密码」改为「净资产」，密码本入口仍为 Dashboard 卡片。
- **桌面小组件**：十族四档、画廊式添加页、每实例背景 / 透明度、配色覆盖，视觉与实现见 `docs/widgets/spec.html` 与 `docs/widgets/implementation.md`。**1.5.0 发布说明标注桌面小组件与生活页尚未完成、暂不可正常使用。**
- **已移除**：截图识别记账（OCR）及 PaddleOCR / ONNX Runtime / OpenCV 原生库；应用不再包含离线 OCR 引擎。

---
 
| 版本 | 日期 | 内容 |
|------|------|------|
| 1.0 | 2026-06-30 | 初版 |
| 1.1–1.6 | 2026-06-30~07-01 | 色彩/组件/交互/文案/图表规范完善 |
| 2.0 | 2026-07-03 | 精简重构，对齐 App 状态 |
| 2.1 | 2026-07-03 | 底部导航微信尺寸规范；Dashboard 拖拽排序；卡片修正 |
| 2.2 | 2026-07-03 | Tab/页面动画 fade+spring；顶栏图标上色；胶囊 Switch；设置页规范；移除主题色 |
| 3.0 | 2026-07-03 | 全面对齐：修正 Card 边框 1dp、分隔线双规则、AppDialog 按钮文案去统一化、新增小节（权限/备份/编码禁止 clickable 缺 clip 和 items 缺 key）、14 组件章节重组 |
| 4.0 | 2026-07-03 | 生活模块集成：新增 1.7 生活模块色彩体系、5.3 生活模块图标规范、6.17 生活模块专属组件、7.2 生活模块动画补充、8 权限补充、10 文案补充、11 图表补充、13.3 生活模块颜色引用、15 生活模块导航结构与路由定义 |
| **4.2** | **2026-07-22** | **架构重构：移除 Hilt → 手动 DI（AppContainer）。底部导航栏：60dp、CenterVertically、无动画、缓存 inset。卡片间距统一 8dp。移除 Dashboard 内部 Scaffold。导航动画 spring → tween(200)。新增架构与性能章节。** |
| **4.3** | **2026-07-28** | **对齐代码实现：修正颜色值（ExpenseRed/IncomeGreen/Amber/底部导航选中色）；组件命名统一为 CapsuleSwitch；模板颜色引用 val 属性替代 composable 函数；AppIcon 查询 fromName 替代 valueOf；ModuleCard 内边距 12dp；备份方式 WebDAV → 本地 ZIP；补全技术栈（Paging3/Biometric/Lunar/WorkManager/Serialization）；移除 Hilt 残留。** |
| **4.4** | **2026-07-28** | **新增密码本模块设计文档（feature-vault.md，后移出仓库）；权限章节补充 INTERNET 运行时请求规范；架构章节补充 Vault + 未来 AI/Cloud 模块引用。** |
| **4.5** | **2026-07-28** | **生活模板字段类型扩充（TOGGLE / RATING / IMAGE / URL / CURRENCY / TAG）。** |
| **4.6** | **2026-07-28** | **分类系统重构：静态三分类 → 用户可定义动态分类（LifeCategory 实体 / categoryId FK / 动态 Section 渲染 / 分类管理 UI）。FieldType 类型系统统一（enum 扩展至 19 种，Wizard 全量暴露，DECIMAL 移除）。卡片渲染解耦（基于 layoutType 而非分类）。分类色重命名（时间→纪念）。预置分类判定规则文档化。IMAGE 字段重新设计（系统相册/拍照）。模板编辑功能规范。** |
| **4.7** | **2026-07-28** | **取消模块化架构（PalmModule / ModuleRegistry / Tab 动态配置），底栏恢复为固定 4 Tab。新增模块均通过 Dashboard 卡片入口（不占 Tab）。删除第 17 章。** |
| **5.0** | **2026-08-02** | **架构对齐当前实现：依赖注入回归 Hilt（手动 DI / AppContainer 已移除）；密码本 v1.3.0 已实现（feature/vault，字段级 AES-256-GCM + 独立主密码密钥包裹，DB v5 Migration4To5）；15.4 动态分类标注为规划中未实现；版本升 1.3.0。** |
| **5.1** | **2026-08-02** | **安全与 OCR 升级：数据库 SQLCipher 全库加密（EncryptedOpenHelperFactory，明文库自动迁移）；OCR 引擎 ML Kit → PaddleOCR PP-OCRv6（OcrEngine 接口 + PaddleOcrEngine，ONNX Runtime 离线推理，模型打包 assets，release 仅 arm64-v8a）；APK 体积 86MB → 42.6MB。对齐修正：15.2 路由改类型安全路由（LifeRoute.kt）；15.3 FieldType 扩充标注为规划（当前 11 种）；INTERNET 权限标注预留未声明。** |
| **5.3** | **2026-11-10** | **生活页打磨批次文档同步：15.3 表单控件覆盖口径更新为当前实现（31 非派生类型全量专属控件 + 4 派生零输入，「九类显式+其余降级」旧口径作废）；15.3.5 渲染对照表按 LifeCreateFieldKit / LifeDetailModel 全表重写（控件名与显示侧逐行对齐代码）。** |
| **5.2** | **2026-11-03** | **对齐当前实现：密码本移除剪贴板自动清除（平台限制：后台/无焦点读不到剪贴板、输入法历史无法清除，保留 EXTRA_IS_SENSITIVE 标记）；新增关闭密码保护（convertToNoLock 原地降级，条目不重加密）与收藏；术语统一「密码」（注释、文案与隐私文档）；色彩注册 IncomeGreenLight #8FE8C0（彩底卡面收入色）；备份章节对齐三处目标/便携密钥/轮转；新增设置类页面组装约定（箭头=进下一层、立即执行=按钮）；§15 生活模块对齐（15.1 现状树补快捷添加条与那年今天回忆条，15.3 表单控件覆盖口径改为九类显式+其余降级、FieldConfig 同步至现行 19 字段、15.3.5 渲染对照表输入列对齐实际实现）；feature-vault.md 与 demo-mode-handoff.md 移出仓库（README 中英链接移除，历史条目去链保留提及）。** |
| **5.2** | **2026-09-29** | **生活模块规范回写至 v1.40 现状（纯文档校准，未改代码）：§15.1 首页树（按 LifeScreen.kt）/ §15.2 路由（实际 11 个目的地）/ §15.3.1 FieldType（35 常量 / 34 逻辑类型）/ §6.12 与 §5.3.2 统计入口（顶栏图标）/ §5.3 AppIcon 零接线标注 / §6.5 生活页 FAB（自绘胶囊，StaggeredFabMenuItem 未使用）。v4.6 动态分类蓝图与 8 项展开式 FAB 均标注作废并保留历史。** |
| **6.0** | **2026-12-19** | **对齐 1.5.0 现状：底栏 Tab「账本」→「账单」；§8 权限表按 AndroidManifest 重写（INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES 等，OCR 与 PaddleOCR / ONNX / OpenCV 已移除）；§12 补充 1.5.0 记一笔改版；§15.1 生活首页 v10 看板（LifeHomeBoard.kt）；§15.2 路由更正为 10 个目的地、LifeCreateRecord 改按 templateId；§16 更新备份 / 网络现状；新增 §十七 汇总 1.5.0 新增与改版模块（账户钱包 / 多币种汇率 / 周期转账 / 物品卡片样式 / FormKit / 演示模式 / 检查更新 / 小组件文档指针）。** |