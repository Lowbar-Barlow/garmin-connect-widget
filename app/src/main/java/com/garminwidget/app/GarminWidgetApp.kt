package com.garminwidget.app

import android.app.Application
import com.garminwidget.app.di.AppContainer

class GarminWidgetApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
