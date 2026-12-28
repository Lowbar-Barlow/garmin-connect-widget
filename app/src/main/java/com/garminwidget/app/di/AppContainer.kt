package com.garminwidget.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.garminwidget.app.data.api.GarminPersonalApiClient
import com.garminwidget.app.data.repository.GarminRepository
import com.garminwidget.app.data.security.AndroidKeystoreCipher
import com.garminwidget.app.data.store.CredentialStore
import com.garminwidget.app.data.store.SnapshotStore
import com.garminwidget.app.data.store.WidgetConfigStore
import com.garminwidget.app.sync.SyncScheduler
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient

private val Context.garminDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "garmin_widget_store"
)

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.garminDataStore

    val credentialStore: CredentialStore = CredentialStore(
        dataStore = dataStore,
        cipher = AndroidKeystoreCipher()
    )

    val configStore: WidgetConfigStore = WidgetConfigStore(dataStore)
    val snapshotStore: SnapshotStore = SnapshotStore(dataStore)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val apiClient: GarminPersonalApiClient = GarminPersonalApiClient(
        httpClient = okHttpClient,
        baseUrlProvider = { configStore.configFlow.first().region.baseUrl },
        tokenProvider = credentialStore
    )

    val repository: GarminRepository = GarminRepository(
        apiClient = apiClient,
        credentialStore = credentialStore,
        configStore = configStore,
        snapshotStore = snapshotStore
    )

    val syncScheduler: SyncScheduler = SyncScheduler(appContext)
}
