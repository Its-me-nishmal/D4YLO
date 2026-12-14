package com.example.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.ActivityRoutineEntity
import com.example.model.ScheduleTimeUtils
import com.example.notifications.D4yloNotificationManager
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {

    companion object {
        private const val PERIODIC_RECONCILE_WORK = "d4ylo_periodic_reconcile"
        private const val IMMEDIATE_RECONCILE_WORK = "d4ylo_immediate_reconcile"
    }

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleRoutine(routine: ActivityRoutineEntity, nowMillis: Long = System.currentTimeMillis()) {
        if (!routine.isEnabled) {
            cancelRoutine(routine.activityId)
            return
        }

        val slots = routine.scheduledSlots()
        if (slots.isEmpty()) {
            cancelRoutine(routine.activityId)
            return
        }

        val triggerAtMillis = if (routine.nextScheduledTriggerMillis > nowMillis + 15_000L) {
            routine.nextScheduledTriggerMillis
        } else {
            ScheduleTimeUtils.nextOccurrenceMillis(slots, nowMillis)
        }
        val scheduledMinute = ScheduleTimeUtils.currentMinuteOfDay(triggerAtMillis)
        scheduleAlarmInternal(routine.activityId, triggerAtMillis, scheduledMinute)
    }

    fun scheduleSnooze(activityId: String, snoozeMinutes: Int, nowMillis: Long = System.currentTimeMillis()) {
        val triggerAtMillis = nowMillis + snoozeMinutes * 60_000L
        val scheduledMinute = ScheduleTimeUtils.currentMinuteOfDay(triggerAtMillis)
        scheduleAlarmInternal(activityId, triggerAtMillis, scheduledMinute)
    }

    fun cancelRoutine(activityId: String) {
        val am = alarmManager ?: return
        val pi = buildAlarmPendingIntent(activityId, 0)
        am.cancel(pi)
        pi.cancel()
    }

    fun schedulePeriodicReconciliation() {
        val request = PeriodicWorkRequestBuilder<RoutineReconcileWorker>(
            6, TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_RECONCILE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueImmediateReconciliation() {
        val request = OneTimeWorkRequestBuilder<RoutineReconcileWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_RECONCILE_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun scheduleAlarmInternal(activityId: String, triggerAtMillis: Long, scheduledMinute: Int) {
        val am = alarmManager ?: return
        val pi = buildAlarmPendingIntent(activityId, scheduledMinute)
        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canUseExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun buildAlarmPendingIntent(activityId: String, scheduledMinute: Int): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = "com.example.d4ylo.TRIGGER_${activityId.uppercase()}"
            putExtra(D4yloNotificationManager.EXTRA_ACTIVITY_ID, activityId)
            putExtra(D4yloNotificationManager.EXTRA_SCHEDULED_MINUTE, scheduledMinute)
        }
        val requestCode = 7000 + (activityId.hashCode() and 0x0FFF)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
