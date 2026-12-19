package com.palmnote.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.palmnote.domain.repository.RecurringTransferRepository
import com.palmnote.domain.util.AppLogger
import com.palmnote.ui.widget.WidgetUpdateHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/** 每日检查到期周期转账：自动生成转账账单并同步双边余额。 */
@HiltWorker
class RecurringTransferWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: RecurringTransferRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val generated = repository.processDue()
        if (generated > 0) {
            WidgetUpdateHelper.refreshBillWidgets()
            WidgetUpdateHelper.refreshNetWorthWidgets()
        }
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppLogger.e("RecurringTransferWorker", "process due recurring transfers failed", e)
        Result.retry()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "recurring_transfer_daily"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RecurringTransferWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
