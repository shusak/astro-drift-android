package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PilotProfile(
    val userId: String = "",
    val displayName: String = "Star Pilot",
    val highScore: Long = 0L,
    val highestLevel: Long = 1L,
    val totalRuns: Long = 0L,
    val totalPowerUpsCaptured: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MissionRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val levelReached: Long = 1L,
    val asteroidsDodged: Long = 0L,
    val powerUpsCaptured: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
