package com.garminwidget.app

import android.os.Bundle
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    companion object {
        const val EXTRA_DESTINATION = "extra_destination"
        const val EXTRA_METRIC_TYPE = "extra_metric_type"
        const val DEST_DASHBOARD = "dashboard"
        const val DEST_DETAIL = "detail"
        const val DEST_SETTINGS = "settings"
    }
}
