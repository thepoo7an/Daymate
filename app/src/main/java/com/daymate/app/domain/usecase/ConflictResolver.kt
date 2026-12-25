package com.daymate.app.domain.usecase

enum class ConflictWinner { LOCAL, REMOTE }

/**
 * Deterministic conflict resolution for optional cloud sync:
 * 1) Higher monotonic revision wins.
 * 2) Tie-break by newer updatedAt epoch ms.
 * 3) If still identical, preserve LOCAL to avoid surprising overwrites.
 */
object ConflictResolver {

    fun resolve(
        localRevision: Int,
        localUpdatedAt: Long,
        localDeletedAt: Long?,
        remoteRevision: Int,
        remoteUpdatedAt: Long,
        remoteDeletedAt: Long?
    ): ConflictWinner {
        if (remoteRevision > localRevision) return ConflictWinner.REMOTE
        if (localRevision > remoteRevision) return ConflictWinner.LOCAL
        if (remoteUpdatedAt > localUpdatedAt) return ConflictWinner.REMOTE
        if (localUpdatedAt > remoteUpdatedAt) return ConflictWinner.LOCAL
        // Equal revision and timestamp: preserve soft-delete tombstone if remote deleted after equal state? No, keep local deterministic.
        if (localDeletedAt == null && remoteDeletedAt != null && remoteUpdatedAt >= localUpdatedAt) {
            return ConflictWinner.LOCAL
        }
        return ConflictWinner.LOCAL
    }
}
