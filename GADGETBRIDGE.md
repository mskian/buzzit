# Gadgetbridge Setup Guide for buzzit

`buzzit` delivers watch notifications through [Gadgetbridge](https://gadgetbridge.org/) without requesting Bluetooth permissions or competing for your watch connection.

Official Gadgetbridge references:
* [Gadgetbridge Notifications Guide](https://gadgetbridge.org/basics/features/notifications/)
* [Gadgetbridge Automation Intents Reference](https://gadgetbridge.org/internals/automations/intents/)

---

## Supported Gadgetbridge Builds

`buzzit` automatically detects the following installed Gadgetbridge packages via Android's `<queries>` manifest declaration:

* `nodomain.freeyourgadget.gadgetbridge` (Standard / F-Droid / Codeberg)
* `nodomain.freeyourgadget.gadgetbridge.nightly` (Nightly builds)
* `nodomain.freeyourgadget.gadgetbridge.debug` (Debug builds)
* `com.espruino.gadgetbridge.banglejs` (Bangle.js Gadgetbridge fork)

---

## Step-by-Step Setup

### 1. Pair & Connect Your Watch in Gadgetbridge
1. Open **Gadgetbridge** and verify your watch (e.g., **Redmi Watch 5 Lite**) is connected.
2. Confirm Android **Notification Access** is enabled for Gadgetbridge in Android Settings.

### 2. Configure Gadgetbridge Notification Settings
Open **Gadgetbridge → Settings → Notification settings**:
1. **App Notifications / Blacklist:** Make sure **buzzit** is **allowed** (not blacklisted).
2. **Send notifications when screen is on:** Turn this **ON** if you want test notifications from `buzzit` to vibrate your watch immediately while your phone screen is awake.
3. **Do Not Disturb / Quiet Hours:** Check that Gadgetbridge is not muted during your test window.

### 3. Enable Gadgetbridge Intents (For Direct Broadcasts)
In **Gadgetbridge → Settings**:
* Enable **Bluetooth Intent API** (allows `buzzit`'s **Link Bridge** action to request a watch reconnect via `nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_CONNECT`).
* Enable **PebbleKit** notifications (supports `com.getpebble.action.SEND_NOTIFICATION` with `PEBBLE_ALERT`).
* Optionally enable **Allow Debug Commands** under Gadgetbridge Developer / Debug settings (supports `nodomain.freeyourgadget.gadgetbridge.command.DEBUG_SEND_NOTIFICATION`).

### 4. Link Bridge in buzzit
1. Open **buzzit → Lab**.
2. Confirm the status card shows **Gadgetbridge Detected**.
3. Tap **Link Bridge**.
4. Choose your **Notification Intent Method**:
   * **Custom:** Sends Gadgetbridge's `DEBUG_SEND_NOTIFICATION` broadcast (`type=GENERIC_SMS`, `sender`, `subject`, `title`, `body`).
   * **PebbleKit:** Sends `com.getpebble.action.SEND_NOTIFICATION` (`messageType=PEBBLE_ALERT`, `sender=buzzit`, `notificationData`).
   * **Both (Recommended):** Dispatches both broadcasts alongside `buzzit`'s local Android notification for maximum watch compatibility.
5. Tap **Send Test** to confirm delivery to your watch.

---

## Link / Unlink Behavior

* **Linked:** `buzzit` dispatches scheduled alerts, **Buzz Now**, **Home Test Notification**, and **Lab Send Test** to Gadgetbridge and posts local alerts.
* **Unlinked:** All notification dispatches and test triggers are blocked until you tap **Link Bridge** again. You can still edit and save alert schedules and custom test text while unlinked.

---

## Xiaomi / HyperOS Tips

To ensure scheduled alerts fire on time when the screen is off:
1. Open **buzzit → About → Permissions & Reliability** and enable:
   * **Notifications**
   * **Alarms & Reminders**
   * **Disable Battery Optimization** (set to **No restrictions**)
2. Apply **No restrictions** battery settings to **Gadgetbridge** as well so HyperOS does not stop Gadgetbridge's background watch service.

---

## Troubleshooting

| Issue | Fix |
| :--- | :--- |
| **Gadgetbridge Not Found** in Lab | Install a supported Gadgetbridge build and reopen `buzzit`. |
| Watch doesn't vibrate while testing with screen unlocked | Enable **Send notifications when screen is on** in Gadgetbridge Notification settings. |
| **Test Notification** says Bridge is unlinked | Open **Lab** (or **Home**) and tap **Link Bridge**. |
| Scheduled reminders arrive slightly late | Open **About → Permissions & Reliability** and enable **Alarms & Reminders** and **Disable Battery Optimization**. |
