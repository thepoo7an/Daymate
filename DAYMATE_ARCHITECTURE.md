# DayMate — Architecture Specification

## Overview
DayMate follows **MVVM + Clean Architecture** with unidirectional `StateFlow` state management and offline-first persistence.

## Package Layout (`com.daymate.app`)
- `core/` — Common helpers (`UiState`, `PersianDigits`, privacy-safe logger), Borkowski `JalaliCalendarEngine`, Material 3 theme (`Vazirmatn` + `JetBrains Mono`), notification channels, contextual permission checks.
- `domain/` — Pure Kotlin models, `RecurrenceCalculator` (DST-safe wall-clock scheduling), `ReminderValidator`, `ConflictResolver`, `VoiceCommandParser`.
- `data/` — Room database (`DayMateDatabase`), DAOs, entities, DataStore `UserPreferences`, Firebase Auth/Credential Manager helper, Firestore `DayMateCloudRepository` (named DB ID), WorkManager `SyncWorker`, and unified offline-first `DayMateRepository`.
- `scheduler/` — `AlarmScheduler`, `AlarmReceiver`, `AlarmPlaybackService` (Foreground Service `mediaPlayback`), `AlarmRingingActivity`, `BootReceiver`, `TimeChangeReceiver`, `RescheduleManager`.
- `voice/` — `PersianVoiceManager` (`SpeechRecognizer` `fa-IR` + `TextToSpeech`).
- `backup/` — Moshi versioned JSON `BackupManager`.
- `widget/` — Jetpack Glance widgets (`ClockDateWidget`, `TodayAppointmentsWidget`, `NextReminderWidget`).
- `di/` — `DayMateContainer` manual constructor-injection container.
- `presentation/` — Adaptive Compose UI (`HomeScreen`, `CalendarScreen`, `RemindersScreen`, `SettingsScreen`, editor sheets, `VoiceAssistantSheet`).

## Notable Engineering Decision: Manual DI Container vs Hilt
This workspace uses **AGP 9.1.1 + Kotlin 2.4.21** with built-in Kotlin support. Manual constructor injection via `DayMateContainer` avoids Hilt Gradle plugin / Kotlin metadata version conflicts while keeping full Clean Architecture layering and testability.
