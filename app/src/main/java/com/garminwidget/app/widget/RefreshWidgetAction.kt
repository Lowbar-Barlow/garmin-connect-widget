package com.garminwidget.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.garminwidget.app.GarminWidgetApp
import com.garminwidget.app.data.repository.SyncTrigger

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val container = (context.applicationContext as? GarminWidgetApp)?.container ?: return
        container.repository.sync(SyncTrigger.MANUAL)
        GarminWidget().updateAll(context)
    }
}
