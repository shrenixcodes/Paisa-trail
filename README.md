# Paisa Trail

[![Build](https://github.com/shrenixcodes/Paisa-trail/actions/workflows/build.yml/badge.svg)](https://github.com/shrenixcodes/Paisa-trail/actions/workflows/build.yml)

An offline-first Android expense tracker built for UPI. Log spending and income in seconds, see where the month is going, and turn payment SMS and notifications into entries with a tap. Your data never leaves your phone.

<p>
  <img src="docs/screenshots/home.png" width="260" alt="Month summary with budget, forecast and category breakdown">
  <img src="docs/screenshots/list.png" width="260" alt="Expenses grouped by day">
  <img src="docs/screenshots/add.png" width="260" alt="Adding an expense">
</p>

## Download

Get the latest APK from [Releases](https://github.com/shrenixcodes/Paisa-trail/releases) and install it (Android 8.0+).
Every build is signed with the same key, so new versions install over old ones and keep your data. From 0.4.0 on, the app updates itself.

## Features

- **Fast entry**: amount, category, note and date in one sheet; keyboard Next/Done flow; edit or delete any entry, with Undo
- **Income too**: salary, refunds and gifts, with received and net per month
- **Month at a glance**: total spent, daily chart, category breakdown, change vs last month, a month-end forecast and a 6-month trend you can tap through
- **Monthly budget**: amount left, and a warning when you're on pace to go over
- **From UPI to entry**
  - Share a bank SMS to Paisa Trail and the amount is filled in (credits open as income)
  - Optional payment capture: reads payment notifications from UPI and bank apps and offers each one as a tap-to-add notification
- **Repeating entries**: rent, subscriptions or salary added every month automatically
- **Your own categories**, with emoji
- **Search and filter** by note, category or income
- **Home-screen widget** with this month's spending and a quick Add button
- **App lock** with fingerprint or screen-lock PIN; hides content in Recents
- **Backup**: export to CSV and import it back (duplicates skipped)
- **Quick add from anywhere**: Quick Settings tile, an optional pinned notification with + Expense / + Income, launcher shortcuts and the widget
- **In-app updates**: checks GitHub once a day (or from the menu) and installs new versions on tap
- **Accessible**: TalkBack-friendly labels and headings, large-text layouts, and respects the phone's "Remove animations" setting
- **Dark mode**, splash screen, haptics and restrained motion

## Privacy

- Internet is used for one thing only: asking GitHub for the newest release and downloading it when you tap **Update**. Your entries are never sent anywhere.
- Cloud backup and device-to-device transfer are switched off for the database; use **Export CSV** to move data.
- Payment capture is off until you grant notification access, and it saves nothing on its own.

## How it's built

Kotlin, Jetpack Compose (Material 3), Room, Glance and BiometricPrompt. One activity, no DI framework, no network layer.

| File | What it does |
| --- | --- |
| `HomeScreen.kt` | The whole UI: summary card, list, add/edit sheet, dialogs |
| `Data.kt` | Room database, DAO and migrations (v1 → v2 adds income, v2 → v3 adds repeats) |
| `Money.kt` | Rupee parsing and Indian-grouped formatting (₹1,23,456.78), forecast |
| `Share.kt` | Finds the amount in SMS text, tells credits from debits, skips OTPs and promos |
| `Csv.kt` | Formula-safe CSV export and an RFC 4180 importer |
| `Recurring.kt` | Monthly repeat rules and catch-up when the app opens |
| `PaymentListener.kt` | Opt-in notification listener for payment capture |
| `SpendWidget.kt` | Glance home-screen widget |

## Tests

- **Unit tests** (JVM): amount parsing and formatting, SMS parsing, CSV round trips, repeat scheduling.
- **Emulator tests** (on every push, in GitHub Actions): the database upgrade from the first version keeps existing data; add → edit → delete → Undo; shared SMS open prefilled as expense or income; custom categories and monthly repeats; repeat catch-up and the widget total against a real Room database. The screenshots above are captured by the same run.

## Build

```sh
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug
./gradlew testDebugUnitTest    # unit tests
```

Needs JDK 17+ and Android SDK 37.

## Roadmap

- Splitting a payment across categories
- Play Store release with its own signing key
