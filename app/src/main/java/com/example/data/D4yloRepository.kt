package com.example.data

import com.example.data.local.ActivityRoutineEntity
import com.example.data.local.AdaptationLogEntity
import com.example.data.local.BehaviourEventEntity
import com.example.data.local.D4yloDao
import com.example.data.preferences.D4yloPreferences
import com.example.data.preferences.D4yloPreferencesRepository
import com.example.engine.AdaptationResult
import com.example.engine.BehaviourAdaptationEngine
import com.example.model.ActivityType
import com.example.model.AdaptationSource
import com.example.model.InteractionOutcome
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils
import com.example.notifications.D4yloNotificationManager
import com.example.scheduling.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

class D4yloRepository(
    private val dao: D4yloDao,
    private val preferencesRepository: D4yloPreferencesRepository,
    private val adaptationEngine: BehaviourAdaptationEngine,
    private val scheduler: ReminderScheduler,
    private val notificationManager: D4yloNotificationManager
) {

    val allRoutines: Flow<List<ActivityRoutineEntity>> = dao.observeAllRoutines()
    val recentEvents: Flow<List<BehaviourEventEntity>> = dao.observeRecentEvents(150)
    val adaptationLogs: Flow<List<AdaptationLogEntity>> = dao.observeAdaptationLogs(50)
    val preferencesFlow: Flow<D4yloPreferences> = preferencesRepository.preferencesFlow

    fun observeTodayEvents(dayKey: String = ScheduleTimeUtils.dayKey()): Flow<List<BehaviourEventEntity>> =
        dao.observeEventsForDay(dayKey)

    suspend fun ensureSeeded() {
        val existing = dao.getAllRoutinesOnce()
        if (existing.isEmpty()) {
            val now = System.currentTimeMillis()
            val prefs = preferencesRepository.getPreferencesOnce()
            val defaults = ActivityType.entries.map { type ->
                adaptationEngine.alignWithQuietHours(
                    ActivityRoutineEntity.defaultFor(type, nowMillis = now),
                    prefs,
                    now
                )
            }
            dao.insertRoutines(defaults)
            defaults.filter { it.isEnabled }.forEach { scheduler.scheduleRoutine(it, now) }
        }
    }

    suspend fun completeOnboarding(selectedIds: Set<String>) {
        ensureSeeded()
        val now = System.currentTimeMillis()
        val prefs = preferencesRepository.getPreferencesOnce()
        val routines = dao.getAllRoutinesOnce()
        val updated = routines.map { routine ->
            val enabled = selectedIds.contains(routine.activityId)
            val aligned = adaptationEngine.alignWithQuietHours(
                routine.copy(isEnabled = enabled),
                prefs,
                now
            )
            if (enabled) {
                scheduler.scheduleRoutine(aligned, now)
            } else {
                scheduler.cancelRoutine(aligned.activityId)
            }
            aligned
        }
        dao.insertRoutines(updated)
        preferencesRepository.setOnboardingCompleted(true)
        scheduler.schedulePeriodicReconciliation()
    }

    suspend fun toggleActivityEnabled(activityId: String, enabled: Boolean) {
        val routine = dao.getRoutineById(activityId) ?: return
        val now = System.currentTimeMillis()
        val prefs = preferencesRepository.getPreferencesOnce()
        val updated = adaptationEngine.alignWithQuietHours(
            routine.copy(isEnabled = enabled),
            prefs,
            now
        )
        dao.updateRoutine(updated)
        if (enabled) {
            scheduler.scheduleRoutine(updated, now)
        } else {
            scheduler.cancelRoutine(activityId)
            notificationManager.cancelReminder(activityId)
        }
    }

    suspend fun recordInteraction(
        activityId: String,
        outcome: InteractionOutcome,
        scheduledMinuteOverride: Int? = null,
        responseDelayOverrideMinutes: Int? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AdaptationResult {
        val routine = dao.getRoutineById(activityId)
            ?: ActivityRoutineEntity.defaultFor(
                ActivityType.fromId(activityId) ?: ActivityType.WATER,
                enabledOverride = true,
                nowMillis = nowMillis
            )
        val prefs = preferencesRepository.getPreferencesOnce()
        val nowMinute = ScheduleTimeUtils.currentMinuteOfDay(nowMillis)
        val slots = routine.scheduledSlots()
        val closestScheduledMinute = scheduledMinuteOverride ?: findClosestSlot(slots, nowMinute)
        val delayMinutes = responseDelayOverrideMinutes ?: signedMinuteDifference(closestScheduledMinute, nowMinute)

        val event = BehaviourEventEntity(
            activityId = activityId,
            outcome = outcome.name,
            scheduledMinuteOfDay = closestScheduledMinute,
            actualMinuteOfDay = nowMinute,
            responseDelayMinutes = delayMinutes,
            timestampMillis = nowMillis,
            dayKey = ScheduleTimeUtils.dayKey(nowMillis)
        )
        val history = dao.getRecentEventsForActivity(activityId, 20)
        dao.insertBehaviourEvent(event)

        val result = adaptationEngine.evaluateInteraction(
            routine = routine,
            incomingEvent = event,
            recentHistory = history,
            preferences = prefs,
            nowMillis = nowMillis
        )
        dao.upsertRoutine(result.updatedRoutine)
        result.adaptationLog?.let { dao.insertAdaptationLog(it) }

        if (result.updatedRoutine.isEnabled) {
            if (outcome == InteractionOutcome.LATER) {
                scheduler.scheduleSnooze(activityId, prefs.snoozeDurationMinutes, nowMillis)
            } else {
                scheduler.scheduleRoutine(result.updatedRoutine, nowMillis)
            }
        }
        return result
    }

    suspend fun updateManualSchedule(
        activityId: String,
        slotsMinutes: List<Int>,
        priorityTier: PriorityTier,
        autoAdaptEnabled: Boolean
    ) {
        val routine = dao.getRoutineById(activityId) ?: return
        val now = System.currentTimeMillis()
        val cleanSlots = slotsMinutes.distinct().sorted().ifEmpty { routine.scheduledSlots() }
        val updated = routine.copy(
            scheduledMinutesCsv = ScheduleTimeUtils.toSlotsCsv(cleanSlots),
            dailyTargetCount = cleanSlots.size.coerceAtLeast(1),
            priorityTier = priorityTier.name,
            isAutoAdaptEnabled = autoAdaptEnabled,
            adaptationSource = if (autoAdaptEnabled) AdaptationSource.AUTONOMOUS.name else AdaptationSource.MANUAL_OVERRIDE.name,
            lastAdaptationReason = if (autoAdaptEnabled) {
                "Custom slots saved — Autopilot remains active"
            } else {
                "Manual schedule lock active"
            },
            nextScheduledTriggerMillis = if (routine.isEnabled) {
                ScheduleTimeUtils.nextOccurrenceMillis(cleanSlots, now)
            } else 0L
        )
        dao.updateRoutine(updated)
        if (updated.isEnabled) {
            scheduler.scheduleRoutine(updated, now)
        }
    }

    suspend fun restoreActivityToAutopilot(activityId: String) {
        val type = ActivityType.fromId(activityId) ?: return
        val existing = dao.getRoutineById(activityId)
        val now = System.currentTimeMillis()
        val prefs = preferencesRepository.getPreferencesOnce()
        val restored = adaptationEngine.alignWithQuietHours(
            ActivityRoutineEntity.defaultFor(
                type = type,
                enabledOverride = existing?.isEnabled ?: type.defaultEnabled,
                nowMillis = now
            ),
            prefs,
            now
        )
        dao.upsertRoutine(restored)
        if (restored.isEnabled) {
            scheduler.scheduleRoutine(restored, now)
        }
    }

    suspend fun applyQuietHoursToAllRoutines() {
        val now = System.currentTimeMillis()
        val prefs = preferencesRepository.getPreferencesOnce()
        val routines = dao.getAllRoutinesOnce()
        val aligned = routines.map { adaptationEngine.alignWithQuietHours(it, prefs, now) }
        dao.insertRoutines(aligned)
        aligned.filter { it.isEnabled }.forEach { scheduler.scheduleRoutine(it, now) }
    }

    suspend fun sendLiveTestNotification(activityId: String): Boolean {
        val routine = dao.getRoutineById(activityId) ?: return false
        val prefs = preferencesRepository.getPreferencesOnce()
        val now = System.currentTimeMillis()
        val todayEvents = dao.getEventsForActivityOnDay(activityId, ScheduleTimeUtils.dayKey(now))
        val doneToday = todayEvents.count { it.outcome == InteractionOutcome.DONE.name }
        val scheduledSlot = routine.scheduledSlots().firstOrNull() ?: ScheduleTimeUtils.currentMinuteOfDay(now)
        return notificationManager.postSmartReminder(
            routine = routine,
            completedTodayCount = doneToday,
            scheduledMinuteOfDay = scheduledSlot,
            preferences = prefs
        )
    }

    /**
     * Reconciles all active routines: detects overdue un-acted cues from earlier today
     * as SKIPPED so missed reminders genuinely inform autonomous adaptation, and refreshes alarms.
     */
    suspend fun reconcileRoutinesAndMissedCues(nowMillis: Long = System.currentTimeMillis()) {
        ensureSeeded()
        val prefs = preferencesRepository.getPreferencesOnce()
        val nowMinute = ScheduleTimeUtils.currentMinuteOfDay(nowMillis)
        val todayKey = ScheduleTimeUtils.dayKey(nowMillis)
        val enabled = dao.getEnabledRoutinesOnce()

        for (routine in enabled) {
            val todayEvents = dao.getEventsForActivityOnDay(routine.activityId, todayKey)
            val overdueSlots = routine.scheduledSlots().filter { slot ->
                slot < nowMinute - 45 &&
                    todayEvents.none { abs(it.scheduledMinuteOfDay - slot) <= 35 }
            }
            var workingRoutine = routine
            // Record at most 1 missed slot per reconciliation pass to avoid sudden jumps
            overdueSlots.lastOrNull()?.let { missedSlot ->
                val result = recordInteraction(
                    activityId = routine.activityId,
                    outcome = InteractionOutcome.SKIPPED,
                    scheduledMinuteOverride = missedSlot,
                    responseDelayOverrideMinutes = 60,
                    nowMillis = nowMillis
                )
                workingRoutine = result.updatedRoutine
            }

            val aligned = adaptationEngine.alignWithQuietHours(workingRoutine, prefs, nowMillis)
            dao.updateRoutine(aligned)
            scheduler.scheduleRoutine(aligned, nowMillis)
        }
    }

    suspend fun resetAllLearningData() {
        val now = System.currentTimeMillis()
        val prefs = preferencesRepository.getPreferencesOnce()
        val existingEnabled = dao.getAllRoutinesOnce().associate { it.activityId to it.isEnabled }
        dao.clearBehaviourEvents()
        dao.clearAdaptationLogs()
        val resetRoutines = ActivityType.entries.map { type ->
            val keepEnabled = existingEnabled[type.id] ?: type.defaultEnabled
            adaptationEngine.alignWithQuietHours(
                ActivityRoutineEntity.defaultFor(type, enabledOverride = keepEnabled, nowMillis = now),
                prefs,
                now
            )
        }
        dao.insertRoutines(resetRoutines)
        resetRoutines.forEach {
            if (it.isEnabled) scheduler.scheduleRoutine(it, now) else scheduler.cancelRoutine(it.activityId)
        }
    }

    private fun findClosestSlot(slots: List<Int>, nowMinute: Int): Int {
        if (slots.isEmpty()) return nowMinute
        return slots.minByOrNull { slot ->
            val diff = abs(slot - nowMinute)
            minOf(diff, 1440 - diff)
        } ?: nowMinute
    }

    private fun signedMinuteDifference(scheduledMinute: Int, actualMinute: Int): Int {
        var diff = actualMinute - scheduledMinute
        if (diff > 720) diff -= 1440
        if (diff < -720) diff += 1440
        return diff.coerceIn(-120, 120)
    }
}
