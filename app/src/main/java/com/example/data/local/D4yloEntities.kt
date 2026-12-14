package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.ActivityType
import com.example.model.AdaptationSource
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils

@Entity(tableName = "activity_routines")
data class ActivityRoutineEntity(
    @PrimaryKey val activityId: String,
    val isEnabled: Boolean,
    val scheduledMinutesCsv: String,
    val baseIntervalMinutes: Int,
    val dailyTargetCount: Int,
    val priorityTier: String,
    val adaptationSource: String,
    val isAutoAdaptEnabled: Boolean = true,
    val confidenceScore: Float = 0.25f,
    val timingShiftMinutes: Int = 0,
    val consecutiveSkips: Int = 0,
    val consecutiveCompletions: Int = 0,
    val lastAdaptedAtMillis: Long = 0L,
    val lastAdaptationReason: String = "Default baseline schedule active",
    val nextScheduledTriggerMillis: Long = 0L
) {
    fun scheduledSlots(): List<Int> = ScheduleTimeUtils.parseSlotsCsv(scheduledMinutesCsv)

    fun priority(): PriorityTier = PriorityTier.fromName(priorityTier)

    fun source(): AdaptationSource = AdaptationSource.fromName(adaptationSource)

    fun activityType(): ActivityType? = ActivityType.fromId(activityId)

    fun summaryScheduleLabel(): String {
        val slots = scheduledSlots()
        if (slots.isEmpty()) return "No slots"
        return if (baseIntervalMinutes > 0 && slots.size > 2) {
            "Every ${baseIntervalMinutes}m · ${ScheduleTimeUtils.formatMinuteOfDay(slots.first())}–${ScheduleTimeUtils.formatMinuteOfDay(slots.last())}"
        } else {
            slots.joinToString(" · ") { ScheduleTimeUtils.formatMinuteOfDay(it) }
        }
    }

    companion object {
        fun defaultFor(type: ActivityType, enabledOverride: Boolean? = null, nowMillis: Long = System.currentTimeMillis()): ActivityRoutineEntity {
            val enabled = enabledOverride ?: type.defaultEnabled
            val nextTrigger = if (enabled) {
                ScheduleTimeUtils.nextOccurrenceMillis(type.defaultSlotsMinutes, nowMillis)
            } else {
                0L
            }
            return ActivityRoutineEntity(
                activityId = type.id,
                isEnabled = enabled,
                scheduledMinutesCsv = ScheduleTimeUtils.toSlotsCsv(type.defaultSlotsMinutes),
                baseIntervalMinutes = type.defaultIntervalMinutes,
                dailyTargetCount = type.defaultSlotsMinutes.size.coerceAtLeast(1),
                priorityTier = type.defaultPriority.name,
                adaptationSource = AdaptationSource.DEFAULT.name,
                isAutoAdaptEnabled = true,
                confidenceScore = 0.25f,
                timingShiftMinutes = 0,
                consecutiveSkips = 0,
                consecutiveCompletions = 0,
                lastAdaptedAtMillis = 0L,
                lastAdaptationReason = "Smart baseline schedule assigned",
                nextScheduledTriggerMillis = nextTrigger
            )
        }
    }
}

@Entity(tableName = "behaviour_events")
data class BehaviourEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: String,
    val outcome: String,
    val scheduledMinuteOfDay: Int,
    val actualMinuteOfDay: Int,
    val responseDelayMinutes: Int,
    val timestampMillis: Long,
    val dayKey: String
)

@Entity(tableName = "adaptation_logs")
data class AdaptationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: String,
    val summary: String,
    val previousScheduleLabel: String,
    val newScheduleLabel: String,
    val deltaBadge: String,
    val timestampMillis: Long
)
