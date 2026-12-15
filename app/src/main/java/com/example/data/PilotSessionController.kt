package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID
import kotlin.math.max

interface PilotSessionController {
    val isGuest: Boolean
    val profileState: StateFlow<UiState<PilotProfile?>>
    val recentRunsState: StateFlow<UiState<List<MissionRun>>>
    val isSavingRun: StateFlow<Boolean>
    val lastSyncError: StateFlow<String?>

    fun recordMissionResult(
        score: Long,
        levelReached: Int,
        asteroidsDodged: Int,
        powerUpsCaptured: Int
    )

    fun clearHistory(runs: List<MissionRun>)
    fun dismissSyncError()
}

class GuestPilotStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<PilotProfile> = _profile.asStateFlow()

    private val _runs = MutableStateFlow(loadRuns())
    val runs: StateFlow<List<MissionRun>> = _runs.asStateFlow()

    fun recordRun(
        score: Long,
        levelReached: Int,
        asteroidsDodged: Int,
        powerUpsCaptured: Int
    ) {
        val current = _profile.value
        val updatedProfile = current.copy(
            highScore = max(current.highScore, score),
            highestLevel = max(current.highestLevel, levelReached.toLong()),
            totalRuns = current.totalRuns + 1L,
            totalPowerUpsCaptured = current.totalPowerUpsCaptured + powerUpsCaptured.toLong()
        )
        val newRun = MissionRun(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            score = score,
            levelReached = levelReached.toLong(),
            asteroidsDodged = asteroidsDodged.toLong(),
            powerUpsCaptured = powerUpsCaptured.toLong(),
            createdAt = Timestamp(Date())
        )
        val updatedRuns = (listOf(newRun) + _runs.value).take(15)

        saveProfile(updatedProfile)
        saveRuns(updatedRuns)
        _profile.value = updatedProfile
        _runs.value = updatedRuns
    }

    fun clearRuns() {
        prefs.edit().remove(KEY_RUNS).apply()
        _runs.value = emptyList()
    }

    private fun loadProfile(): PilotProfile {
        return PilotProfile(
            userId = GUEST_UID,
            displayName = "Guest Pilot",
            highScore = prefs.getLong(KEY_HIGH_SCORE, 0L),
            highestLevel = prefs.getLong(KEY_HIGHEST_LEVEL, 1L),
            totalRuns = prefs.getLong(KEY_TOTAL_RUNS, 0L),
            totalPowerUpsCaptured = prefs.getLong(KEY_TOTAL_POWERUPS, 0L)
        )
    }

    private fun saveProfile(profile: PilotProfile) {
        prefs.edit()
            .putLong(KEY_HIGH_SCORE, profile.highScore)
            .putLong(KEY_HIGHEST_LEVEL, profile.highestLevel)
            .putLong(KEY_TOTAL_RUNS, profile.totalRuns)
            .putLong(KEY_TOTAL_POWERUPS, profile.totalPowerUpsCaptured)
            .apply()
    }

    private fun loadRuns(): List<MissionRun> {
        val raw = prefs.getString(KEY_RUNS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val millis = obj.optLong("createdAtMs", System.currentTimeMillis())
                    add(
                        MissionRun(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            userId = GUEST_UID,
                            score = obj.optLong("score", 0L),
                            levelReached = obj.optLong("levelReached", 1L),
                            asteroidsDodged = obj.optLong("asteroidsDodged", 0L),
                            powerUpsCaptured = obj.optLong("powerUpsCaptured", 0L),
                            createdAt = Timestamp(Date(millis))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveRuns(runs: List<MissionRun>) {
        val array = JSONArray()
        for (run in runs) {
            val obj = JSONObject().apply {
                put("id", run.id)
                put("score", run.score)
                put("levelReached", run.levelReached)
                put("asteroidsDodged", run.asteroidsDodged)
                put("powerUpsCaptured", run.powerUpsCaptured)
                put("createdAtMs", run.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_RUNS, array.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "astro_drift_guest"
        const val GUEST_UID = "guest_local"
        const val KEY_HIGH_SCORE = "high_score"
        const val KEY_HIGHEST_LEVEL = "highest_level"
        const val KEY_TOTAL_RUNS = "total_runs"
        const val KEY_TOTAL_POWERUPS = "total_powerups"
        const val KEY_RUNS = "recent_runs_json"
    }
}
