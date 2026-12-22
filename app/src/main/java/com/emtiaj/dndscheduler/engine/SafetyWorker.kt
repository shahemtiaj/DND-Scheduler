package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.emtiaj.dndscheduler.data.DndDatabase

/** Runs about every 15 minutes and re-checks everything, in case an alarm was missed. */
class SafetyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        FocusEngine.reconcile(applicationContext, "safety-net")
        // keep about four months of history
        DndDatabase.get(applicationContext).usageDao()
            .deleteOlderThan(System.currentTimeMillis() - 120L * 24 * 3600 * 1000)
        ReliabilityLog(applicationContext).purge()
        com.emtiaj.dndscheduler.notify.WeeklySummary.maybePost(applicationContext)
        return Result.success()
    }
}
