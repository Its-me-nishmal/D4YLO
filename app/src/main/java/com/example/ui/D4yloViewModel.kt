package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.D4yloAppContainer
import com.example.data.local.ActivityRoutineEntity
import com.example.data.local.AdaptationLogEntity
import com.example.data.local.BehaviourEventEntity
import com.example.data.preferences.D4yloPreferences
import com.example.engine.RoutineInsight
import com.example.engine.TimeWindowStat
import com.example.model.ActivityType
import com.example.model.AdaptationSensitivity
import com.example.model.InteractionOutcome
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils
import com.example.model.ThemeMode
import com.example.notifications.NotificationCompatibilityReport
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActivityDashboardItem(
    val routine: ActivityRoutineEntity,
    val type: ActivityType,
    val completedToday: Int,
    val dailyTarget: Int,
    val nextTimeLabel: String,
    val countdownLabel: String,
    val progressFraction: Float
)

data class PulseFeedbackBanner(
    val activityId: String,
    val title: String,
    val subtitle: String,
    val badge: String?,
    val isCelebration: Boolean
)

data class D4yloUiState(
    val isLoading: Boolean = true,
    val preferences: D4yloPreferences = D4yloPreferences(),
    val allRoutines: List<ActivityRoutineEntity> = emptyList(),
    val activeItems: List<ActivityDashboardItem> = emptyList(),
    val nextUpItem: ActivityDashboardItem? = null,
    val todayCompletedTotal: Int = 0,
    val todayTargetTotal: Int = 0,
    val todayCompletionFraction: Float = 0f,
    val overallConsistencyPercent: Int = 0,
    val recentEvents: List<BehaviourEventEntity> = emptyList(),
    val adaptationLogs: List<AdaptationLogEntity> = emptyList(),
    val insights: List<RoutineInsight> = emptyList(),
    val timeWindowStats: List<TimeWindowStat> = emptyList(),
    val compatibilityReport: NotificationCompatibilityReport? = null,
    val activePulseFeedback: PulseFeedbackBanner? = null,
    val focusedActivityId: String? = null,
    val islandPulseSequenceId: Long = 1L
)

class D4yloViewModel(
    private val container: D4yloAppContainer
) : ViewModel() {

    private val repository = container.repository
    private val prefsRepo = container.preferencesRepository
    private val engine = container.adaptationEngine
    private val notifManager = container.notificationManager
    private val soundPlayer = container.soundPlayer

    private val pulseFeedbackFlow = MutableStateFlow<PulseFeedbackBanner?>(null)
    private val focusedActivityIdFlow = MutableStateFlow<String?>(null)
    private val compatibilityTickFlow = MutableStateFlow(0)
    private val islandPulseSequenceFlow = MutableStateFlow(1L)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private val baseDataFlow = combine(
        repository.allRoutines,
        repository.observeTodayEvents(),
        repository.recentEvents,
        repository.adaptationLogs,
        repository.preferencesFlow
    ) { routines, todayEvents, recentEvents, logs, prefs ->
        BaseSnapshot(routines, todayEvents, recentEvents, logs, prefs)
    }

    val uiState: StateFlow<D4yloUiState> = combine(
        baseDataFlow,
        pulseFeedbackFlow,
        focusedActivityIdFlow,
        compatibilityTickFlow,
        islandPulseSequenceFlow
    ) { snapshot, feedback, focusedId, _, pulseSeq ->
        val now = System.currentTimeMillis()
        val doneCountByActivity = snapshot.todayEvents
            .filter { it.outcome == InteractionOutcome.DONE.name }
            .groupingBy { it.activityId }
            .eachCount()

        val activeItems = snapshot.routines
            .filter { it.isEnabled }
            .mapNotNull { routine ->
                val type = routine.activityType() ?: return@mapNotNull null
                val done = doneCountByActivity[routine.activityId] ?: 0
                val target = routine.dailyTargetCount.coerceAtLeast(1)
                val nextMillis = if (routine.nextScheduledTriggerMillis > now) {
                    routine.nextScheduledTriggerMillis
                } else {
                    ScheduleTimeUtils.nextOccurrenceMillis(routine.scheduledSlots(), now)
                }
                val nextMinute = ScheduleTimeUtils.currentMinuteOfDay(nextMillis)
                ActivityDashboardItem(
                    routine = routine.copy(nextScheduledTriggerMillis = nextMillis),
                    type = type,
                    completedToday = done,
                    dailyTarget = target,
                    nextTimeLabel = ScheduleTimeUtils.formatMinuteOfDay(nextMinute),
                    countdownLabel = ScheduleTimeUtils.formatCountdown(nextMillis, now),
                    progressFraction = (done.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                )
            }
            .sortedWith(
                compareBy<ActivityDashboardItem> { it.progressFraction >= 1f }
                    .thenBy { it.routine.nextScheduledTriggerMillis }
                    .thenByDescending { it.routine.priority().weight }
            )

        val todayCompleted = activeItems.sumOf { it.completedToday.coerceAtMost(it.dailyTarget) }
        val todayTarget = activeItems.sumOf { it.dailyTarget }
        val overallProgress = if (todayTarget == 0) 0f else (todayCompleted.toFloat() / todayTarget.toFloat()).coerceIn(0f, 1f)

        val doneTotal = snapshot.recentEvents.count { it.outcome == InteractionOutcome.DONE.name }
        val consistencyPct = if (snapshot.recentEvents.isEmpty()) {
            0
        } else {
            ((doneTotal.toFloat() / snapshot.recentEvents.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }

        val focusedOrNext = activeItems.firstOrNull { it.type.id == focusedId }
            ?: activeItems.firstOrNull { it.progressFraction < 1f }
            ?: activeItems.firstOrNull()

        D4yloUiState(
            isLoading = false,
            preferences = snapshot.prefs,
            allRoutines = snapshot.routines,
            activeItems = activeItems,
            nextUpItem = focusedOrNext,
            todayCompletedTotal = todayCompleted,
            todayTargetTotal = todayTarget,
            todayCompletionFraction = overallProgress,
            overallConsistencyPercent = consistencyPct,
            recentEvents = snapshot.recentEvents,
            adaptationLogs = snapshot.logs,
            insights = engine.generateInsights(
                routines = snapshot.routines,
                recentEvents = snapshot.recentEvents,
                logs = snapshot.logs,
                preferences = snapshot.prefs
            ),
            timeWindowStats = engine.computeTimeWindowStats(snapshot.recentEvents),
            compatibilityReport = notifManager.getCompatibilityReport(snapshot.prefs),
            activePulseFeedback = feedback,
            focusedActivityId = focusedId,
            islandPulseSequenceId = pulseSeq
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = D4yloUiState()
    )

    fun refreshDiagnostics() {
        compatibilityTickFlow.value = compatibilityTickFlow.value + 1
    }

    fun focusActivity(activityId: String?) {
        focusedActivityIdFlow.value = activityId
        if (activityId != null) {
            islandPulseSequenceFlow.value = islandPulseSequenceFlow.value + 1L
            ActivityType.fromId(activityId)?.let { type ->
                soundPlayer.playActivityCue(type, uiState.value.preferences.notificationSoundEnabled)
            }
        }
    }

    fun playPreviewSound(activityId: String) {
        ActivityType.fromId(activityId)?.let { type ->
            soundPlayer.playActivityCue(type, uiState.value.preferences.notificationSoundEnabled)
        }
    }

    fun completeOnboarding(selectedIds: Set<String>, triggerPulse: Boolean = true) {
        if (selectedIds.isEmpty()) return
        viewModelScope.launch {
            repository.completeOnboarding(selectedIds)
            if (triggerPulse) {
                val firstId = selectedIds.first()
                focusedActivityIdFlow.value = firstId
                islandPulseSequenceFlow.value = islandPulseSequenceFlow.value + 1L
                soundPlayer.playDone(uiState.value.preferences.notificationSoundEnabled)
                showTransientFeedback(
                    PulseFeedbackBanner(
                        activityId = firstId,
                        title = "Autopilot Active",
                        subtitle = "${selectedIds.size} routines scheduled & adapting.",
                        badge = "LIVE",
                        isCelebration = true
                    )
                )
            }
        }
    }

    fun toggleActivity(activityId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleActivityEnabled(activityId, enabled)
        }
    }

    fun logInteraction(
        activityId: String,
        outcome: InteractionOutcome,
        simulatedDelayMinutes: Int? = null
    ) {
        viewModelScope.launch {
            val result = repository.recordInteraction(
                activityId = activityId,
                outcome = outcome,
                responseDelayOverrideMinutes = simulatedDelayMinutes
            )
            val type = ActivityType.fromId(activityId) ?: return@launch
            val soundOn = uiState.value.preferences.notificationSoundEnabled
            when (outcome) {
                InteractionOutcome.DONE -> soundPlayer.playDone(soundOn)
                InteractionOutcome.LATER -> soundPlayer.playLater(soundOn)
                else -> Unit
            }
            val banner = when (outcome) {
                InteractionOutcome.DONE -> PulseFeedbackBanner(
                    activityId = activityId,
                    title = "${type.shortTitle} Logged",
                    subtitle = result.adaptationLog?.summary ?: type.completionPraise,
                    badge = result.adaptationLog?.deltaBadge ?: "Synced",
                    isCelebration = true
                )
                InteractionOutcome.LATER -> PulseFeedbackBanner(
                    activityId = activityId,
                    title = "${type.shortTitle} Snoozed",
                    subtitle = result.adaptationLog?.summary ?: "Rescheduled & learning your timing preference.",
                    badge = result.adaptationLog?.deltaBadge ?: "Later",
                    isCelebration = false
                )
                InteractionOutcome.DISMISS -> PulseFeedbackBanner(
                    activityId = activityId,
                    title = "${type.shortTitle} Dismissed",
                    subtitle = result.adaptationLog?.summary ?: "Noted — D4YLO monitors fatigue automatically.",
                    badge = result.adaptationLog?.deltaBadge ?: "Noted",
                    isCelebration = false
                )
                InteractionOutcome.SKIPPED -> PulseFeedbackBanner(
                    activityId = activityId,
                    title = "${type.shortTitle} Missed",
                    subtitle = result.adaptationLog?.summary ?: "Routine engine adjusted priority weighting.",
                    badge = result.adaptationLog?.deltaBadge ?: "Adapted",
                    isCelebration = false
                )
            }
            showTransientFeedback(banner)
        }
    }

    fun sendLiveNotification(activityId: String) {
        viewModelScope.launch {
            val posted = repository.sendLiveTestNotification(activityId)
            val type = ActivityType.fromId(activityId) ?: return@launch
            focusedActivityIdFlow.value = activityId
            islandPulseSequenceFlow.value = islandPulseSequenceFlow.value + 1L
            if (!posted) {
                soundPlayer.playActivityCue(type, uiState.value.preferences.notificationSoundEnabled)
            }
            showTransientFeedback(
                PulseFeedbackBanner(
                    activityId = activityId,
                    title = if (posted) "Smart Nudge Dispatched" else "Notification Permission Needed",
                    subtitle = if (posted) {
                        "Pull down your Android notification shade to test ${type.shortTitle}'s compact & expanded controls."
                    } else {
                        "Grant notification permission to receive live Android smart nudges."
                    },
                    badge = if (posted) "LIVE" else "OFF",
                    isCelebration = posted
                )
            )
            refreshDiagnostics()
        }
    }

    fun updateManualSchedule(
        activityId: String,
        slotsMinutes: List<Int>,
        priorityTier: PriorityTier,
        autoAdaptEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.updateManualSchedule(activityId, slotsMinutes, priorityTier, autoAdaptEnabled)
        }
    }

    fun restoreActivityToAutopilot(activityId: String) {
        viewModelScope.launch {
            repository.restoreActivityToAutopilot(activityId)
        }
    }

    fun setGlobalAutoAdapt(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGlobalAutoAdapt(enabled) }
    }

    fun setAdaptationSensitivity(sensitivity: AdaptationSensitivity) {
        viewModelScope.launch { prefsRepo.setAdaptationSensitivity(sensitivity) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setQuietHoursEnabled(enabled)
            repository.applyQuietHoursToAllRoutines()
        }
    }

    fun setQuietHoursWindow(startMinute: Int, endMinute: Int) {
        viewModelScope.launch {
            prefsRepo.setQuietHoursWindow(startMinute, endMinute)
            repository.applyQuietHoursToAllRoutines()
        }
    }

    fun setNotificationSound(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotificationSound(enabled) }
    }

    fun setNotificationVibration(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotificationVibration(enabled) }
    }

    fun setSmartCompactStyle(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSmartCompactStyle(enabled)
            refreshDiagnostics()
        }
    }

    fun setSnoozeDuration(minutes: Int) {
        viewModelScope.launch { prefsRepo.setSnoozeDuration(minutes) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun runReconcileNow() {
        viewModelScope.launch {
            repository.reconcileRoutinesAndMissedCues()
            showTransientFeedback(
                PulseFeedbackBanner(
                    activityId = "system",
                    title = "Autopilot Synced",
                    subtitle = "Schedules reconciled and overdue cues evaluated.",
                    badge = "SYNC",
                    isCelebration = true
                )
            )
        }
    }

    fun resetLearningData() {
        viewModelScope.launch {
            repository.resetAllLearningData()
            showTransientFeedback(
                PulseFeedbackBanner(
                    activityId = "system",
                    title = "Baseline Restored",
                    subtitle = "Behaviour history cleared and default schedules re-applied.",
                    badge = "RESET",
                    isCelebration = false
                )
            )
        }
    }

    private fun showTransientFeedback(banner: PulseFeedbackBanner) {
        pulseFeedbackFlow.value = banner
        viewModelScope.launch {
            delay(4200L)
            if (pulseFeedbackFlow.value == banner) {
                pulseFeedbackFlow.value = null
            }
        }
    }

    private data class BaseSnapshot(
        val routines: List<ActivityRoutineEntity>,
        val todayEvents: List<BehaviourEventEntity>,
        val recentEvents: List<BehaviourEventEntity>,
        val logs: List<AdaptationLogEntity>,
        val prefs: D4yloPreferences
    )

    class Factory(private val container: D4yloAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return D4yloViewModel(container) as T
        }
    }
}
