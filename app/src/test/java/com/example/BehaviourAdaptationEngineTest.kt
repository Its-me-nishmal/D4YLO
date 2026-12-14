package com.example

import com.example.data.local.ActivityRoutineEntity
import com.example.data.local.BehaviourEventEntity
import com.example.data.preferences.D4yloPreferences
import com.example.engine.BehaviourAdaptationEngine
import com.example.model.ActivityType
import com.example.model.AdaptationSensitivity
import com.example.model.AdaptationSource
import com.example.model.InteractionOutcome
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BehaviourAdaptationEngineTest {

    private val engine = BehaviourAdaptationEngine()

    @Test
    fun repeatedLaterSnoozes_autonomouslyShiftReminderForward() {
        val routine = ActivityRoutineEntity.defaultFor(ActivityType.WALKING, enabledOverride = true)
        val prefs = D4yloPreferences(
            globalAutoAdaptEnabled = true,
            snoozeDurationMinutes = 15,
            adaptationSensitivity = AdaptationSensitivity.BALANCED,
            quietHoursEnabled = true
        )
        val history = listOf(
            BehaviourEventEntity(
                activityId = ActivityType.WALKING.id,
                outcome = InteractionOutcome.LATER.name,
                scheduledMinuteOfDay = 780,
                actualMinuteOfDay = 782,
                responseDelayMinutes = 2,
                timestampMillis = 1_000_000L,
                dayKey = "2026-11-28"
            )
        )
        val incoming = BehaviourEventEntity(
            activityId = ActivityType.WALKING.id,
            outcome = InteractionOutcome.LATER.name,
            scheduledMinuteOfDay = 780,
            actualMinuteOfDay = 781,
            responseDelayMinutes = 1,
            timestampMillis = 2_000_000L,
            dayKey = "2026-11-28"
        )

        val result = engine.evaluateInteraction(routine, incoming, history, prefs, nowMillis = 2_000_000L)

        assertNotNull("Expected autonomous adaptation log on repeated snoozes", result.adaptationLog)
        assertEquals(AdaptationSource.AUTONOMOUS, result.updatedRoutine.source())
        assertTrue(result.updatedRoutine.scheduledSlots().contains(795))
        assertEquals(15, result.updatedRoutine.timingShiftMinutes)
    }

    @Test
    fun consecutiveDismissals_onRecurringActivity_relaxCadenceAndLowerPriority() {
        val routine = ActivityRoutineEntity.defaultFor(ActivityType.WATER, enabledOverride = true)
            .copy(consecutiveSkips = 1)
        val prefs = D4yloPreferences(
            globalAutoAdaptEnabled = true,
            adaptationSensitivity = AdaptationSensitivity.BALANCED
        )
        val incoming = BehaviourEventEntity(
            activityId = ActivityType.WATER.id,
            outcome = InteractionOutcome.DISMISS.name,
            scheduledMinuteOfDay = 630,
            actualMinuteOfDay = 635,
            responseDelayMinutes = 5,
            timestampMillis = 3_000_000L,
            dayKey = "2026-11-28"
        )

        val result = engine.evaluateInteraction(routine, incoming, emptyList(), prefs, nowMillis = 3_000_000L)

        assertNotNull(result.adaptationLog)
        assertTrue(result.updatedRoutine.baseIntervalMinutes > routine.baseIntervalMinutes)
        assertTrue(result.updatedRoutine.priority().weight < PriorityTier.HIGH.weight)
    }

    @Test
    fun consistentLateDoneCompletions_driftSlotTowardActualCompletionTime() {
        val routine = ActivityRoutineEntity.defaultFor(ActivityType.READING, enabledOverride = true)
        val prefs = D4yloPreferences(
            globalAutoAdaptEnabled = true,
            quietHoursEnabled = true,
            quietStartMinute = 22 * 60 + 30,
            quietEndMinute = 7 * 60,
            adaptationSensitivity = AdaptationSensitivity.BALANCED
        )
        val history = listOf(
            BehaviourEventEntity(
                activityId = ActivityType.READING.id,
                outcome = InteractionOutcome.DONE.name,
                scheduledMinuteOfDay = 1230,
                actualMinuteOfDay = 1255,
                responseDelayMinutes = 25,
                timestampMillis = 1_000_000L,
                dayKey = "2026-11-27"
            )
        )
        val incoming = BehaviourEventEntity(
            activityId = ActivityType.READING.id,
            outcome = InteractionOutcome.DONE.name,
            scheduledMinuteOfDay = 1230,
            actualMinuteOfDay = 1250,
            responseDelayMinutes = 20,
            timestampMillis = 2_000_000L,
            dayKey = "2026-11-28"
        )

        val result = engine.evaluateInteraction(routine, incoming, history, prefs, nowMillis = 2_000_000L)

        assertNotNull(result.adaptationLog)
        assertTrue(result.updatedRoutine.scheduledSlots().first() > 1230)
        assertEquals(AdaptationSource.AUTONOMOUS, result.updatedRoutine.source())
    }

    @Test
    fun threeStreakCompletions_recoverDampenedPriority() {
        val routine = ActivityRoutineEntity.defaultFor(ActivityType.WATER, enabledOverride = true)
            .copy(
                priorityTier = PriorityTier.LOW.name,
                consecutiveCompletions = 2
            )
        val prefs = D4yloPreferences(globalAutoAdaptEnabled = true)
        val incoming = BehaviourEventEntity(
            activityId = ActivityType.WATER.id,
            outcome = InteractionOutcome.DONE.name,
            scheduledMinuteOfDay = 630,
            actualMinuteOfDay = 631,
            responseDelayMinutes = 1,
            timestampMillis = 4_000_000L,
            dayKey = "2026-11-28"
        )

        val result = engine.evaluateInteraction(routine, incoming, emptyList(), prefs, nowMillis = 4_000_000L)

        assertNotNull(result.adaptationLog)
        assertEquals(PriorityTier.BALANCED, result.updatedRoutine.priority())
        assertEquals(3, result.updatedRoutine.consecutiveCompletions)
    }

    @Test
    fun manualOverride_preventsAutonomousMutation() {
        val routine = ActivityRoutineEntity.defaultFor(ActivityType.MEDITATION, enabledOverride = true)
            .copy(
                adaptationSource = AdaptationSource.MANUAL_OVERRIDE.name,
                isAutoAdaptEnabled = false,
                consecutiveSkips = 3
            )
        val prefs = D4yloPreferences(globalAutoAdaptEnabled = true)
        val incoming = BehaviourEventEntity(
            activityId = ActivityType.MEDITATION.id,
            outcome = InteractionOutcome.DISMISS.name,
            scheduledMinuteOfDay = 495,
            actualMinuteOfDay = 500,
            responseDelayMinutes = 5,
            timestampMillis = 2_000_000L,
            dayKey = "2026-11-28"
        )

        val result = engine.evaluateInteraction(routine, incoming, emptyList(), prefs, nowMillis = 2_000_000L)

        assertNull(result.adaptationLog)
        assertEquals(routine.scheduledMinutesCsv, result.updatedRoutine.scheduledMinutesCsv)
    }

    @Test
    fun quietHoursClamp_respectsOvernightWindowAndGeneratesInsights() {
        assertTrue(ScheduleTimeUtils.isInQuietHours(23 * 60, true, 22 * 60 + 30, 7 * 60))
        assertTrue(ScheduleTimeUtils.isInQuietHours(3 * 60, true, 22 * 60 + 30, 7 * 60))
        assertFalse(ScheduleTimeUtils.isInQuietHours(14 * 60, true, 22 * 60 + 30, 7 * 60))

        val clamped = ScheduleTimeUtils.clampOutsideQuietHours(
            minuteOfDay = 23 * 60 + 15,
            activityId = ActivityType.WATER.id,
            quietEnabled = true,
            quietStart = 22 * 60 + 30,
            quietEnd = 7 * 60
        )
        assertEquals(22 * 60 + 15, clamped)

        val events = listOf(
            BehaviourEventEntity(1, ActivityType.WATER.id, InteractionOutcome.DONE.name, 540, 545, 5, 1000L, "2026-11-28"),
            BehaviourEventEntity(2, ActivityType.WALKING.id, InteractionOutcome.DONE.name, 600, 605, 5, 2000L, "2026-11-28")
        )
        val stats = engine.computeTimeWindowStats(events)
        assertEquals(4, stats.size)
        assertEquals(2, stats.first { it.label == "Morning" }.completions)

        val insights = engine.generateInsights(
            routines = listOf(ActivityRoutineEntity.defaultFor(ActivityType.WATER, enabledOverride = true)),
            recentEvents = events,
            logs = emptyList(),
            preferences = D4yloPreferences()
        )
        assertTrue(insights.isNotEmpty())
        assertTrue(insights.first().title.contains("Morning"))
    }
}
