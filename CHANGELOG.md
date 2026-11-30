# Changelog

All notable changes to **buzzit** are documented in this file.

## [1.1.4] - 2026-11-30

### Fixed
* **Release Startup Crash (`NoSuchMethodException: androidx.work.impl.WorkDatabase_Impl.<init>`):**
  * Upgraded `androidx.work:work-runtime-ktx` from `2.10.5` to `2.11.2` (which pulls Room 2.7+ with AGP 9 R8 strict-full-mode rules and fixes missing `ACCESS_NETWORK_STATE` callback crashes).
  * Added explicit AGP 9 R8 constructor keep rules in `app/proguard-rules.pro` for `RoomDatabase`, `androidx.startup.Initializer`, `ListenableWorker`, and `InputMerger` subclasses so release obfuscation never strips reflection-instantiated constructors.

## [1.1.3] - 2026-11-30

### Fixed
* **Premature Reminder Trigger on App Open / Autostart Toggle:** Fixed a bug where returning to `buzzit` after toggling Background Autostart (or opening the app within 90 seconds of an upcoming schedule) prematurely fired the upcoming reminder. `ON_RESUME` now strictly re-syncs schedules without speculatively firing alerts, early jitter tolerance was tightened from 90 seconds to 3 seconds, and occurrences predating an alert's `updatedAt` timestamp are ignored.
* **Duplicate Execution Guard:** Added a process-wide delivery lock (`DELIVERY_LOCK`) inside `BuzzReminderReceiver.deliverDueReminders` so concurrent AlarmManager and WorkManager wakeups can never double-fire the same alert.

### Added
* **Persistent Background Task Scheduling (Jetpack WorkManager):** Integrated `androidx.work:work-runtime-ktx` (`2.10.5`) alongside `AlarmManager` with a unique delayed `OneTimeWorkRequest` (`BuzzReminderWorker`) and a 6-hour watchdog `PeriodicWorkRequest` (`BuzzWatchdogWorker`, cancelled automatically when idle) to improve background reliability across Android OEMs—while stripping unused WorkManager `ACCESS_NETWORK_STATE` and `FOREGROUND_SERVICE` entries from the merged manifest.

### Improved
* **Permissions & OEM Reliability Handling:** Added smart runtime notification prompt vs. Android Notification Settings routing (`shouldRequestRuntimeNotificationDialog`), multi-OEM background/autostart settings support (Xiaomi HyperOS, ColorOS/OnePlus, Vivo/iQOO, plus clean fallback on Motorola/Pixel/stock Android), device-adaptive wording in **About**, and F-Droid-friendly `dependenciesInfo` stripping in `app/build.gradle.kts`.

## [1.1.2] - 2026-11-30

### Fixed
* **Background Delivery for Both Gadgetbridge Intent API & Phone Mirror Notifications:**
  * Added `WAKE_LOCK` and acquired a short 15-second `PARTIAL_WAKE_LOCK` inside `BuzzReminderReceiver.onReceive()` before calling `goAsync()`, preventing Android/HyperOS from releasing the system wake lock and freezing the background alarm thread before notifications or Gadgetbridge broadcasts finish dispatching.
  * Prioritized `AlarmManager.setAndAllowWhileIdle()` ahead of `setWindow()` when exact alarms are disabled so reminders still wake Android Doze in the background instead of being deferred until the app is opened.
  * Removed redundant `AlarmManager.cancel()` right before re-scheduling the same `PendingIntent` token, added `QUICKBOOT_POWERON` boot receivers, and ensured failed background deliveries are never marked as already triggered.
  * Added `VISIBILITY_PUBLIC` on reminder notifications for clear lock-screen display and R8 keep rules for `BuzzReminderReceiver$*`.
* **HyperOS / Xiaomi Background Autostart Shortcut:** Added a one-tap **Background Autostart** row inside **About → Permissions & Reliability** opening HyperOS's Autostart / App Info screen so scheduled alerts fire reliably even when `buzzit` is closed.

## [1.1.1] - 2026-11-30

### Fixed
* **Scheduled Reminders Not Firing (Both Phone Mirror ON & OFF):**
  * Refactored `BuzzReminderReceiver` to run inside `goAsync()` on a dedicated background thread with high-priority foreground broadcast delivery (`FLAG_RECEIVER_FOREGROUND`), preventing Android/HyperOS main-thread receiver stalls and background queue throttling.
  * Switched `BuzzDatabase` to a process-wide thread-safe singleton (`BuzzDatabase.getInstance`) to eliminate concurrent WAL helper close/lock conflicts between the UI repository, scheduler, and alarm receiver.
  * Fixed stale persisted `watchConnected = false` state from blocking scheduled Gadgetbridge intent reminders after reconnecting while the app was closed.
  * Prioritized `AlarmManager.setWindow` (60s tight window) ahead of `setAndAllowWhileIdle` when exact alarms are disabled, passed exact target reminder IDs into the alarm `PendingIntent`, and fixed early-alarm firing and 20-minute deduplication bugs when toggling or editing reminders.
  * Re-synced pending alarms and checked overdue catch-up reminders on app resume (`ON_RESUME`), added live UI refresh via internal delivery broadcast (`ACTION_REMINDER_DELIVERED`), and fixed `DatePicker` UTC date offset for Single Date reminders.
  * Added clear next-alert schedule time feedback when saving or enabling reminders, plus validation blocking re-enabling expired single-date reminders until updated.

## [1.1.0] - 2026-11-30

### Added
* **Phone Mirror Notification Mode:** Added a toggle in **Bridge Lab** (stored in SQLite and included in v3 SHA-256 backups) letting you switch between direct watch alerts via the **Gadgetbridge Intent API** (no phone notification needed) and local **Phone Mirror** notifications via `buzzit`.
* **Debug Intent API Setup Guide in Lab:** Added a responsive step-by-step **How to Enable Debug Intent API** card inside **Bridge Lab** (`Sidebar → Settings → Developer options → Intent API → Allow Debug Commands`).
* **AI Transparency Policy:** Added `aipolicy.md` and an **AI Transparency** section to `README.md`.

### Improved
* **Live Gadgetbridge Connection & Health Detection:** Added live monitoring for Gadgetbridge installed/enabled state, force-stopped/closed state (`FLAG_STOPPED`), phone Bluetooth adapter state, and Gadgetbridge `BLUETOOTH_CONNECTED` / `BLUETOOTH_DISCONNECTED` broadcasts, surfacing clear **Disconnected** badges and **Open Gadgetbridge** / **Reconnect** actions on Home and Lab.
* **SQLite Schema v4 & Backup Format v3:** Persisted `phone_mirror_enabled` and `watch_connected` cleanly with automatic migration and full backward compatibility for v1 and v2 backups.
* **Lifecycle Cleanup:** Added proper receiver unregistration and coroutine scope cancellation in `BuzzRepository.release()`.

### Fixed
* **About Page Permission Settings Navigation:** Fixed **Notifications** (`Tap to allow notifications`) not opening Android settings on HyperOS / Android 13–16 after prior denial, and hardened fallback intent handling for **Alarms & Reminders** and **Disable Battery Optimization**.

## [1.0.0] - 2026-11-29

### Added
* **Gadgetbridge Notification Bridge:** Full local integration using Gadgetbridge's Intent API (`Custom`, `PebbleKit`, and `Both` modes) plus Android 11+ `<queries>` package discovery and direct app launch.
* **Strict Link / Unlink Control:** Persisted bridge link state in SQLite that blocks test alerts, Buzz Now, and background notifications whenever unlinked.
* **Home Dashboard:** Top-pinned brand header, center-fitted status cards, one-tap **Test Notification**, live **Reminder Readiness** progress indicator, and compact counters (`K`/`M`) for active alerts and total sent notifications.
* **Buzz Alert Manager:** Responsive Add/Edit modal popup, **Every Day / Selected Days / Single Date** reminders, optional **Medium / Strong** phone vibration with in-form test button, center-fitted 2-items-per-page list with pagination, and one-tap **Buzz Now**.
* **Bridge Lab:** Watch display name editor, customizable test notification title/message/vibration persisted in SQLite with default fallbacks and reset option, intent method selector, and Gadgetbridge setup checklist.
* **About & System Controls:** Icon-enhanced **System / Light / Dark / AMOLED** themes, softened **Wallpaper Dynamic Colors**, live **Notifications / Alarms & Reminders / Disable Battery Optimization** manager, **SHA-256 verified Backup & Restore** (alerts + Lab settings), **Clear All App Data** confirmation dialog, and plain-language offline privacy notice.
* **Resilient Single-Alarm Scheduler:** Uses `AlarmClock` / `setExactAndAllowWhileIdle` when exact alarms are enabled, and automatically falls back to `setAndAllowWhileIdle` with Doze catch-up and deduplication when exact alarms are disabled or battery optimization is active.
* **Security & Hardening:** Zero `INTERNET`, `BLUETOOTH`, or `LOCATION` permissions, parameterized SQLite WAL database (`PRAGMA secure_delete = ON` + `CHECK` constraints), two-pass XSS/HTML/script/BiDi input validation, monochrome notification status icon (`ic_stat_buzzit`), and R8 full-mode release optimization targeting Android 16 (SDK 36).
