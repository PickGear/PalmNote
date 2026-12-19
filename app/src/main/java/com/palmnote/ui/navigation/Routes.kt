package com.palmnote.ui.navigation

import kotlinx.serialization.Serializable

/** 外层 NavHost 的类型安全路由 */
@Serializable
data object MainTabs

@Serializable
data object TabDashboard

@Serializable
data object TabAsset

@Serializable
data object TabBill

@Serializable
data object TabLife

@Serializable
data class AssetDetail(val assetId: Long)

@Serializable
data class AddAsset(val assetId: Long? = null)

@Serializable
data class AddBill(
    val billId: Long? = null,
    val selectedDate: Long? = null,
    /** 从账户详情「记一笔」进入时预选的账户；null = 沿用默认账户。 */
    val walletId: Long? = null
)

@Serializable
data class BillDetail(val billId: Long)

/**
 * 预算页。[period] 是要停在哪个周期页签（`BudgetPeriod.name`），空串 = 月。
 *
 * 首页预警卡会带上预警那一条自己的周期：周预算的预警点进去却停在月页签，
 * 等于「看到超支提示、进去找不到那条预算」。
 */
@Serializable
data class Budget(val period: String = "")

@Serializable
data class Report(val selectedBookId: Long = -1L, val bookName: String = "")

/** 导入 / 导出枢纽（两张入口卡）。导入页与导出页都从这里进，返回也回到这里。 */
@Serializable
data object BillImportHub

/**
 * 导入流程页（解析 → 预览 → 结果）。
 *
 * [fileUri] 非空 = 从枢纽页「文件导入」卡直选文件进来：进页即解析，跳过 IDLE 首屏
 * （2026-11-06 定案：点卡直接导入文件，不用再进入导入页）。空 = 常规进入，先给
 * 「选择账单文件」首屏（重试/继续导入等路径仍从这里走自己的文件选择器）。
 */
@Serializable
data class BillImport(val fileUri: String? = null)

/** 导出账单流水：独立页（导入/导出枢纽页的第二张卡进入）。 */
@Serializable
data object BillExport

/** 报销管理：待报销汇总与逐笔标记。 */
@Serializable
data object Reimbursement

/** 周期转账规则管理：查看、暂停、跳过、编辑与删除自动转账规则。 */
@Serializable
data object RecurringTransfers

@Serializable
data class Category(val type: String = "ASSET")

@Serializable
data object Settings

@Serializable
data object About

@Serializable
data object PrivacyPolicy

@Serializable
data object OpenSourceLicense

@Serializable
data object VersionHistory

@Serializable
data object RecycleBin

@Serializable
data object Wallet

@Serializable
data class WalletEdit(val walletId: Long? = null)

/** 账户详情全屏页（卡面 + 余额操作 + 本月收支/趋势 + 最近账单 + 账户信息）。 */
@Serializable
data class WalletDetail(val walletId: Long)

/** 某账户的全部流水（账户详情「最近账单 → 全部」）。 */
@Serializable
data class WalletBills(val walletId: Long)

@Serializable
data object DataClear

@Serializable
data object Search

@Serializable
data object AccountBookManage

@Serializable
data object Backup

/** 设置 · 币种与汇率（本位币、汇率表、联网更新/手动导入）。 */
@Serializable
data object CurrencySettings

@Serializable
data object DataExchange

@Serializable
data object GeneralSettings

/** 物品卡片样式选择：网格五档 / 列表两档用真实卡片预览，页内「网格视图 | 列表视图」分段切换，点选即生效。 */
@Serializable
data object AssetCardStyleSettings

/** 小票样式选择：两种纸样全尺寸展示，点选切换。 */
@Serializable
data object ReceiptStyleSettings

@Serializable
data object ReminderSettings

@Serializable
data object ManageCategory

@Serializable
data class DataStorage(val focusDemo: Boolean = false)

/** App 设置 → 检查更新（GitHub 正式版检查、自动检查开关/间隔/弹窗、App 内下载安装）。 */
@Serializable
data object UpdateSettings

@Serializable
data object AppLockSettings

@Serializable
data object WidgetSettings

@Serializable
data object Vault

@Serializable
data class VaultDetail(val entryId: Long)

@Serializable
data class VaultEdit(val entryId: Long? = null)

@Serializable
data object VaultSettings
