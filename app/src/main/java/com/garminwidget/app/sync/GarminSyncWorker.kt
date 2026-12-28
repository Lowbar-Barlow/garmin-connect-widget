package com.garminwidget.app.sync

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.garminwidget.app.GarminWidgetApp
import com.garminwidget.app.data.repository.SyncOutcome
import com.garminwidget.app.data.repository.SyncTrigger
import com.garminwidget.app.widget.GarminWidget
import com.garminwidget.app.widget.WidgetLayoutSelector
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

        val includeActivities = runCatching {
            val manager = GlanceAppWidgetManager(applicationContext)
            val ids = manager.getGlanceIds(GarminWidget::class.java)
            val buckets = ids.flatMap { id ->
                manager.getAppWidgetSizes(id).map { size ->
                    WidgetLayoutSelector.resolve(
                        widthDp = size.width.value,
                        heightDp = size.height.value,
                        mode4x3 = config.layout4x3Mode
                    )
                }
            }
            WidgetLayoutSelector.needsActivities(buckets)
        }.getOrDefault(false)

        val outcome = container.repository.sync(
            trigger = trigger,
            includeActivitiesInBackground = includeActivities
        )
        GarminWidget().updateAll(applicationContext)

        return when (outcome) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.AuthExpired -> Result.success()
            is SyncOutcome.Error -> if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_IS_MANUAL = "is_manual"
    }
}
