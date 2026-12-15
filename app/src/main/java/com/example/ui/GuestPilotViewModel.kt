package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GuestPilotStore
import com.example.data.MissionRun
import com.example.data.PilotProfile
import com.example.data.PilotSessionController
import com.example.data.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class GuestPilotViewModel(
    private val store: GuestPilotStore
) : ViewModel(), PilotSessionController {

    override val isGuest: Boolean = true

    override val profileState: StateFlow<UiState<PilotProfile?>> =
        store.profile
            .map<PilotProfile, UiState<PilotProfile?>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Success(store.profile.value)
            )

    override val recentRunsState: StateFlow<UiState<List<MissionRun>>> =
        store.runs
            .map<List<MissionRun>, UiState<List<MissionRun>>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Success(store.runs.value)
            )

    private val _isSavingRun = MutableStateFlow(false)
    override val isSavingRun: StateFlow<Boolean> = _isSavingRun.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    override val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    override fun recordMissionResult(
        score: Long,
        levelReached: Int,
        asteroidsDodged: Int,
        powerUpsCaptured: Int
    ) {
        store.recordRun(
            score = score,
            levelReached = levelReached,
            asteroidsDodged = asteroidsDodged,
            powerUpsCaptured = powerUpsCaptured
        )
    }

    override fun clearHistory(runs: List<MissionRun>) {
        store.clearRuns()
    }

    override fun dismissSyncError() {
        _lastSyncError.value = null
    }
}
