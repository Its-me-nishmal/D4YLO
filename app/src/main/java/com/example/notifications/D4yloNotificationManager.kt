package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ActivityRoutineEntity
import com.example.data.preferences.D4yloPreferences
import com.example.model.ActivityCategory
import com.example.model.ActivityType
import com.example.model.AdaptationSource
import com.example.model.ScheduleTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class NotificationCompatibilityReport(
    val sdkInt: Int,
    val deviceLabel: String,
    val postPermissionGranted: Boolean,
    val notificationsEnabled: Boolean,
    val exactAlarmsAvailable: Boolean,
    val customRemoteViewsActive: Boolean
)

class D4yloNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_CUE_WATER = "d4ylo_cue_water_v2"
        const val CHANNEL_CUE_RESTORE = "d4ylo_cue_restore_v2"
        const val CHANNEL_CUE_MOVEMENT = "d4ylo_cue_movement_v2"
        const val CHANNEL_CUE_FOCUS = "d4ylo_cue_focus_v2"
        const val CHANNEL_FEEDBACK = "d4ylo_feedback_v2"

        const val EXTRA_ACTIVITY_ID = "extra_activity_id"
        const val EXTRA_SCHEDULED_MINUTE = "extra_scheduled_minute"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_OPEN_ACTIVITY_ID = "extra_open_activity_id"

        const val ACTION_DONE = "com.example.d4ylo.ACTION_DONE"
        const val ACTION_LATER = "com.example.d4ylo.ACTION_LATER"
        const val ACTION_DISMISS = "com.example.d4ylo.ACTION_DISMISS"

        private const val TOTAL_LIFECYCLE_MS = 10_000L
        private const val COMPACT_INTRO_MS = 1_800L
    }

    private val sequenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeSequences = ConcurrentHashMap<String, Job>()

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_CUE_WATER,
                "Water Nudges",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Liquid droplet chime for hydration cues."
                setSound(rawSoundUri(R.raw.sfx_water), audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 55, 45, 55)
            },
            NotificationChannel(
                CHANNEL_CUE_RESTORE,
                "Calm & Sleep Nudges",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Warm singing-bowl tone for meditation, sleep, and reflection."
                setSound(rawSoundUri(R.raw.sfx_restore), audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 70)
            },
            NotificationChannel(
                CHANNEL_CUE_MOVEMENT,
                "Movement Nudges",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Upbeat pulse chime for walking, exercise, and stretching."
                setSound(rawSoundUri(R.raw.sfx_movement), audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 60, 40, 60)
            },
            NotificationChannel(
                CHANNEL_CUE_FOCUS,
                "Focus & Break Nudges",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Crystalline chime for screen breaks and deep reading."
                setSound(rawSoundUri(R.raw.sfx_focus), audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 50)
            },
            NotificationChannel(
                CHANNEL_FEEDBACK,
                context.getString(R.string.channel_feedback_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_feedback_desc)
                setSound(null, null)
                enableVibration(false)
            }
        )

        nm.createNotificationChannels(channels)
    }

    fun getCompatibilityReport(preferences: D4yloPreferences): NotificationCompatibilityReport {
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }
        val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        return NotificationCompatibilityReport(
            sdkInt = Build.VERSION.SDK_INT,
            deviceLabel = device.trim(),
            postPermissionGranted = postGranted,
            notificationsEnabled = enabled,
            exactAlarmsAvailable = exactAllowed,
            customRemoteViewsActive = preferences.smartCompactStyleEnabled
        )
    }

    fun canPostNotifications(): Boolean {
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return postGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notificationIdFor(activityId: String): Int =
        4000 + (activityId.hashCode() and 0x0FFF)

    /**
     * Launches D4YLO's 10-second Dynamic Island inspired notification sequence:
     * 0.0s -> Compact Small Pill + activity-specific custom sound effect + frame 0
     * 1.8s -> Silent auto-update into Expanded Card (quick actions + frame 1)
     * 4.5s & 7.2s -> Silent animated visual box frame pulses (frames 2 & 3)
     * 10.0s -> Auto-dismiss cleanly via timeout & cancellation
     */
    @SuppressLint("MissingPermission")
    fun postSmartReminder(
        routine: ActivityRoutineEntity,
        completedTodayCount: Int,
        scheduledMinuteOfDay: Int,
        preferences: D4yloPreferences
    ): Boolean {
        ensureChannels()
        if (!canPostNotifications()) return false
        val activityType = routine.activityType() ?: return false

        // Cancel any previous running animation lifecycle for this activity
        activeSequences.remove(routine.activityId)?.cancel()

        // Step 0 (t = 0s): Compact Small Pill with custom sound alert
        postPhaseNotification(
            routine = routine,
            activityType = activityType,
            completedTodayCount = completedTodayCount,
            scheduledMinuteOfDay = scheduledMinuteOfDay,
            preferences = preferences,
            autoExpandedStage = false,
            frameIndex = 0,
            silentUpdate = false,
            timeoutRemainingMs = TOTAL_LIFECYCLE_MS + 600L
        )

        // Schedule timed auto-expand + animated visual pulses + 10s auto-dismiss
        val job = sequenceScope.launch {
            delay(COMPACT_INTRO_MS)
            // Step 1 (t = 1.8s): Auto-Expanded card promoted as primary view silently
            postPhaseNotification(
                routine = routine,
                activityType = activityType,
                completedTodayCount = completedTodayCount,
                scheduledMinuteOfDay = scheduledMinuteOfDay,
                preferences = preferences,
                autoExpandedStage = true,
                frameIndex = 1,
                silentUpdate = true,
                timeoutRemainingMs = TOTAL_LIFECYCLE_MS - COMPACT_INTRO_MS + 400L
            )

            // Step 2 (t = 4.5s): Visual animation pulse frame 2
            delay(2_700L)
            postPhaseNotification(
                routine = routine,
                activityType = activityType,
                completedTodayCount = completedTodayCount,
                scheduledMinuteOfDay = scheduledMinuteOfDay,
                preferences = preferences,
                autoExpandedStage = true,
                frameIndex = 2,
                silentUpdate = true,
                timeoutRemainingMs = 5_800L
            )

            // Step 3 (t = 7.2s): Visual animation pulse frame 3
            delay(2_700L)
            postPhaseNotification(
                routine = routine,
                activityType = activityType,
                completedTodayCount = completedTodayCount,
                scheduledMinuteOfDay = scheduledMinuteOfDay,
                preferences = preferences,
                autoExpandedStage = true,
                frameIndex = 3,
                silentUpdate = true,
                timeoutRemainingMs = 3_000L
            )

            // Final cleanup at ~10.0s
            delay(2_800L)
            NotificationManagerCompat.from(context).cancel(notificationIdFor(routine.activityId))
            activeSequences.remove(routine.activityId)
        }
        activeSequences[routine.activityId] = job
        return true
    }

    @SuppressLint("MissingPermission")
    private fun postPhaseNotification(
        routine: ActivityRoutineEntity,
        activityType: ActivityType,
        completedTodayCount: Int,
        scheduledMinuteOfDay: Int,
        preferences: D4yloPreferences,
        autoExpandedStage: Boolean,
        frameIndex: Int,
        silentUpdate: Boolean,
        timeoutRemainingMs: Long
    ) {
        if (!canPostNotifications()) return
        val notifId = notificationIdFor(routine.activityId)
        val channelId = channelFor(activityType)
        val targetCount = routine.dailyTargetCount.coerceAtLeast(1)
        val progressPercent = ((completedTodayCount.toFloat() / targetCount.toFloat()) * 100f)
            .toInt()
            .coerceIn(0, 100)

        val statusBadge = when {
            routine.source() == AdaptationSource.AUTONOMOUS && routine.timingShiftMinutes != 0 -> {
                val sign = if (routine.timingShiftMinutes > 0) "+" else ""
                "AUTO ${sign}${routine.timingShiftMinutes}m"
            }
            routine.source() == AdaptationSource.AUTONOMOUS -> "AUTO"
            else -> "$completedTodayCount/$targetCount"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ACTIVITY_ID, routine.activityId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val donePi = buildActionPendingIntent(ACTION_DONE, routine.activityId, scheduledMinuteOfDay, notifId, 1)
        val laterPi = buildActionPendingIntent(ACTION_LATER, routine.activityId, scheduledMinuteOfDay, notifId, 2)
        val dismissPi = buildActionPendingIntent(ACTION_DISMISS, routine.activityId, scheduledMinuteOfDay, notifId, 3)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_d4ylo)
            .setColor(activityType.accentColorArgb.toInt())
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(timeoutRemainingMs.coerceAtLeast(1_500L))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentTitle("${activityType.shortTitle} · ${ScheduleTimeUtils.formatMinuteOfDay(scheduledMinuteOfDay)}")
            .setContentText(activityType.nudgePrompt)

        if (silentUpdate || !preferences.notificationSoundEnabled) {
            builder.setSilent(true)
        } else {
            builder.setSound(rawSoundUri(D4yloSoundPlayer.rawResFor(activityType)))
        }
        if (!silentUpdate && preferences.notificationVibrationEnabled) {
            builder.setVibrate(longArrayOf(0, 55, 45, 55))
        }

        if (preferences.smartCompactStyleEnabled) {
            val visualBitmap = NotificationVisualRenderer.renderFrame(
                activityType = activityType,
                frameIndex = frameIndex,
                sizePx = if (autoExpandedStage) 150 else 108
            )

            val compactViews = RemoteViews(context.packageName, R.layout.notification_d4ylo_compact).apply {
                setImageViewBitmap(R.id.notif_compact_visual, visualBitmap)
                setTextViewText(R.id.notif_compact_title, "${activityType.shortTitle} · ${activityType.displayName}")
                setTextViewText(R.id.notif_compact_subtitle, activityType.nudgePrompt)
                setTextViewText(R.id.notif_compact_badge, statusBadge)
            }

            val expandedViews = RemoteViews(context.packageName, R.layout.notification_d4ylo_expanded).apply {
                setImageViewBitmap(R.id.notif_expanded_visual, visualBitmap)
                setTextViewText(R.id.notif_expanded_title, "${activityType.shortTitle} · ${activityType.displayName}")
                setTextViewText(
                    R.id.notif_expanded_meta,
                    "${ScheduleTimeUtils.formatMinuteOfDay(scheduledMinuteOfDay)} · $completedTodayCount of $targetCount today"
                )
                setTextViewText(R.id.notif_expanded_badge, statusBadge)
                setTextViewText(R.id.notif_expanded_message, activityType.nudgePrompt)
                setProgressBar(R.id.notif_expanded_progress, 100, progressPercent, false)
                setTextViewText(R.id.notif_btn_later, "Later ${preferences.snoozeDurationMinutes}m")
                setOnClickPendingIntent(R.id.notif_btn_done, donePi)
                setOnClickPendingIntent(R.id.notif_btn_later, laterPi)
                setOnClickPendingIntent(R.id.notif_btn_dismiss, dismissPi)
            }

            builder
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomBigContentView(expandedViews)

            if (autoExpandedStage) {
                // Promote expanded interactive card directly into the active heads-up & content view
                builder
                    .setCustomContentView(expandedViews)
                    .setCustomHeadsUpContentView(expandedViews)
            } else {
                // First ~1.8s: sleek compact small pill
                builder
                    .setCustomContentView(compactViews)
                    .setCustomHeadsUpContentView(compactViews)
            }
        } else {
            builder
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("${activityType.nudgePrompt}\n$completedTodayCount/$targetCount today · $statusBadge")
                )
                .addAction(0, context.getString(R.string.action_done), donePi)
                .addAction(0, "Later ${preferences.snoozeDurationMinutes}m", laterPi)
                .addAction(0, context.getString(R.string.action_dismiss), dismissPi)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun postFeedbackToastNotification(
        activityType: ActivityType,
        title: String,
        body: String
    ) {
        ensureChannels()
        if (!canPostNotifications()) return
        val feedbackId = 8000 + (activityType.id.hashCode() and 0x0FFF)
        val notification = NotificationCompat.Builder(context, CHANNEL_FEEDBACK)
            .setSmallIcon(R.drawable.ic_stat_d4ylo)
            .setColor(activityType.accentColorArgb.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(3_000L)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        NotificationManagerCompat.from(context).notify(feedbackId, notification)
    }

    fun cancelReminder(activityId: String) {
        activeSequences.remove(activityId)?.cancel()
        NotificationManagerCompat.from(context).cancel(notificationIdFor(activityId))
    }

    private fun channelFor(type: ActivityType): String = when {
        type == ActivityType.WATER -> CHANNEL_CUE_WATER
        type.category == ActivityCategory.RESTORE -> CHANNEL_CUE_RESTORE
        type.category == ActivityCategory.MOVEMENT || type == ActivityType.SUNLIGHT -> CHANNEL_CUE_MOVEMENT
        else -> CHANNEL_CUE_FOCUS
    }

    private fun rawSoundUri(rawResId: Int): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$rawResId")

    private fun buildActionPendingIntent(
        action: String,
        activityId: String,
        scheduledMinute: Int,
        notifId: Int,
        salt: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ACTIVITY_ID, activityId)
            putExtra(EXTRA_SCHEDULED_MINUTE, scheduledMinute)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            notifId * 10 + salt,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
