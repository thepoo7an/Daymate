# DayMate — Test Plan

## Automated Unit Tests (`DayMateUnitTest.kt`)
- Jalali ↔ Gregorian conversion round-trip & known reference dates (Nowruz, leap years 1399/1403/1404).
- Month lengths (31/30/29/30) and Persian weekday indexing (Saturday = 0 .. Friday = 6).
- `RecurrenceCalculator`: one-time, daily wall-clock preservation, weekly, custom weekdays, monthly 31-day clamping, interval minutes/hours, time window, end boundaries, snooze.
- `ReminderValidator`: empty title, oversized strings, invalid intervals, end <= start.
- `ConflictResolver`: revision priority, updatedAt tie-breaker, local preservation on equal state.
- `VoiceCommandParser`: create reminder, interval reminder, create appointment, list today, upcoming appointment, delete confirmation gate, ambiguous fallback.

## Automated Local DB & Backup Tests (`DayMateDatabaseRobolectricTest.kt`)
- Room CRUD operations for appointments and reminders.
- Soft-delete exclusion from active queries.
- Idempotent duplicate rejection on `alarm_instances(reminderId, scheduledAt)`.
- JSON backup validation (schema version check, blank field rejection).

## Manual Target-Device Test Matrix (Samsung Galaxy A57 / One UI)
- Normal foreground operation, locked screen ringing, background execution, process kill recovery.
- Device reboot (`BOOT_COMPLETED`), battery saver, Doze, Do Not Disturb respect.
- Offline creation/firing & reconnect cloud sync.
- Timezone change, manual clock change, exact alarm permission toggle.
