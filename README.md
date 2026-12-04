# Paisa Trail

An offline-first Android expense tracker that aims to turn UPI payment alerts into categorised spending insights.

> **Status:** early development. Checked items are in the code.

## Features

- [x] Manual expense entry
- [ ] Categories and monthly summaries
- [x] Local storage with Room
- [ ] UPI payment alert parsing (opt-in notification access)
- [ ] Spending charts
- [ ] CSV export

## Stack

Kotlin, Jetpack Compose, Material 3, Room

## Privacy goal

Payment data stays on your device.

## Build

Open in Android Studio, or run `./gradlew assembleDebug` (JDK 17+, Android SDK 35).
GitHub Actions also builds a debug APK on each push.
