package com.sparklog.app

import android.app.Application
import com.sparklog.app.data.local.DraftStore
import com.sparklog.app.data.local.SettingsStore
import com.sparklog.app.data.local.SparkDatabase
import com.sparklog.app.data.repository.SparkRepository
import com.sparklog.app.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SparkLogApp : Application() {

    lateinit var database: SparkDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var draftStore: DraftStore
        private set
    lateinit var repository: SparkRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = SparkDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        draftStore = DraftStore(this)
        repository = SparkRepository(
            context = this,
            dao = database.sparkDao(),
            settingsStore = settingsStore
        )

        appScope.launch {
            repository.seedSamplesOnFirstLaunchIfNeeded()
            val settings = settingsStore.getSettings()
            ReminderScheduler.sync(this@SparkLogApp, settings.reminderEnabled)
        }
    }
}
