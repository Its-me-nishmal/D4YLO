package com.example

import android.app.Application
import com.example.data.D4yloRepository
import com.example.data.local.D4yloDatabase
import com.example.data.preferences.D4yloPreferencesRepository
import com.example.engine.BehaviourAdaptationEngine
import com.example.notifications.D4yloNotificationManager
import com.example.notifications.D4yloSoundPlayer
import com.example.scheduling.ReminderScheduler

class D4yloAppContainer(application: Application) {
    val database: D4yloDatabase = D4yloDatabase.getInstance(application)
    val preferencesRepository: D4yloPreferencesRepository = D4yloPreferencesRepository(application)
    val adaptationEngine: BehaviourAdaptationEngine = BehaviourAdaptationEngine()
    val notificationManager: D4yloNotificationManager = D4yloNotificationManager(application)
    val soundPlayer: D4yloSoundPlayer = D4yloSoundPlayer(application)
    val scheduler: ReminderScheduler = ReminderScheduler(application)
    val repository: D4yloRepository = D4yloRepository(
        dao = database.d4yloDao(),
        preferencesRepository = preferencesRepository,
        adaptationEngine = adaptationEngine,
        scheduler = scheduler,
        notificationManager = notificationManager
    )
}

class D4yloApplication : Application() {
    lateinit var container: D4yloAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = D4yloAppContainer(this)
        container.notificationManager.ensureChannels()
        container.scheduler.schedulePeriodicReconciliation()
    }
}
