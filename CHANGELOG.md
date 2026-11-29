# Changelog

All notable changes to **buzzit** are documented in this file.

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
