package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ActivityCategory(val label: String) {
    VITALITY("Vitality"),
    FOCUS("Focus"),
    MOVEMENT("Movement"),
    RESTORE("Restore")
}

enum class InteractionOutcome(val label: String) {
    DONE("Done"),
    LATER("Later"),
    DISMISS("Dismissed"),
    SKIPPED("Skipped")
}

enum class PriorityTier(val weight: Int, val label: String) {
    LOW(1, "Low"),
    BALANCED(2, "Balanced"),
    HIGH(3, "High"),
    CRITICAL(4, "Core");

    fun stepDown(): PriorityTier = when (this) {
        CRITICAL -> HIGH
        HIGH -> BALANCED
        BALANCED -> LOW
        LOW -> LOW
    }

    fun stepUp(): PriorityTier = when (this) {
        LOW -> BALANCED
        BALANCED -> HIGH
        HIGH -> CRITICAL
        CRITICAL -> CRITICAL
    }

    companion object {
        fun fromName(name: String): PriorityTier =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class AdaptationSource(val label: String) {
    DEFAULT("Default"),
    AUTONOMOUS("Autopilot"),
    MANUAL_OVERRIDE("Manual");

    companion object {
        fun fromName(name: String): AdaptationSource =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class AdaptationSensitivity(val label: String, val stepMultiplier: Float, val triggerThreshold: Int) {
    GENTLE("Gentle", 0.7f, 3),
    BALANCED("Balanced", 1.0f, 2),
    PROACTIVE("Proactive", 1.35f, 1);

    companion object {
        fun fromName(name: String): AdaptationSensitivity =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class ThemeMode(val label: String) {
    DARK("Obsidian"),
    LIGHT("Frost"),
    SYSTEM("System");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

enum class ActivityType(
    val id: String,
    val displayName: String,
    val shortTitle: String,
    val subtitle: String,
    val category: ActivityCategory,
    val defaultEnabled: Boolean,
    val defaultSlotsMinutes: List<Int>,
    val defaultIntervalMinutes: Int,
    val minDailyTarget: Int,
    val maxDailyTarget: Int,
    val defaultPriority: PriorityTier,
    val nudgePrompt: String,
    val completionPraise: String,
    val accentColorArgb: Long
) {
    WATER(
        id = "water",
        displayName = "Water",
        shortTitle = "Hydrate",
        subtitle = "Adaptive hydration pulses",
        category = ActivityCategory.VITALITY,
        defaultEnabled = true,
        defaultSlotsMinutes = listOf(510, 630, 750, 870, 990, 1110), // 08:30 .. 18:30 every 2h
        defaultIntervalMinutes = 120,
        minDailyTarget = 3,
        maxDailyTarget = 10,
        defaultPriority = PriorityTier.HIGH,
        nudgePrompt = "A quick glass of water keeps energy steady.",
        completionPraise = "Hydration synced — rhythm locked.",
        accentColorArgb = 0xFF3EE8C5
    ),
    SCREEN_BREAK(
        id = "screen_break",
        displayName = "Screen Breaks",
        shortTitle = "Eye Rest",
        subtitle = "20-20-20 visual recovery",
        category = ActivityCategory.FOCUS,
        defaultEnabled = true,
        defaultSlotsMinutes = listOf(600, 690, 810, 930, 1020), // 10:00 .. 17:00
        defaultIntervalMinutes = 90,
        minDailyTarget = 2,
        maxDailyTarget = 8,
        defaultPriority = PriorityTier.BALANCED,
        nudgePrompt = "Look 20 ft away for 20 seconds to relax eye strain.",
        completionPraise = "Eyes rested — focus refreshed.",
        accentColorArgb = 0xFF4CC9F0
    ),
    WALKING(
        id = "walking",
        displayName = "Walking",
        shortTitle = "Brisk Walk",
        subtitle = "Daylight movement resets",
        category = ActivityCategory.MOVEMENT,
        defaultEnabled = true,
        defaultSlotsMinutes = listOf(780, 1050), // 13:00, 17:30
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 4,
        defaultPriority = PriorityTier.HIGH,
        nudgePrompt = "Step away for a 10-minute brisk stride.",
        completionPraise = "Momentum logged — circulation boosted.",
        accentColorArgb = 0xFF4AE38A
    ),
    MEDITATION(
        id = "meditation",
        displayName = "Meditation",
        shortTitle = "Stillness",
        subtitle = "Breath & nervous system reset",
        category = ActivityCategory.RESTORE,
        defaultEnabled = true,
        defaultSlotsMinutes = listOf(495, 1140), // 08:15, 19:00
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 3,
        defaultPriority = PriorityTier.BALANCED,
        nudgePrompt = "Three slow breaths to clear cognitive noise.",
        completionPraise = "Stillness complete — calm baseline strengthened.",
        accentColorArgb = 0xFFC084FC
    ),
    SLEEP(
        id = "sleep",
        displayName = "Sleep",
        shortTitle = "Wind Down",
        subtitle = "Circadian lights-out cue",
        category = ActivityCategory.RESTORE,
        defaultEnabled = true,
        defaultSlotsMinutes = listOf(1335), // 22:15
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 1,
        defaultPriority = PriorityTier.CRITICAL,
        nudgePrompt = "Dim displays and begin your wind-down window.",
        completionPraise = "Wind-down honored — deeper recovery tonight.",
        accentColorArgb = 0xFF8B7BFF
    ),
    EXERCISE(
        id = "exercise",
        displayName = "Exercise",
        shortTitle = "Move",
        subtitle = "Dedicated training session",
        category = ActivityCategory.MOVEMENT,
        defaultEnabled = false,
        defaultSlotsMinutes = listOf(450), // 07:30
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 2,
        defaultPriority = PriorityTier.HIGH,
        nudgePrompt = "Your prime energy window is open for training.",
        completionPraise = "Session complete — high-output streak building.",
        accentColorArgb = 0xFFFF6B7A
    ),
    READING(
        id = "reading",
        displayName = "Reading",
        shortTitle = "Deep Read",
        subtitle = "Focused page time",
        category = ActivityCategory.FOCUS,
        defaultEnabled = false,
        defaultSlotsMinutes = listOf(1230), // 20:30
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 2,
        defaultPriority = PriorityTier.BALANCED,
        nudgePrompt = "Unplug for 15 minutes with your current book.",
        completionPraise = "Pages logged — evening focus sharpened.",
        accentColorArgb = 0xFFFFB84D
    ),
    STRETCHING(
        id = "stretching",
        displayName = "Stretching",
        shortTitle = "Mobility",
        subtitle = "Posture & spine decompression",
        category = ActivityCategory.MOVEMENT,
        defaultEnabled = false,
        defaultSlotsMinutes = listOf(690, 960), // 11:30, 16:00
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 4,
        defaultPriority = PriorityTier.BALANCED,
        nudgePrompt = "Roll your shoulders and decompress your spine.",
        completionPraise = "Posture realigned — tension released.",
        accentColorArgb = 0xFFA3E635
    ),
    JOURNALING(
        id = "journaling",
        displayName = "Journaling",
        shortTitle = "Reflect",
        subtitle = "Evening mental offload",
        category = ActivityCategory.RESTORE,
        defaultEnabled = false,
        defaultSlotsMinutes = listOf(1275), // 21:15
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 2,
        defaultPriority = PriorityTier.LOW,
        nudgePrompt = "Capture three thoughts before the day closes.",
        completionPraise = "Reflection saved — mind decluttered.",
        accentColorArgb = 0xFFF4978E
    ),
    SUNLIGHT(
        id = "sunlight",
        displayName = "Morning Light",
        shortTitle = "Daylight",
        subtitle = "Circadian anchor exposure",
        category = ActivityCategory.VITALITY,
        defaultEnabled = false,
        defaultSlotsMinutes = listOf(465), // 07:45
        defaultIntervalMinutes = 0,
        minDailyTarget = 1,
        maxDailyTarget = 1,
        defaultPriority = PriorityTier.HIGH,
        nudgePrompt = "Catch 5 minutes of natural outdoor daylight.",
        completionPraise = "Circadian clock anchored for the day.",
        accentColorArgb = 0xFFFACC15
    );

    companion object {
        fun fromId(id: String): ActivityType? = entries.firstOrNull { it.id == id }
    }
}

object ScheduleTimeUtils {
    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatMinute24h(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        return String.format(Locale.US, "%02d:%02d", hour24, minute)
    }

    fun parseSlotsCsv(csv: String): List<Int> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .map { ((it % 1440) + 1440) % 1440 }
            .distinct()
            .sorted()
    }

    fun toSlotsCsv(slots: List<Int>): String =
        slots.map { ((it % 1440) + 1440) % 1440 }
            .distinct()
            .sorted()
            .joinToString(",")

    fun currentMinuteOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun dayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMillis))
    }

    fun isInQuietHours(
        minuteOfDay: Int,
        quietEnabled: Boolean,
        quietStart: Int,
        quietEnd: Int
    ): Boolean {
        if (!quietEnabled) return false
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return if (quietStart < quietEnd) {
            m in quietStart until quietEnd
        } else {
            // Spans midnight, e.g., 22:30 -> 07:00
            m >= quietStart || m < quietEnd
        }
    }

    fun clampOutsideQuietHours(
        minuteOfDay: Int,
        activityId: String,
        quietEnabled: Boolean,
        quietStart: Int,
        quietEnd: Int
    ): Int {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        if (!quietEnabled) return m
        // Sleep wind-down is allowed right up to quietStart
        if (activityId == ActivityType.SLEEP.id) {
            return if (isInQuietHours(m, true, quietStart, quietEnd)) {
                ((quietStart - 15) + 1440) % 1440
            } else {
                m
            }
        }
        if (!isInQuietHours(m, true, quietStart, quietEnd)) return m
        // Move to nearest boundary outside quiet hours (prefer quietEnd + 15m if late/early)
        val distToStart = ((m - quietStart) + 1440) % 1440
        val distToEnd = ((quietEnd - m) + 1440) % 1440
        return if (distToStart < distToEnd && distToStart <= 90) {
            ((quietStart - 15) + 1440) % 1440
        } else {
            (quietEnd + 15) % 1440
        }
    }

    fun nextOccurrenceMillis(
        slotsMinutes: List<Int>,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (slotsMinutes.isEmpty()) return 0L
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val sorted = slotsMinutes.sorted()
        val nextToday = sorted.firstOrNull { it > nowMinute }
        val targetCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (nextToday != null) {
                set(Calendar.HOUR_OF_DAY, nextToday / 60)
                set(Calendar.MINUTE, nextToday % 60)
            } else {
                add(Calendar.DAY_OF_YEAR, 1)
                val firstTomorrow = sorted.first()
                set(Calendar.HOUR_OF_DAY, firstTomorrow / 60)
                set(Calendar.MINUTE, firstTomorrow % 60)
            }
        }
        return targetCal.timeInMillis
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (targetMillis <= 0L) return "Unscheduled"
        val diffMinutes = ((targetMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMinutes < 1L -> "Now"
            diffMinutes < 60L -> "in ${diffMinutes}m"
            diffMinutes < 24 * 60L -> {
                val h = diffMinutes / 60
                val m = diffMinutes % 60
                if (m == 0L) "in ${h}h" else "in ${h}h ${m}m"
            }
            else -> "Tomorrow"
        }
    }
}
