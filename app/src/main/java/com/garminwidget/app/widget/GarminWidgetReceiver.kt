package com.garminwidget.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.garminwidget.app.GarminWidgetApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GarminWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GarminWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val container = (context.applicationContext as? GarminWidgetApp)?.container ?: return
        CoroutineScope(Dispatchers.IO).launch {
            val interval = container.configStore.configFlow.first().refreshInterval
            container.syncScheduler.schedulePeriodic(interval)
            container.syncScheduler.enqueueImmediateRefresh()
        }
    }
}
