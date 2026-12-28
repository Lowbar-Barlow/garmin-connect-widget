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
        pendingDeepLink = parseDeepLink(intent)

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
        pendingDeepLink = parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?): AppDeepLink? {
        val dest = intent?.getStringExtra(EXTRA_DESTINATION) ?: return null
        return when (dest) {
            DEST_DETAIL -> {
                val metricName = intent.getStringExtra(EXTRA_METRIC_TYPE)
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
