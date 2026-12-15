package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MissionRun
import com.example.data.PilotProfile
import com.example.data.PilotRepository
import com.example.data.PilotSessionController
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PilotViewModel(
    private val repository: PilotRepository,
    private val currentUserId: String,
    private val displayName: String?
) : ViewModel(), PilotSessionController {

    override val isGuest: Boolean = false

    override val profileState: StateFlow<UiState<PilotProfile?>> =
        repository.observeProfile(currentUserId)
            .map<PilotProfile?, UiState<PilotProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing pilot profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load pilot profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    override val recentRunsState: StateFlow<UiState<List<MissionRun>>> =
        repository.observeRecentRuns(currentUserId)
            .map<List<MissionRun>, UiState<List<MissionRun>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing mission runs", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load flight logs"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _isSavingRun = MutableStateFlow(false)
    override val isSavingRun: StateFlow<Boolean> = _isSavingRun.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    override val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensurePilotProfile(currentUserId, displayName)
        }
    }

    override fun recordMissionResult(
        score: Long,
        levelReached: Int,
        asteroidsDodged: Int,
        powerUpsCaptured: Int
    ) {
        viewModelScope.launch {
            _isSavingRun.value = true
            _lastSyncError.value = null
            val result = repository.recordMissionRun(
                userId = currentUserId,
                rawDisplayName = displayName,
                score = score,
                levelReached = levelReached.toLong(),
                asteroidsDodged = asteroidsDodged.toLong(),
                powerUpsCaptured = powerUpsCaptured.toLong()
            )
            result.onFailure { error ->
                _lastSyncError.value = error.localizedMessage ?: "Unable to sync flight telemetry"
            }
            _isSavingRun.value = false
        }
    }

    override fun clearHistory(runs: List<MissionRun>) {
        if (runs.isEmpty()) return
        viewModelScope.launch {
            _lastSyncError.value = null
            val result = repository.clearMissionHistory(currentUserId, runs.map { it.id })
            result.onFailure { error ->
                _lastSyncError.value = error.localizedMessage ?: "Unable to clear flight logs"
            }
        }
    }

    override fun dismissSyncError() {
        _lastSyncError.value = null
    }

    private companion object {
        const val TAG = "PilotViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
