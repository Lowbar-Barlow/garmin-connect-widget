package com.garminwidget.app.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.garminwidget.app.GarminWidgetApp
import com.garminwidget.app.data.repository.SyncOutcome
import com.garminwidget.app.data.repository.SyncTrigger
import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.widget.GarminWidget
import kotlinx.coroutines.flow.first

class GarminSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? GarminWidgetApp)?.container
            ?: return Result.failure()

        val isManual = inputData.getBoolean(KEY_IS_MANUAL, false)
        val trigger = if (isManual) SyncTrigger.MANUAL else SyncTrigger.BACKGROUND
        val config = container.configStore.configFlow.first()
        val includeActivities = config.layout4x3Mode == Layout4x3Mode.METRICS_AND_ACTIVITY

        val outcome = container.repository.sync(
            trigger = trigger,
            includeActivitiesInBackground = includeActivities
        )
        GarminWidget().updateAll(applicationContext)

        return when (outcome) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.AuthExpired -> Result.success() // Don't retry expired credentials endlessly
            is SyncOutcome.Error -> if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_IS_MANUAL = "is_manual"
    }
}
