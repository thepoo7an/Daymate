package com.daymate.app.data.remote.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudAppointmentDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startAt: Long = 0L,
    val endAt: Long? = null,
    val timezoneId: String = "Asia/Tehran",
    val repeatRuleId: String? = null,
    val preAlertMinutes: String = "15",
    val status: String = "SCHEDULED",
    val revision: Long = 1L,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val deletedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap<String, Any?> {
        put("userId", ownerUid)
        put("title", title.take(160))
        put("description", description.take(1000))
        put("location", location.take(240))
        put("startAt", startAt)
        put("endAt", endAt)
        put("timezoneId", timezoneId.take(80))
        put("repeatRuleId", repeatRuleId)
        put("preAlertMinutes", preAlertMinutes.take(128))
        put("status", status)
        put("revision", revision)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
        put("deletedAtMs", deletedAtMs)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("title", title.take(160))
        put("description", description.take(1000))
        put("location", location.take(240))
        put("startAt", startAt)
        put("endAt", endAt)
        put("timezoneId", timezoneId.take(80))
        put("repeatRuleId", repeatRuleId)
        put("preAlertMinutes", preAlertMinutes.take(128))
        put("status", status)
        put("revision", revision)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
        put("deletedAtMs", deletedAtMs)
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CloudReminderDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val scheduleType: String = "ONE_TIME",
    val triggerAt: Long = 0L,
    val intervalValue: Long? = null,
    val intervalUnit: String? = null,
    val repeatRuleId: String? = null,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val activeDays: String? = null,
    val soundId: String = "default_chime",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val enabled: Boolean = true,
    val revision: Long = 1L,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val deletedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap<String, Any?> {
        put("userId", ownerUid)
        put("title", title.take(160))
        put("description", description.take(1000))
        put("scheduleType", scheduleType)
        put("triggerAt", triggerAt)
        put("intervalValue", intervalValue)
        put("intervalUnit", intervalUnit)
        put("repeatRuleId", repeatRuleId)
        put("startAt", startAt)
        put("endAt", endAt)
        put("activeDays", activeDays)
        put("soundId", soundId.take(64))
        put("soundEnabled", soundEnabled)
        put("vibrationEnabled", vibrationEnabled)
        put("enabled", enabled)
        put("revision", revision)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
        put("deletedAtMs", deletedAtMs)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("title", title.take(160))
        put("description", description.take(1000))
        put("scheduleType", scheduleType)
        put("triggerAt", triggerAt)
        put("intervalValue", intervalValue)
        put("intervalUnit", intervalUnit)
        put("repeatRuleId", repeatRuleId)
        put("startAt", startAt)
        put("endAt", endAt)
        put("activeDays", activeDays)
        put("soundId", soundId.take(64))
        put("soundEnabled", soundEnabled)
        put("vibrationEnabled", vibrationEnabled)
        put("enabled", enabled)
        put("revision", revision)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
        put("deletedAtMs", deletedAtMs)
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}
