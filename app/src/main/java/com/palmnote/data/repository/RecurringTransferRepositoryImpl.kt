package com.palmnote.data.repository

import androidx.room.withTransaction
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.BillDao
import com.palmnote.data.db.dao.RecurringTransferDao
import com.palmnote.data.db.dao.WalletDao
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.RecurringTransfer
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import com.palmnote.domain.repository.RecurringTransferRepository
import com.palmnote.domain.util.DateUtils
import com.palmnote.domain.util.RecurringTransferSchedule
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class RecurringTransferRepositoryImpl @Inject constructor(
    private val dao: RecurringTransferDao,
    private val walletDao: WalletDao,
    private val billDao: BillDao,
    private val appDatabase: AppDatabase
) : RecurringTransferRepository {

    private val processMutex = Mutex()

    override fun observeAll(): Flow<List<RecurringTransfer>> = dao.observeAll()

    override suspend fun getById(id: Long): RecurringTransfer? = dao.getById(id)

    override suspend fun create(rule: RecurringTransfer): Long =
        dao.insert(rule.copy(createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))

    override suspend fun update(rule: RecurringTransfer) {
        val now = System.currentTimeMillis()
        val current = dao.getById(rule.id)
        // 编辑可改频率：换了周期必须按新频率从原始锚点重算下一次执行时间，
        // 否则旧的 nextRunAt 会把周度/日度规则一直拖到原月度日期才首跑。
        val nextRunAt = if (current != null && current.frequency != rule.frequency) {
            val first = RecurringTransferSchedule.nextOccurrence(
                from = rule.startAt,
                frequency = rule.frequency,
                anchorDay = rule.anchorDay
            )
            RecurringTransferSchedule.firstAfter(
                from = first,
                frequency = rule.frequency,
                anchorDay = rule.anchorDay,
                after = now
            )
        } else {
            rule.nextRunAt
        }
        dao.update(rule.copy(nextRunAt = nextRunAt, updatedAt = now))
    }

    override suspend fun setActive(id: Long, active: Boolean) {
        val rule = dao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val next = if (active && rule.nextRunAt <= now) {
            // 暂停期间错过的周期不补记，从下一次未来周期继续
            RecurringTransferSchedule.firstAfter(
                from = rule.nextRunAt,
                frequency = rule.frequency,
                anchorDay = rule.anchorDay,
                after = now
            )
        } else {
            rule.nextRunAt
        }
        dao.update(
            rule.copy(
                isActive = active,
                nextRunAt = next,
                lastError = if (active) "" else rule.lastError,
                updatedAt = now
            )
        )
    }

    override suspend fun skipNext(id: Long) {
        val rule = dao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val next = if (rule.nextRunAt <= now) {
            RecurringTransferSchedule.firstAfter(
                from = rule.nextRunAt,
                frequency = rule.frequency,
                anchorDay = rule.anchorDay,
                after = now
            )
        } else {
            RecurringTransferSchedule.nextOccurrence(
                from = rule.nextRunAt,
                frequency = rule.frequency,
                anchorDay = rule.anchorDay
            )
        }
        dao.update(rule.copy(nextRunAt = next, lastError = "", updatedAt = now))
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun processDue(now: Long): Int = processMutex.withLock {
        var generated = 0
        val dueRules = dao.getDueRules(now)
        for (due in dueRules) {
            var guard = 0
            while (guard < MAX_CATCH_UP_PER_RULE) {
                val nextRule = executeOnce(due.id, now) ?: break
                generated++
                guard++
                if (!nextRule.isActive || nextRule.nextRunAt > now) break
            }
        }
        generated
    }

    /** 事务内执行一次到期规则；返回推进后的规则，null 表示无需/无法继续。 */
    private suspend fun executeOnce(ruleId: Long, now: Long): RecurringTransfer? =
        appDatabase.withTransaction {
            val rule = dao.getById(ruleId) ?: return@withTransaction null
            if (!rule.isActive || rule.nextRunAt > now) return@withTransaction null

            val from = walletDao.getWalletById(rule.fromWalletId)
            val to = walletDao.getWalletById(rule.toWalletId)
            if (from == null || to == null) {
                dao.update(
                    rule.copy(
                        isActive = false,
                        lastError = RecurringTransfer.ERROR_WALLET_MISSING,
                        updatedAt = now
                    )
                )
                return@withTransaction null
            }
            if (!from.isEnabled || !to.isEnabled) {
                dao.update(
                    rule.copy(
                        lastError = RecurringTransfer.ERROR_WALLET_MISSING,
                        updatedAt = now
                    )
                )
                return@withTransaction null
            }

            val requiredFrom = rule.amount + rule.feeAmount
            // 信用卡以授信消费，不因余额不足拦截；储蓄类账户余额不足时不强行扣成负数
            if (from.type != Wallet.TYPE_CREDIT_CARD && from.currentBalance < requiredFrom) {
                dao.update(
                    rule.copy(
                        lastError = RecurringTransfer.ERROR_INSUFFICIENT_BALANCE,
                        updatedAt = now
                    )
                )
                return@withTransaction null
            }

            val runDate = rule.nextRunAt
            val bill = Bill(
                amount = rule.amount,
                type = BillType.TRANSFER,
                category = "",
                note = rule.note,
                date = runDate,
                yearMonth = DateUtils.formatYearMonth(runDate),
                accountBookId = rule.accountBookId,
                walletId = rule.fromWalletId,
                toWalletId = rule.toWalletId,
                recurringId = rule.id,
                recurringFrequency = rule.frequency,
                isAutoGenerated = true,
                currency = rule.currency,
                walletCurrency = rule.currency,
                walletAmount = rule.amount,
                toWalletAmount = rule.toWalletAmount,
                toWalletCurrency = rule.toWalletCurrency,
                feeAmount = rule.feeAmount,
                baseCurrency = rule.currency,
                baseAmount = rule.amount,
                createdAt = now,
                updatedAt = now
            )
            billDao.insertBill(bill)
            adjustWalletBalance(from, -requiredFrom)
            adjustWalletBalance(to, rule.toWalletAmount)

            val advanced = rule.copy(
                nextRunAt = RecurringTransferSchedule.nextOccurrence(
                    from = runDate,
                    frequency = rule.frequency,
                    anchorDay = rule.anchorDay
                ),
                lastRunAt = runDate,
                lastError = "",
                updatedAt = now
            )
            dao.update(advanced)
            advanced
        }

    private suspend fun adjustWalletBalance(wallet: Wallet, signedDelta: Long) {
        // 信用卡余额存「欠款」：正数 = 欠钱，因此方向与普通账户相反
        val delta = if (wallet.type == Wallet.TYPE_CREDIT_CARD) -signedDelta else signedDelta
        walletDao.adjustBalance(wallet.id, delta)
    }

    companion object {
        private const val MAX_CATCH_UP_PER_RULE = 240
    }
}
