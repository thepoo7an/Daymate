# DayMate — Product Requirements Document (PRD)

**Version:** 1.0.0  
**Package ID:** `com.daymate.app`  
**Default Locale:** Persian (`fa-IR`, RTL)  
**Default Calendar:** Jalali (Solar Hijri) with Gregorian alternative  
**Default Theme:** Dark (with Light & System options)

## Core Features
- Live digital clock with seconds, weekday, Jalali date, and alternate Gregorian date.
- Appointment management (CRUD, location, notes, duration, multi pre-event alerts).
- Personal & recurring reminders (one-time, daily, weekly, monthly, custom weekdays, minute/hour intervals, time windows).
- Persistent looping alarm playback until explicit user acknowledgment or snooze.
- Reminder history log and idempotent alarm execution tracking.
- Persian voice assistant (`SpeechRecognizer` + text fallback) with confirmation gate before delete.
- Text-to-Speech announcements for reminders (optional).
- Three Jetpack Glance home-screen widgets (Clock/Date, Today's Appointments, Next Reminder).
- Local versioned JSON backup & restore using Storage Access Framework.
- Optional Google Sign-In + Cloud Firestore synchronization (disabled by default; explicit consent required).
- Samsung One UI / Android system health & permission checklist.

## Offline-First Policy
No login, account, or internet connection is required for installation or any core feature. Room is the authoritative local source of truth.
