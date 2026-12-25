package com.daymate.app.data.remote.firebase

import android.content.Context
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.domain.usecase.ConflictResolver
import com.daymate.app.domain.usecase.ConflictWinner
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class SyncSummary(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val completedAtMs: Long
)

/**
 * Optional Firestore sync repository using the provisioned named database ID exclusively.
 * Never invoked unless user has authenticated via Google Sign-In AND accepted sync consent.
 */
class DayMateCloudRepository(context: Context) {

    private val appContext: Context = context.applicationContext

    // Resolve Firebase lazily, and only after confirming a default FirebaseApp exists.
    // This APK is built without google-services.json (offline-first local mode), so there
    // is no default FirebaseApp. Touching FirebaseFirestore.getInstance() or Firebase.auth
    // in the constructor therefore threw IllegalStateException. Because MainViewModel
    // eagerly accesses container.repository at launch, that crashed the app on startup
    // before any UI was shown. Construction must now be side-effect free; the upload/fetch
    // methods already convert failures into Result.failure.
    private val db: FirebaseFirestore by lazy { firestore() }
    private val auth: FirebaseAuth by lazy { firebaseAuth() }

    private fun requireFirebaseApp() {
        check(FirebaseApp.getApps(appContext).isNotEmpty()) {
            "پیکربندی ابری (Firebase) در این نسخه وجود ندارد؛ برنامه به‌صورت آفلاین و محلی کار می‌کند."
        }
    }

    private fun firestore(): FirebaseFirestore {
        requireFirebaseApp()
        return FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    private fun firebaseAuth(): FirebaseAuth {
        requireFirebaseApp()
        return Firebase.auth
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "برای همگام‌سازی ابری ابتدا باید با حساب گوگل وارد شوید." }
        return uid
    }

    suspend fun uploadReminder(entity: ReminderEntity): Result<Unit> {
        var path = "users/unauthenticated/reminders/${entity.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reminders").document(entity.id)
            path = ref.path
            val dto = CloudReminderDto(
                userId = uid,
                title = entity.title,
                description = entity.description,
                scheduleType = entity.scheduleType,
                triggerAt = entity.triggerAt,
                intervalValue = entity.intervalValue?.toLong(),
                intervalUnit = entity.intervalUnit,
                repeatRuleId = entity.repeatRuleId,
                startAt = entity.startAt,
                endAt = entity.endAt,
                activeDays = entity.activeDays,
                soundId = entity.soundId,
                soundEnabled = entity.soundEnabled,
                vibrationEnabled = entity.vibrationEnabled,
                enabled = entity.isEnabled,
                revision = entity.revision.toLong(),
                createdAtMs = entity.createdAt,
                updatedAtMs = entity.updatedAt,
                deletedAtMs = entity.deletedAt
            )
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(dto.toUpdateMap()).await()
            } else {
                ref.set(dto.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadAppointment(entity: AppointmentEntity): Result<Unit> {
        var path = "users/unauthenticated/appointments/${entity.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("appointments").document(entity.id)
            path = ref.path
            val dto = CloudAppointmentDto(
                userId = uid,
                title = entity.title,
                description = entity.description,
                location = entity.location,
                startAt = entity.startAt,
                endAt = entity.endAt,
                timezoneId = entity.timezoneId,
                repeatRuleId = entity.repeatRuleId,
                preAlertMinutes = entity.preAlertMinutes,
                status = entity.status,
                revision = entity.revision.toLong(),
                createdAtMs = entity.createdAt,
                updatedAtMs = entity.updatedAt,
                deletedAtMs = entity.deletedAt
            )
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(dto.toUpdateMap()).await()
            } else {
                ref.set(dto.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteReminders(): Result<List<CloudReminderDto>> {
        var path = "users/unauthenticated/reminders"
        return try {
            val uid = requireUserId()
            path = "users/$uid/reminders"
            val snap = db.collection("users").document(uid).collection("reminders").get().await()
            val items = snap.toObjects(
                CloudReminderDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteAppointments(): Result<List<CloudAppointmentDto>> {
        var path = "users/unauthenticated/appointments"
        return try {
            val uid = requireUserId()
            path = "users/$uid/appointments"
            val snap = db.collection("users").document(uid).collection("appointments").get().await()
            val items = snap.toObjects(
                CloudAppointmentDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun pickWinnerForReminder(local: ReminderEntity, remote: CloudReminderDto): ConflictWinner =
        ConflictResolver.resolve(
            localRevision = local.revision,
            localUpdatedAt = local.updatedAt,
            localDeletedAt = local.deletedAt,
            remoteRevision = remote.revision.toInt(),
            remoteUpdatedAt = remote.updatedAtMs,
            remoteDeletedAt = remote.deletedAtMs
        )

    fun pickWinnerForAppointment(local: AppointmentEntity, remote: CloudAppointmentDto): ConflictWinner =
        ConflictResolver.resolve(
            localRevision = local.revision,
            localUpdatedAt = local.updatedAt,
            localDeletedAt = local.deletedAt,
            remoteRevision = remote.revision.toInt(),
            remoteUpdatedAt = remote.updatedAtMs,
            remoteDeletedAt = remote.deletedAtMs
        )
}
