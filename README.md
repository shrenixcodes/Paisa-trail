# Paisa Trail

An offline-first Android expense tracker that aims to turn UPI payment alerts into categorised spending insights.

> **Status:** early development. Checked items are in the code.

## Features

- [x] Manual expense entry
- [x] Income tracking, with received and net per month
- [x] Categories and monthly summaries
- [x] Edit entries and pick past dates
- [x] Swipe to delete, with Undo
- [x] Dark mode
- [x] Local storage with Room
- [x] Share a payment SMS to the app to prefill the amount (credits open as income)
- [x] "Add expense" launcher shortcut
- [x] Month-on-month comparison and month-end forecast
- [ ] UPI payment alert parsing (opt-in notification access)
- [x] Daily spending chart
- [x] Monthly budget
- [x] Browse past months
- [x] Search and category filter
- [x] CSV export (share sheet)

## Stack

Kotlin, Jetpack Compose, Material 3, Room

## Privacy goal

Payment data stays on your device: no network permission, and backups and device transfers are switched off.

## Build

Open in Android Studio, or run `./gradlew assembleDebug` (JDK 17+, Android SDK 35).
GitHub Actions also builds a debug APK on each push.
