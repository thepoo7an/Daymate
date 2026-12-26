# DayMate — Release Notes

## Version 1.0.2 (versionCode 3)
Integrated the latest app update from `main`: refreshed launcher icon and
background assets, updated UI design/theme and Home/Calendar/Reminders/
Editor/Settings screens, scheduler and alarm ringing/playback improvements,
and a smarter time-window recurrence calculation. The 1.0.1 launch-crash fix
(lazy-guarded Firebase) and the recurrence `startAt` underflow fix are
preserved on top of the update; full unit-test suite runs in CI.

## Version 1.0.1 (versionCode 2)
Hotfix for a launch crash in 1.0.0: constructing the repository eagerly touched
`FirebaseFirestore.getInstance()`/`Firebase.auth`, which throws when the APK is
built without `google-services.json` (no default FirebaseApp). The cloud
repository now resolves Firebase lazily and only when actually configured, so
the offline-first app starts normally. Regression smoke test added
(`DayMateStartupSmokeTest`); CI now runs the full unit-test suite.

## Version 1.0.0 (versionCode 1)
Initial production-structured release of **DayMate** (`com.daymate.app`):
- Persian-first RTL interface with default Dark theme, Light/System alternatives, and scalable `Vazirmatn` + `JetBrains Mono` typography.
- Live digital clock with seconds and accurate Borkowski Jalali / Gregorian calendar switching.
- Full offline-first Room persistence for appointments, recurring reminders, reminder history, and idempotent alarm tracking.
- Persistent looping alarm playback service with lock-screen ringing activity, stop/acknowledge, and 5/10/15/30 minute snooze actions.
- Boot, update, clock, date, timezone, and exact-alarm permission recovery receivers.
- Persian voice assistant with text fallback and mandatory delete confirmation dialog, plus optional TTS announcements.
- Three Jetpack Glance home-screen widgets.
- Local JSON backup & restore via SAF and optional Google Sign-In + Firestore cloud sync behind explicit user consent.
