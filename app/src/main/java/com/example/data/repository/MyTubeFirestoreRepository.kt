package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.model.AppSettings
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.data.remote.OperationType
import com.example.data.remote.SavedVideoDoc
import com.example.data.remote.UserPreferencesDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.remote.WatchHistoryDoc
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MyTubeFirestoreRepository(context: Context) {

    private val appContext = context.applicationContext

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    private val auth: FirebaseAuth by lazy {
        Firebase.auth
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to sync your MyTube data.")

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private val strictHttpsRegex = Regex("^https://[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/[^\\s]*)?$")
    private val isoRegionRegex = Regex("^[A-Z]{2}$")

    private fun sanitizeHttpsUrl(raw: String?): String {
        val trimmed = raw?.trim().orEmpty().take(2048)
        return if (strictHttpsRegex.matches(trimmed)) trimmed else ""
    }

    private fun sanitizeVideoTitle(raw: String): String =
        raw.trim().ifBlank { "Untitled Video" }.take(300)

    private fun sanitizeDisplayName(raw: String?, fallback: String = "MyTube Viewer"): String =
        raw?.trim()?.take(120).takeUnless { it.isNullOrBlank() } ?: fallback

    private fun deterministicDocId(uid: String, videoId: String): String = "${uid}_${videoId}"

    suspend fun upsertUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val existing = docRef.get().await()
            val cleanName = sanitizeDisplayName(user.displayName, user.email?.substringBefore("@") ?: "MyTube Viewer")
            val cleanPhoto = sanitizeHttpsUrl(user.photoUrl?.toString())
            val email = user.email?.trim()?.take(254)

            if (!existing.exists()) {
                val payload = mapOf(
                    "uid" to user.uid,
                    "displayName" to cleanName,
                    "email" to email,
                    "photoUrl" to cleanPhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "displayName" to (existing.getString("displayName")?.takeIf { it.isNotBlank() } ?: cleanName),
                    "email" to email,
                    "photoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDisplayName(newName: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeDisplayName(newName)
            val path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid.orEmpty()}")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfileDoc?> = flow {
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots().map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }.catch { err ->
        val fsErr = unwrapFirestoreException(err)
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.GET, "users/$uid")
        else handleFirestoreError(err, OperationType.GET, "users/$uid")
        emit(null)
    }

    fun observeWatchHistory(uid: String): Flow<List<WatchHistoryDoc>> = flow {
        val query = db.collection("watch_history")
            .whereEqualTo("userId", uid)
            .orderBy("lastWatchedAt", Query.Direction.DESCENDING)
            .limit(100)
        emitAll(
            query.snapshots().map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(WatchHistoryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
        )
    }.catch { err ->
        val fsErr = unwrapFirestoreException(err)
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.LIST, "watch_history")
        else handleFirestoreError(err, OperationType.LIST, "watch_history")
        emit(emptyList())
    }

    suspend fun upsertWatchHistory(video: VideoItem, positionSeconds: Long? = null): Result<Unit> {
        if (!FormatUtils.isValidVideoId(video.id)) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val docId = deterministicDocId(uid, video.id)
            val docRef = db.collection("watch_history").document(docId)
            val existing = docRef.get().await()
            val newWatchCount = ((existing.getLong("watchCount") ?: 0L) + 1L).coerceIn(1L, 1_000_000L)
            val resolvedDur = (video.durationSeconds.takeIf { it > 0L } ?: existing.getLong("durationSeconds") ?: 0L)
                .coerceIn(0L, 864_000L)
            val rawPos = (positionSeconds ?: existing.getLong("positionSeconds") ?: video.resumePositionSeconds)
                .coerceIn(0L, 864_000L)
            val resolvedPos = if (resolvedDur > 0L) rawPos.coerceAtMost(resolvedDur) else rawPos

            val data = mapOf(
                "userId" to uid,
                "videoId" to video.id,
                "title" to sanitizeVideoTitle(video.title),
                "description" to video.description.take(4000),
                "channelId" to video.channelId.take(128),
                "channelTitle" to video.channelTitle.take(160),
                "thumbnailUrl" to sanitizeHttpsUrl(video.thumbnailUrl),
                "publishedAt" to video.publishedAt.take(64),
                "viewCount" to video.viewCount?.coerceIn(0L, 1_000_000_000_000L),
                "durationSeconds" to resolvedDur,
                "categoryId" to video.categoryId.take(32),
                "tags" to video.tags.take(25).map { it.take(64) },
                "positionSeconds" to resolvedPos,
                "watchCount" to newWatchCount,
                "lastWatchedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (!existing.exists()) {
                docRef.set(data).await()
            } else {
                docRef.update(data.filterKeys { it != "userId" && it != "videoId" }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "watch_history/${auth.currentUser?.uid}_${video.id}")
            Result.failure(e)
        }
    }

    suspend fun updateWatchProgress(videoId: String, positionSeconds: Long, durationSeconds: Long): Result<Unit> {
        if (!FormatUtils.isValidVideoId(videoId)) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val docId = deterministicDocId(uid, videoId)
            val docRef = db.collection("watch_history").document(docId)
            val existing = docRef.get().await()
            if (!existing.exists()) return Result.success(Unit)

            val resolvedDur = if (durationSeconds > 0L) durationSeconds.coerceIn(0L, 864_000L)
            else (existing.getLong("durationSeconds") ?: 0L).coerceIn(0L, 864_000L)
            val rawPos = positionSeconds.coerceIn(0L, 864_000L)
            val resolvedPos = if (resolvedDur > 0L) rawPos.coerceAtMost(resolvedDur) else rawPos

            docRef.update(
                mapOf(
                    "positionSeconds" to resolvedPos,
                    "durationSeconds" to resolvedDur,
                    "lastWatchedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "watch_history/${auth.currentUser?.uid}_$videoId")
            Result.failure(e)
        }
    }

    suspend fun deleteWatchHistoryItem(videoId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docId = deterministicDocId(uid, videoId)
            db.collection("watch_history").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "watch_history/${auth.currentUser?.uid}_$videoId")
            Result.failure(e)
        }
    }

    suspend fun clearWatchHistory(): Result<Unit> {
        return try {
            val uid = requireUserId()
            deleteQueryDocuments("watch_history", uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "watch_history")
            Result.failure(e)
        }
    }

    fun observeSavedVideos(uid: String): Flow<List<SavedVideoDoc>> = flow {
        val query = db.collection("saved_videos")
            .whereEqualTo("userId", uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(200)
        emitAll(
            query.snapshots().map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SavedVideoDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
        )
    }.catch { err ->
        val fsErr = unwrapFirestoreException(err)
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.LIST, "saved_videos")
        else handleFirestoreError(err, OperationType.LIST, "saved_videos")
        emit(emptyList())
    }

    suspend fun upsertSavedState(video: VideoItem, isSaved: Boolean, isLiked: Boolean): Result<Unit> {
        if (!FormatUtils.isValidVideoId(video.id)) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val docId = deterministicDocId(uid, video.id)
            val docRef = db.collection("saved_videos").document(docId)
            if (!isSaved && !isLiked) {
                docRef.delete().await()
                return Result.success(Unit)
            }
            val existing = docRef.get().await()
            val baseFields = mapOf(
                "title" to sanitizeVideoTitle(video.title),
                "description" to video.description.take(4000),
                "channelId" to video.channelId.take(128),
                "channelTitle" to video.channelTitle.take(160),
                "thumbnailUrl" to sanitizeHttpsUrl(video.thumbnailUrl),
                "publishedAt" to video.publishedAt.take(64),
                "viewCount" to video.viewCount?.coerceIn(0L, 1_000_000_000_000L),
                "durationSeconds" to video.durationSeconds.coerceIn(0L, 864_000L),
                "categoryId" to video.categoryId.take(32),
                "tags" to video.tags.take(25).map { it.take(64) },
                "isSaved" to isSaved,
                "isLiked" to isLiked,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (!existing.exists()) {
                val createFields = baseFields + mapOf(
                    "userId" to uid,
                    "videoId" to video.id,
                    "savedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createFields).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "saved_videos/${auth.currentUser?.uid}_${video.id}")
            Result.failure(e)
        }
    }

    suspend fun removeSavedVideo(videoId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docId = deterministicDocId(uid, videoId)
            val docRef = db.collection("saved_videos").document(docId)
            val existing = docRef.get().await()
            if (!existing.exists()) return Result.success(Unit)
            val liked = existing.getBoolean("isLiked") ?: false
            if (liked) {
                docRef.update(mapOf("isSaved" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "saved_videos/${auth.currentUser?.uid}_$videoId")
            Result.failure(e)
        }
    }

    fun observeUserPreferences(uid: String): Flow<UserPreferencesDoc?> = flow {
        val docRef = db.collection("user_preferences").document(uid)
        emitAll(
            docRef.snapshots().map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserPreferencesDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }.catch { err ->
        val fsErr = unwrapFirestoreException(err)
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.GET, "user_preferences/$uid")
        else handleFirestoreError(err, OperationType.GET, "user_preferences/$uid")
        emit(null)
    }

    suspend fun saveUserPreferences(settings: AppSettings): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("user_preferences").document(uid)
            val normalizedRegion = settings.regionCode.trim().uppercase(java.util.Locale.US)
            val safeRegion = if (isoRegionRegex.matches(normalizedRegion)) normalizedRegion else "US"
            val safeInterests = settings.selectedInterests
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .take(20)
            val payload = mapOf(
                "userId" to uid,
                "themeMode" to settings.themeMode.name,
                "interfaceMode" to settings.interfaceMode.name,
                "regionCode" to safeRegion,
                "displayName" to sanitizeDisplayName(settings.displayName),
                "selectedInterests" to safeInterests,
                "autoplayEnabled" to settings.autoplayEnabled,
                "reducedMotion" to settings.reducedMotion,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "user_preferences/${auth.currentUser?.uid.orEmpty()}")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDataAndAccount(): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("No authenticated user found.")
            val uid = user.uid
            deleteQueryDocuments("watch_history", uid)
            deleteQueryDocuments("saved_videos", uid)
            db.collection("user_preferences").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "account/${auth.currentUser?.uid.orEmpty()}")
            Result.failure(e)
        }
    }

    private suspend fun deleteQueryDocuments(collectionName: String, uid: String) {
        val snapshot = db.collection(collectionName)
            .whereEqualTo("userId", uid)
            .get()
            .await()
        if (snapshot.isEmpty) return
        val chunks = snapshot.documents.chunked(450)
        for (chunk in chunks) {
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }
}
