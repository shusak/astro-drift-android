package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class PilotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    fun observeProfile(userId: String): Flow<PilotProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PilotProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<MissionRun>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val runsCollection = db.collection("users").document(userId).collection("runs")
        val path = runsCollection.path
        emitAll(
            runsCollection
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(15L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MissionRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensurePilotProfile(userId: String, rawDisplayName: String?): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = sanitizeDisplayName(rawDisplayName)
            val docRef = db.collection("users").document(userId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "highScore" to 0L,
                    "highestLevel" to 1L,
                    "totalRuns" to 0L,
                    "totalPowerUpsCaptured" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMissionRun(
        userId: String,
        rawDisplayName: String?,
        score: Long,
        levelReached: Long,
        asteroidsDodged: Long,
        powerUpsCaptured: Long
    ): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val boundedScore = score.coerceIn(0L, 100_000_000L)
            val boundedLevel = levelReached.coerceIn(1L, 1000L)
            val boundedDodged = asteroidsDodged.coerceIn(0L, 1_000_000L)
            val boundedCaptured = powerUpsCaptured.coerceIn(0L, 1_000_000L)
            val safeName = sanitizeDisplayName(rawDisplayName)

            val profileRef = db.collection("users").document(userId)
            val runRef = profileRef.collection("runs").document()

            val runPayload = mapOf(
                "userId" to uid,
                "score" to boundedScore,
                "levelReached" to boundedLevel,
                "asteroidsDodged" to boundedDodged,
                "powerUpsCaptured" to boundedCaptured,
                "createdAt" to FieldValue.serverTimestamp()
            )
            runRef.set(runPayload).await()

            val existingSnapshot = profileRef.get().await()
            if (!existingSnapshot.exists()) {
                val createProfilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "highScore" to boundedScore,
                    "highestLevel" to boundedLevel,
                    "totalRuns" to 1L,
                    "totalPowerUpsCaptured" to boundedCaptured,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(createProfilePayload).await()
            } else {
                val existingHigh = existingSnapshot.getLong("highScore") ?: 0L
                val existingLevel = existingSnapshot.getLong("highestLevel") ?: 1L
                val existingRuns = existingSnapshot.getLong("totalRuns") ?: 0L
                val existingPowerUps = existingSnapshot.getLong("totalPowerUpsCaptured") ?: 0L

                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "highScore" to max(existingHigh, boundedScore),
                    "highestLevel" to max(existingLevel, boundedLevel),
                    "totalRuns" to (existingRuns + 1L).coerceAtMost(1_000_000L),
                    "totalPowerUpsCaptured" to (existingPowerUps + boundedCaptured).coerceAtMost(1_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun clearMissionHistory(userId: String, runIds: List<String>): Result<Unit> {
        val basePath = "users/$userId/runs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val runsCol = db.collection("users").document(userId).collection("runs")
            for (runId in runIds) {
                if (runId.isNotBlank()) {
                    runsCol.document(runId).delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, basePath)
            Result.failure(e)
        }
    }

    private fun sanitizeDisplayName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isEmpty()) "Star Pilot" else trimmed.take(60)
    }
}
