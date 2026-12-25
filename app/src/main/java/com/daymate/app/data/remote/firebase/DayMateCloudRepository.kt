package com.daymate.app.data.remote.firebase

import android.content.Context
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.domain.usecase.ConflictResolver
import com.daymate.app.domain.usecase.ConflictWinner
import com.example.R
import com.google.firebase.Firebase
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
class DayMateCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must sign in with Google before cloud sync." }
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
