package com.garminwidget.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.ui.AppDeepLink
import com.garminwidget.app.ui.GarminNavHost
import com.garminwidget.app.ui.theme.GarminWidgetTheme

class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<AppDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingDeepLink = consumeDeepLink(intent)
        }

        val container = (application as GarminWidgetApp).container
        setContent {
            GarminWidgetTheme {
                GarminNavHost(
                    container = container,
                    deepLink = pendingDeepLink,
                    onDeepLinkConsumed = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink = consumeDeepLink(intent)
    }

    private fun consumeDeepLink(intent: Intent?): AppDeepLink? {
        if (intent == null) return null
        val dest = intent.getStringExtra(EXTRA_DESTINATION) ?: return null
        val metricName = intent.getStringExtra(EXTRA_METRIC_TYPE)
        intent.removeExtra(EXTRA_DESTINATION)
        intent.removeExtra(EXTRA_METRIC_TYPE)
        return when (dest) {
            DEST_DETAIL -> {
                val metric = MetricType.entries.firstOrNull { it.name == metricName }
                    ?: return AppDeepLink.Dashboard
                AppDeepLink.MetricDetail(metric)
            }
            DEST_SETTINGS -> AppDeepLink.Settings
            DEST_DASHBOARD -> AppDeepLink.Dashboard
            else -> null
        }
    }

    companion object {
        const val EXTRA_DESTINATION = "extra_destination"
        const val EXTRA_METRIC_TYPE = "extra_metric_type"
        const val DEST_DASHBOARD = "dashboard"
        const val DEST_DETAIL = "detail"
        const val DEST_SETTINGS = "settings"
    }
}
