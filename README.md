# buzzit

[![Build & Verify buzzit (Test Only)](https://github.com/mskian/buzzit/actions/workflows/android-build-test.yml/badge.svg)](https://github.com/mskian/buzzit/actions/workflows/android-build-test.yml)  

A lightweight, 100% offline Android notification scheduler and watch alert companion powered by the [Gadgetbridge](https://gadgetbridge.org/) Intent API.

Built with Kotlin, Jetpack Compose, Material 3 Expressive design, and local SQLite storage — targeting **Android 16 (SDK 36)** with zero internet, Bluetooth, or location permissions.

- **Repository:** [https://github.com/mskian/buzzit](https://github.com/mskian/buzzit)
- Download Signed **APK** from release Page  

---

## Screenshots

| Home | Buzz | Lab | Permissions and Themes |
| :--: | :--: | :--: | :--: |
| <img src="screenshots/1.jpg" width="200" alt="Home"> | <img src="screenshots/2.jpg" width="200" alt="buzz"> | <img src="screenshots/3.jpg" width="200" alt="Lab"> | <img src="screenshots/4.jpg" width="200" alt="Permissions and Themes"> |

---

## Concept

Many xiaomi smartwatches (such as the **Redmi Watch 5 Lite**) stay reliably connected to Android through **Gadgetbridge** without needing cloud-heavy vendor apps. **buzzit** focuses on one clean job: letting you create custom scheduled watch reminders and instant buzz tests locally on your phone, then handing them off to Gadgetbridge using its documented Android Intent API and local notifications.

Instead of competing for your watch's Bluetooth connection or running heavy background services, **buzzit** stays completely offline, schedules only a single next-up alarm at a time, and keeps all your alerts, counts, and preferences strictly on your device.

---

## Features

### Home
* Pinned top brand header with clean, center-fitted status cards.
* Live **Gadgetbridge Link** status badge (`Linked`, `Unlinked`, or `Not Installed`) and active intent mode pill.
* One-tap **Test Notification** right on Home (uses your saved custom test title, message, and vibration config from Lab).
* **Reminder Readiness** bar tracking Notifications, Alarms & Reminders, and Battery Optimization status.
* Compact metric cards (`42`, `1.2K`, `10K`) for **Active Buzzes** and **Sent Notifications** backed by SQLite.

### Buzz
* Clean paginated alert list (**2 alerts per page**, center-fitted) displaying titles, schedule badges, vibration badges, and compact page/total counters.
* Responsive **Add / Edit** popup dialog with multiline error handling, input counters, and strict XSS/HTML sanitization.
* Flexible scheduling modes:
  * **Every Day**
  * **Selected Days** (pick any combination of Sun–Sat)
  * **Single Date** (date + time picker)
* Optional phone vibration (**Medium** or **Strong**) with an in-form **Test Vibration** button.
* Quick **Buzz Now** trigger, per-alert toggle switch, edit, and delete confirmation dialog.

### Bridge Lab
* Strict **Link / Unlink** control stored in SQLite — when unlinked, notifications and test alerts are blocked until you link again.
* Direct **Open App** shortcut to launch Gadgetbridge.
* Persistent **Notification Intent Method** selector (`Custom`, `PebbleKit`, or `Both`).
* Persistent **Watch Display Name** and **Custom Test Notification** (title, message, vibration toggle, and Medium/Strong strength) saved in SQLite with default fallbacks and a one-tap Reset button.
* Built-in **Quick Setup & Checklist** for Gadgetbridge notifications and intents.

### About
* Expressive theme selector (**System**, **Light**, **Dark**, **AMOLED**) plus softened **Wallpaper Dynamic Colors** (Android 12+).
* **Permissions & Reliability** manager with live Checked / Not Enabled status icons for:
  * **Notifications**
  * **Alarms & Reminders**
  * **Disable Battery Optimization** (ideal for xiaomi HyperOS)
* **SHA-256 Verified Backup & Restore** (JSON format v2 backing up both buzz alerts and Lab settings, with v1 backward compatibility and a 2 MB safety cap).
* **Clear All App Data** with confirmation dialog to wipe alerts, reset counters, cancel alarms, clear notifications, and restore defaults.

---

## How It Works

```text
+-------------------------------------------------------------------+
|                             buzzit                                |
|  SQLite WAL DB (alerts, settings, delivery stats)                 |
|  Single-Alarm Scheduler (AlarmClock -> Exact -> AllowWhileIdle)   |
+---------------------------------+---------------------------------+
                                  |
                  (Only when Bridge is Linked)
                                  |
            +---------------------+---------------------+
            v                                           v
  Gadgetbridge Intent API                     Local Android Notification
  - DEBUG_SEND_NOTIFICATION                   + ALARM-usage Phone Haptics
  - com.getpebble.action.SEND_NOTIFICATION    (Forwarded by Gadgetbridge)
            |                                           |
            +---------------------+---------------------+
                                  v
                            Gadgetbridge
                                  |
                                  v
                     Connected Watch (e.g. Redmi Watch 5 Lite)
```

1. **Zero Bluetooth Contention:** Gadgetbridge maintains the sole Bluetooth connection to your watch.
2. **Battery-Friendly Scheduling:** `BuzzReminderScheduler` registers only **one** `AlarmManager` entry for the soonest upcoming alert. If **Alarms & Reminders** is disabled or **Battery Optimization** is active, it gracefully falls back to `setAndAllowWhileIdle` with a Doze catch-up window and a 20-minute deduplication guard.
3. **Android 11–16 Package Visibility:** Uses a minimal `<queries>` block in `AndroidManifest.xml` to detect, launch, and send targeted broadcasts to installed Gadgetbridge packages.

---

## Setup & Usage

1. **Install & Pair in Gadgetbridge:** Ensure your watch is paired and connected inside [Gadgetbridge](https://gadgetbridge.org/).
2. **Configure Gadgetbridge Settings:** Follow the step-by-step instructions in [GADGETBRIDGE.md](GADGETBRIDGE.md) to enable notification access, allow `buzzit` alerts, turn on screen-on notifications, and enable Gadgetbridge intents.
3. **Check Permissions in `buzzit`:** Open **About → Permissions & Reliability** and enable **Notifications**, **Alarms & Reminders**, and **Disable Battery Optimization** (recommended on HyperOS / Xiaomi devices).
4. **Link Bridge:** Open **Lab**, tap **Link Bridge**, choose your preferred **Notification Intent Method** (`Both` recommended), and tap **Send Test**.
5. **Schedule Alerts:** Open **Buzz → + Add**, enter your title, optional description, schedule, and optional vibration strength, then tap **Save**.

---

## Permissions Used

`buzzit` requests **zero** `INTERNET`, `BLUETOOTH`, or `LOCATION` permissions:

| Permission | Purpose |
| :--- | :--- |
| `POST_NOTIFICATIONS` | Show scheduled and test buzz notifications locally on your phone |
| `VIBRATE` | Trigger optional Medium or Strong phone vibration patterns |
| `SCHEDULE_EXACT_ALARM` | Fire scheduled alerts on time (gracefully falls back if disabled) |
| `RECEIVE_BOOT_COMPLETED` | Restore your next scheduled reminder after a phone reboot |

---

## Tech Stack

* **Language:** Kotlin `2.4.20`
* **UI:** Jetpack Compose (`compose-bom:2026.04.01`), Material 3 Expressive components & AutoMirrored Rounded icons
* **Storage:** Native Android SQLite (`SQLiteOpenHelper` with WAL mode, `PRAGMA secure_delete = ON`, `CHECK` constraints, indexed pagination)
* **SDK & Build:** Compile/Target SDK `36` (Android 16), Min SDK `26` (Android 8.0), AGP `9.5.0`, Gradle `9.6.0`, Java `21` (bytecode target JVM 17), R8 Full Mode + Resource Shrinking
* **Tested Hardware:** Xiaomi Redmi Note 13 Pro 5G (HyperOS) + Redmi Watch 5 Lite via Gadgetbridge

---

## Building From Source

### Prerequisites
* JDK 21 (Temurin recommended)
* Android SDK with `platforms;android-36` and `build-tools;36.0.0`
* Gradle 9.6.0

### Commands

```bash
# Clone the repository
git clone https://github.com/mskian/buzzit.git
cd buzzit

# Compile debug & release Kotlin sources and run Android Lint
gradle --no-daemon compileDebugKotlin compileReleaseKotlin lintDebug

# Build a debug APK locally
gradle --no-daemon assembleDebug
```

For signed release builds, set `ANDROID_KEYSTORE_FILE`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` environment variables before running `gradle assembleRelease`.

---

## Documentation

* [Gadgetbridge Setup Guide](GADGETBRIDGE.md)
* [Changelog](CHANGELOG.md)
* [Privacy Policy](PRIVACY.md)
* [Security Policy](SECURITY.md)
* [License (GNU GPLv3)](LICENSE)

---

## AI Transparency

**buzzit** was developed with the assistance of **AI** for code generation, UI iteration, debugging, and documentation under human direction and real-device testing.

The app itself includes **no AI SDKs, no cloud APIs, and no internet permission** — everything runs 100% offline on your device. Read the full [AI Usage Policy](aipolicy.md) for details.  

## License

This project is licensed under the **GNU General Public License v3.0** — see the [LICENSE](LICENSE) file for full details.
