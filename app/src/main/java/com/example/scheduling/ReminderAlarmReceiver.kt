package com.example.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.D4yloApplication
import com.example.model.InteractionOutcome
import com.example.model.ScheduleTimeUtils
import com.example.notifications.D4yloNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getStringExtra(D4yloNotificationManager.EXTRA_ACTIVITY_ID) ?: return
        val scheduledMinute = intent.getIntExtra(
            D4yloNotificationManager.EXTRA_SCHEDULED_MINUTE,
            ScheduleTimeUtils.currentMinuteOfDay()
        )
        val app = context.applicationContext as? D4yloApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = app.container
                val dao = container.database.d4yloDao()
                val routine = dao.getRoutineById(activityId) ?: return@launch
                if (!routine.isEnabled) return@launch

                val prefs = container.preferencesRepository.getPreferencesOnce()
                val nowMillis = System.currentTimeMillis()
                val nowMinute = ScheduleTimeUtils.currentMinuteOfDay(nowMillis)

                val inQuiet = ScheduleTimeUtils.isInQuietHours(
                    minuteOfDay = nowMinute,
                    quietEnabled = prefs.quietHoursEnabled,
                    quietStart = prefs.quietStartMinute,
                    quietEnd = prefs.quietEndMinute
                )

                if (!inQuiet || activityId == com.example.model.ActivityType.SLEEP.id) {
                    val todayEvents = dao.getEventsForActivityOnDay(
                        activityId,
                        ScheduleTimeUtils.dayKey(nowMillis)
                    )
                    val completedCount = todayEvents.count { it.outcome == InteractionOutcome.DONE.name }
                    container.notificationManager.postSmartReminder(
                        routine = routine,
                        completedTodayCount = completedCount,
                        scheduledMinuteOfDay = scheduledMinute,
                        preferences = prefs
                    )
                }

                // Advance to next upcoming slot
                val nextTrigger = ScheduleTimeUtils.nextOccurrenceMillis(
                    routine.scheduledSlots(),
                    nowMillis + 60_000L
                )
                val updated = routine.copy(nextScheduledTriggerMillis = nextTrigger)
                dao.updateRoutine(updated)
                container.scheduler.scheduleRoutine(updated, nowMillis)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
