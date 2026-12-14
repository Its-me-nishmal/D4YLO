package com.example.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R
import com.example.model.ActivityCategory
import com.example.model.ActivityType

/**
 * Low-latency in-app sound engine backed by SoundPool for D4YLO's
 * activity-specific Dynamic Island chimes and completion feedback.
 */
class D4yloSoundPlayer(context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = mutableMapOf<Int, Int>()
    private val loadedIds = mutableSetOf<Int>()

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            }
        }
        val rawResources = listOf(
            R.raw.sfx_water,
            R.raw.sfx_restore,
            R.raw.sfx_movement,
            R.raw.sfx_focus,
            R.raw.sfx_done,
            R.raw.sfx_later
        )
        rawResources.forEach { resId ->
            soundIds[resId] = soundPool.load(context, resId, 1)
        }
    }

    fun playActivityCue(type: ActivityType, soundEnabled: Boolean) {
        if (!soundEnabled) return
        playRaw(rawResFor(type), volume = 0.78f)
    }

    fun playDone(soundEnabled: Boolean) {
        if (!soundEnabled) return
        playRaw(R.raw.sfx_done, volume = 0.85f)
    }

    fun playLater(soundEnabled: Boolean) {
        if (!soundEnabled) return
        playRaw(R.raw.sfx_later, volume = 0.70f)
    }

    private fun playRaw(resId: Int, volume: Float) {
        val sampleId = soundIds[resId] ?: return
        if (loadedIds.contains(sampleId)) {
            soundPool.play(sampleId, volume, volume, 1, 0, 1.0f)
        }
    }

    companion object {
        fun rawResFor(type: ActivityType): Int = when {
            type == ActivityType.WATER -> R.raw.sfx_water
            type.category == ActivityCategory.RESTORE -> R.raw.sfx_restore
            type.category == ActivityCategory.MOVEMENT || type == ActivityType.SUNLIGHT -> R.raw.sfx_movement
            else -> R.raw.sfx_focus
        }
    }
}
