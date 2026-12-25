# DayMate — Database Schema Specification

## Local Database (Room SQLite — `daymate.db`, v1)
All primary keys are UUID strings. Absolute timestamps are stored in UTC Unix epoch milliseconds alongside IANA `timezoneId` identifiers. Destructive migrations are disabled; future changes must register explicit `Migration` objects in `DayMateDatabase.ALL_MIGRATIONS`.

### Tables
1. `repeat_rules` — `id`, `frequency`, `interval`, `weekDays`, `monthDay`, `startAt`, `endAt`, `timezoneId`
2. `appointments` — `id`, `title`, `description`, `location`, `startAt`, `endAt`, `timezoneId`, `repeatRuleId` (FK `SET_NULL`), `preAlertMinutes`, `status`, `revision`, `createdAt`, `updatedAt`, `deletedAt`
3. `reminders` — `id`, `title`, `description`, `scheduleType`, `triggerAt`, `intervalValue`, `intervalUnit`, `repeatRuleId` (FK `SET_NULL`), `startAt`, `endAt`, `activeDays`, `soundId`, `soundEnabled`, `vibrationEnabled`, `isEnabled`, `revision`, `createdAt`, `updatedAt`, `deletedAt`
4. `alarm_instances` — unique index `(reminderId, scheduledAt)` for idempotent duplicate prevention, FK `CASCADE` to `reminders`
5. `reminder_history` — `id`, `reminderId` (FK `CASCADE`), `reminderTitle`, `scheduledAt`, `actualTriggeredAt`, `acknowledgedAt`, `actionType`, `snoozedUntil`
6. `sync_queue` — offline outbox with `retryCount`, `lastAttemptAt`, `syncStatus`
7. `app_settings` — generic key-value settings exported with JSON backup

## Optional Cloud Schema (Firestore Enterprise)
Strictly owner-isolated under `/users/{userId}/`:
- `/users/{userId}/appointments/{appointmentId}`
- `/users/{userId}/reminders/{reminderId}`
- `/users/{userId}/repeatRules/{ruleId}`

All reads/writes enforce `request.auth != null && request.auth.uid == userId`, schema validation, bounded string lengths, immutable `createdAt`, and `<= request.time`.
