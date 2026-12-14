package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.D4yloApplication
import com.example.model.ActivityType
import com.example.model.InteractionOutcome
import com.example.model.ScheduleTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getStringExtra(D4yloNotificationManager.EXTRA_ACTIVITY_ID) ?: return
        val scheduledMinute = intent.getIntExtra(
            D4yloNotificationManager.EXTRA_SCHEDULED_MINUTE,
            ScheduleTimeUtils.currentMinuteOfDay()
        )
        val outcome = when (intent.action) {
            D4yloNotificationManager.ACTION_DONE -> InteractionOutcome.DONE
            D4yloNotificationManager.ACTION_LATER -> InteractionOutcome.LATER
            D4yloNotificationManager.ACTION_DISMISS -> InteractionOutcome.DISMISS
            else -> return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? D4yloApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = app.container.repository
                val notifManager = app.container.notificationManager
                notifManager.cancelReminder(activityId)

                val result = repo.recordInteraction(
                    activityId = activityId,
                    outcome = outcome,
                    scheduledMinuteOverride = scheduledMinute
                )

                val type = ActivityType.fromId(activityId)
                if (type != null) {
                    when (outcome) {
                        InteractionOutcome.DONE -> {
                            val adaptNote = result.adaptationLog?.let { " · ${it.deltaBadge}" } ?: ""
                            notifManager.postFeedbackToastNotification(
                                activityType = type,
                                title = "${type.shortTitle} Complete$adaptNote",
                                body = type.completionPraise
                            )
                        }
                        InteractionOutcome.LATER -> {
                            val snoozeMins = app.container.preferencesRepository.getPreferencesOnce().snoozeDurationMinutes
                            notifManager.postFeedbackToastNotification(
                                activityType = type,
                                title = "${type.shortTitle} Snoozed ${snoozeMins}m",
                                body = "D4YLO will nudge you again shortly and learn your timing."
                            )
                        }
                        else -> Unit
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
