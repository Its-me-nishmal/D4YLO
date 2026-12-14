package com.example.scheduling

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.D4yloApplication

class RoutineReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? D4yloApplication ?: return Result.success()
        app.container.repository.reconcileRoutinesAndMissedCues()
        return Result.success()
    }
}
