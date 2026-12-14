package com.example.engine

import com.example.data.local.ActivityRoutineEntity
import com.example.data.local.AdaptationLogEntity
import com.example.data.local.BehaviourEventEntity
import com.example.data.preferences.D4yloPreferences
import com.example.model.ActivityType
import com.example.model.AdaptationSource
import com.example.model.InteractionOutcome
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils
import kotlin.math.abs
import kotlin.math.roundToInt

data class AdaptationResult(
    val updatedRoutine: ActivityRoutineEntity,
    val adaptationLog: AdaptationLogEntity?
)

data class RoutineInsight(
    val id: String,
    val title: String,
    val detail: String,
    val badge: String,
    val activityId: String? = null
)

data class TimeWindowStat(
    val label: String,
    val completions: Int,
    val totalInteractions: Int
) {
    val ratio: Float
        get() = if (totalInteractions == 0) 0f else completions.toFloat() / totalInteractions.toFloat()
}

/**
 * Pure, deterministic local rule-based autonomous behaviour-learning engine.
 *
 * Continuously observes user interactions (Done, Later, Dismiss, Skipped),
 * completion timing drift, and streaks — silently adapting reminder timing,
 * cadence/frequency, and priority without interrupting the user for approvals.
 */
class BehaviourAdaptationEngine {

    fun evaluateInteraction(
        routine: ActivityRoutineEntity,
        incomingEvent: BehaviourEventEntity,
        recentHistory: List<BehaviourEventEntity>,
        preferences: D4yloPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): AdaptationResult {
        val outcome = InteractionOutcome.entries.firstOrNull { it.name == incomingEvent.outcome }
            ?: InteractionOutcome.DONE
        val activityType = routine.activityType()
        val combinedHistory = (listOf(incomingEvent) + recentHistory).take(16)

        val newConsecutiveCompletions = when (outcome) {
            InteractionOutcome.DONE -> routine.consecutiveCompletions + 1
            else -> 0
        }
        val newConsecutiveSkips = when (outcome) {
            InteractionOutcome.DISMISS, InteractionOutcome.SKIPPED -> routine.consecutiveSkips + 1
            InteractionOutcome.DONE -> 0
            InteractionOutcome.LATER -> routine.consecutiveSkips
        }

        // Confidence rises as D4YLO observes more consistent interactions
        val confidenceDelta = when (outcome) {
            InteractionOutcome.DONE -> 0.08f
            InteractionOutcome.LATER -> 0.04f
            InteractionOutcome.DISMISS -> 0.03f
            InteractionOutcome.SKIPPED -> 0.02f
        }
        val newConfidence = (routine.confidenceScore + confidenceDelta).coerceIn(0.15f, 0.98f)

        val currentSlots = routine.scheduledSlots().ifEmpty {
            activityType?.defaultSlotsMinutes ?: listOf(9 * 60)
        }

        // Respect global and per-activity auto-adapt toggles
        val shouldAutoAdapt = preferences.globalAutoAdaptEnabled &&
            routine.isAutoAdaptEnabled &&
            routine.source() != AdaptationSource.MANUAL_OVERRIDE

        if (!shouldAutoAdapt) {
            val passiveRoutine = routine.copy(
                confidenceScore = newConfidence,
                consecutiveCompletions = newConsecutiveCompletions,
                consecutiveSkips = newConsecutiveSkips,
                nextScheduledTriggerMillis = if (routine.isEnabled) {
                    ScheduleTimeUtils.nextOccurrenceMillis(currentSlots, nowMillis)
                } else 0L
            )
            return AdaptationResult(passiveRoutine, null)
        }

        val sensitivity = preferences.adaptationSensitivity
        val previousLabel = routine.summaryScheduleLabel()
        var adaptedSlots = currentSlots.toMutableList()
        var adaptedInterval = routine.baseIntervalMinutes
        var adaptedTarget = routine.dailyTargetCount
        var adaptedPriority = routine.priority()
        var timingShiftDelta = 0
        var adaptationReason: String? = null
        var deltaBadge: String? = null

        val targetSlotIndex = findClosestSlotIndex(adaptedSlots, incomingEvent.scheduledMinuteOfDay)

        when (outcome) {
            InteractionOutcome.DONE -> {
                // 1. Observe natural completion timing drift across recent DONE events
                val recentDone = combinedHistory
                    .filter { it.outcome == InteractionOutcome.DONE.name }
                    .take(5)

                if (recentDone.size >= sensitivity.triggerThreshold) {
                    val avgDelay = recentDone.map { it.responseDelayMinutes }.average()
                    if (abs(avgDelay) >= 10.0) {
                        val rawShift = (avgDelay * 0.65 * sensitivity.stepMultiplier).roundToInt()
                            .coerceIn(-30, 30)
                        if (abs(rawShift) >= 5) {
                            val oldSlot = adaptedSlots[targetSlotIndex]
                            val shifted = ScheduleTimeUtils.clampOutsideQuietHours(
                                minuteOfDay = oldSlot + rawShift,
                                activityId = routine.activityId,
                                quietEnabled = preferences.quietHoursEnabled,
                                quietStart = preferences.quietStartMinute,
                                quietEnd = preferences.quietEndMinute
                            )
                            if (shifted != oldSlot) {
                                adaptedSlots[targetSlotIndex] = shifted
                                timingShiftDelta = shifted - oldSlot
                                val sign = if (timingShiftDelta > 0) "+" else ""
                                deltaBadge = "${sign}${timingShiftDelta}m timing"
                                adaptationReason = "Shifted ${activityType?.shortTitle ?: routine.activityId} to ${ScheduleTimeUtils.formatMinuteOfDay(shifted)} to match your natural completion rhythm"
                            }
                        }
                    }
                }

                // 2. Strong streak elevates a previously dampened priority or restores confidence
                if (adaptationReason == null && newConsecutiveCompletions >= 3) {
                    val defaultPriority = activityType?.defaultPriority ?: PriorityTier.BALANCED
                    if (adaptedPriority.weight < defaultPriority.weight) {
                        adaptedPriority = adaptedPriority.stepUp()
                        deltaBadge = "Priority ↑"
                        adaptationReason = "Elevated priority to ${adaptedPriority.label} after ${newConsecutiveCompletions} consistent completions"
                    }
                }
            }

            InteractionOutcome.LATER -> {
                // Observe repeated snoozes — shift slot forward so future reminders land when user is ready
                val recentSnoozes = combinedHistory
                    .take(5)
                    .count { it.outcome == InteractionOutcome.LATER.name }

                if (recentSnoozes >= sensitivity.triggerThreshold) {
                    val snoozeShift = (preferences.snoozeDurationMinutes * sensitivity.stepMultiplier)
                        .roundToInt()
                        .coerceIn(10, 35)
                    val oldSlot = adaptedSlots[targetSlotIndex]
                    val shifted = ScheduleTimeUtils.clampOutsideQuietHours(
                        minuteOfDay = oldSlot + snoozeShift,
                        activityId = routine.activityId,
                        quietEnabled = preferences.quietHoursEnabled,
                        quietStart = preferences.quietStartMinute,
                        quietEnd = preferences.quietEndMinute
                    )
                    if (shifted != oldSlot) {
                        adaptedSlots[targetSlotIndex] = shifted
                        timingShiftDelta = shifted - oldSlot
                        deltaBadge = "+${abs(timingShiftDelta)}m snooze-fit"
                        adaptationReason = "Moved reminder to ${ScheduleTimeUtils.formatMinuteOfDay(shifted)} after repeated snoozes"
                    }
                }
            }

            InteractionOutcome.DISMISS, InteractionOutcome.SKIPPED -> {
                // Fatigue protection: relax cadence, shift away from busy slots, and lower friction
                val recentFriction = combinedHistory
                    .take(5)
                    .count {
                        it.outcome == InteractionOutcome.DISMISS.name ||
                            it.outcome == InteractionOutcome.SKIPPED.name
                    }

                if (newConsecutiveSkips >= sensitivity.triggerThreshold || recentFriction >= sensitivity.triggerThreshold + 1) {
                    val minTarget = activityType?.minDailyTarget ?: 1
                    if (adaptedInterval > 0 && adaptedSlots.size > minTarget) {
                        // Recurring activity: stretch interval and trim 1 noisy slot
                        val newInterval = (adaptedInterval + (20 * sensitivity.stepMultiplier).roundToInt())
                            .coerceAtMost(210)
                        val startSlot = adaptedSlots.first()
                        val endSlot = adaptedSlots.last()
                        val rebuilt = rebuildRecurringSlots(
                            startMinute = startSlot,
                            endMinute = endSlot,
                            intervalMinutes = newInterval,
                            minCount = minTarget,
                            maxCount = (adaptedSlots.size - 1).coerceAtLeast(minTarget),
                            activityId = routine.activityId,
                            preferences = preferences
                        )
                        adaptedSlots = rebuilt.toMutableList()
                        adaptedInterval = newInterval
                        adaptedTarget = adaptedSlots.size
                        adaptedPriority = adaptedPriority.stepDown()
                        deltaBadge = "Cadence ${newInterval}m"
                        adaptationReason = "Relaxed cadence to every ${newInterval}m to prevent alert fatigue"
                    } else {
                        // Single/fixed slot: shift by +25m away from conflict window & ease priority
                        val oldSlot = adaptedSlots[targetSlotIndex]
                        val shift = (25 * sensitivity.stepMultiplier).roundToInt().coerceIn(15, 40)
                        val shifted = ScheduleTimeUtils.clampOutsideQuietHours(
                            minuteOfDay = oldSlot + shift,
                            activityId = routine.activityId,
                            quietEnabled = preferences.quietHoursEnabled,
                            quietStart = preferences.quietStartMinute,
                            quietEnd = preferences.quietEndMinute
                        )
                        adaptedSlots[targetSlotIndex] = shifted
                        timingShiftDelta = shifted - oldSlot
                        adaptedPriority = adaptedPriority.stepDown()
                        deltaBadge = if (timingShiftDelta != 0) "Shift +${abs(timingShiftDelta)}m" else "Priority ↓"
                        adaptationReason = "Eased priority to ${adaptedPriority.label} and shifted to ${ScheduleTimeUtils.formatMinuteOfDay(shifted)} after skipped cues"
                    }
                }
            }
        }

        val cleanedSlots = adaptedSlots
            .map {
                ScheduleTimeUtils.clampOutsideQuietHours(
                    minuteOfDay = it,
                    activityId = routine.activityId,
                    quietEnabled = preferences.quietHoursEnabled,
                    quietStart = preferences.quietStartMinute,
                    quietEnd = preferences.quietEndMinute
                )
            }
            .distinct()
            .sorted()

        val nextTrigger = if (routine.isEnabled) {
            if (outcome == InteractionOutcome.LATER) {
                nowMillis + preferences.snoozeDurationMinutes * 60_000L
            } else {
                ScheduleTimeUtils.nextOccurrenceMillis(cleanedSlots, nowMillis)
            }
        } else {
            0L
        }

        val didAdapt = adaptationReason != null && deltaBadge != null
        val updatedRoutine = routine.copy(
            scheduledMinutesCsv = ScheduleTimeUtils.toSlotsCsv(cleanedSlots),
            baseIntervalMinutes = adaptedInterval,
            dailyTargetCount = adaptedTarget.coerceAtLeast(cleanedSlots.size.coerceAtLeast(1)),
            priorityTier = adaptedPriority.name,
            adaptationSource = if (didAdapt) AdaptationSource.AUTONOMOUS.name else routine.adaptationSource,
            confidenceScore = newConfidence,
            timingShiftMinutes = routine.timingShiftMinutes + timingShiftDelta,
            consecutiveCompletions = newConsecutiveCompletions,
            consecutiveSkips = newConsecutiveSkips,
            lastAdaptedAtMillis = if (didAdapt) nowMillis else routine.lastAdaptedAtMillis,
            lastAdaptationReason = adaptationReason ?: routine.lastAdaptationReason,
            nextScheduledTriggerMillis = nextTrigger
        )

        val log = if (didAdapt) {
            AdaptationLogEntity(
                activityId = routine.activityId,
                summary = adaptationReason!!,
                previousScheduleLabel = previousLabel,
                newScheduleLabel = updatedRoutine.summaryScheduleLabel(),
                deltaBadge = deltaBadge!!,
                timestampMillis = nowMillis
            )
        } else {
            null
        }

        return AdaptationResult(updatedRoutine, log)
    }

    /**
     * Applies quiet hours clamping across a routine whenever the user updates Quiet Hours.
     */
    fun alignWithQuietHours(
        routine: ActivityRoutineEntity,
        preferences: D4yloPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): ActivityRoutineEntity {
        val slots = routine.scheduledSlots()
        if (slots.isEmpty()) return routine
        val clamped = slots.map {
            ScheduleTimeUtils.clampOutsideQuietHours(
                minuteOfDay = it,
                activityId = routine.activityId,
                quietEnabled = preferences.quietHoursEnabled,
                quietStart = preferences.quietStartMinute,
                quietEnd = preferences.quietEndMinute
            )
        }.distinct().sorted()
        return routine.copy(
            scheduledMinutesCsv = ScheduleTimeUtils.toSlotsCsv(clamped),
            nextScheduledTriggerMillis = if (routine.isEnabled) {
                ScheduleTimeUtils.nextOccurrenceMillis(clamped, nowMillis)
            } else 0L
        )
    }

    fun generateInsights(
        routines: List<ActivityRoutineEntity>,
        recentEvents: List<BehaviourEventEntity>,
        logs: List<AdaptationLogEntity>,
        preferences: D4yloPreferences
    ): List<RoutineInsight> {
        val insights = mutableListOf<RoutineInsight>()
        val enabled = routines.filter { it.isEnabled }

        // 1. Most recent autonomous adaptation insight
        logs.firstOrNull()?.let { latest ->
            val name = ActivityType.fromId(latest.activityId)?.displayName ?: latest.activityId
            insights += RoutineInsight(
                id = "latest_adapt_${latest.id}",
                title = "Autopilot tuned $name",
                detail = latest.summary,
                badge = latest.deltaBadge,
                activityId = latest.activityId
            )
        }

        // 2. Peak performance window derived from DONE events
        val windowStats = computeTimeWindowStats(recentEvents)
        val bestWindow = windowStats.filter { it.completions > 0 }.maxByOrNull { it.completions }
        if (bestWindow != null) {
            val pct = (bestWindow.ratio * 100).roundToInt()
            insights += RoutineInsight(
                id = "peak_window",
                title = "Peak rhythm in the ${bestWindow.label}",
                detail = "${bestWindow.completions} completed routines (${pct}% response rate). D4YLO prioritizes higher-impact cues here.",
                badge = "${pct}% fit"
            )
        }

        // 3. Fatigue / friction awareness
        val highSkipRoutine = enabled.maxByOrNull { it.consecutiveSkips }
        if (highSkipRoutine != null && highSkipRoutine.consecutiveSkips >= 2) {
            val name = highSkipRoutine.activityType()?.displayName ?: highSkipRoutine.activityId
            insights += RoutineInsight(
                id = "friction_${highSkipRoutine.activityId}",
                title = "Lowering friction on $name",
                detail = "Detected ${highSkipRoutine.consecutiveSkips} recent skips. D4YLO is spacing out cues to protect your focus.",
                badge = "Adaptive",
                activityId = highSkipRoutine.activityId
            )
        }

        // 4. Quiet hours & baseline summary when data is fresh
        if (insights.isEmpty()) {
            val avgConfidence = if (enabled.isEmpty()) 25 else {
                (enabled.map { it.confidenceScore }.average() * 100).roundToInt()
            }
            val quietLabel = if (preferences.quietHoursEnabled) {
                "Quiet Hours shield active ${ScheduleTimeUtils.formatMinuteOfDay(preferences.quietStartMinute)}–${ScheduleTimeUtils.formatMinuteOfDay(preferences.quietEndMinute)}."
            } else {
                "Quiet Hours are off — routines adapt freely across your day."
            }
            insights += RoutineInsight(
                id = "baseline_learning",
                title = "Calibrating your daily cadence",
                detail = "Respond with Done, Later, or Dismiss on any cue and D4YLO will silently refine your timing. $quietLabel",
                badge = "${avgConfidence}% model"
            )
        }

        return insights.take(4)
    }

    fun computeTimeWindowStats(events: List<BehaviourEventEntity>): List<TimeWindowStat> {
        val windows = listOf(
            "Morning" to (5 * 60 until 12 * 60),
            "Midday" to (12 * 60 until 16 * 60),
            "Afternoon" to (16 * 60 until 20 * 60),
            "Evening" to (20 * 60 until 24 * 60)
        )
        return windows.map { (label, range) ->
            val inWindow = events.filter { it.actualMinuteOfDay in range }
            val done = inWindow.count { it.outcome == InteractionOutcome.DONE.name }
            TimeWindowStat(
                label = label,
                completions = done,
                totalInteractions = inWindow.size
            )
        }
    }

    private fun findClosestSlotIndex(slots: List<Int>, targetMinute: Int): Int {
        if (slots.isEmpty()) return 0
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        slots.forEachIndexed { index, slot ->
            val diff = abs(slot - targetMinute)
            val circularDist = minOf(diff, 1440 - diff)
            if (circularDist < bestDist) {
                bestDist = circularDist
                bestIdx = index
            }
        }
        return bestIdx
    }

    private fun rebuildRecurringSlots(
        startMinute: Int,
        endMinute: Int,
        intervalMinutes: Int,
        minCount: Int,
        maxCount: Int,
        activityId: String,
        preferences: D4yloPreferences
    ): List<Int> {
        val result = mutableListOf<Int>()
        var cursor = startMinute
        val safeEnd = if (endMinute <= startMinute) startMinute + intervalMinutes * minCount else endMinute
        while (cursor <= safeEnd && result.size < maxCount) {
            result += ScheduleTimeUtils.clampOutsideQuietHours(
                minuteOfDay = cursor,
                activityId = activityId,
                quietEnabled = preferences.quietHoursEnabled,
                quietStart = preferences.quietStartMinute,
                quietEnd = preferences.quietEndMinute
            )
            cursor += intervalMinutes
        }
        while (result.size < minCount) {
            result += ScheduleTimeUtils.clampOutsideQuietHours(
                minuteOfDay = (result.lastOrNull() ?: startMinute) + intervalMinutes,
                activityId = activityId,
                quietEnabled = preferences.quietHoursEnabled,
                quietStart = preferences.quietStartMinute,
                quietEnd = preferences.quietEndMinute
            )
        }
        return result.distinct().sorted()
    }
}
