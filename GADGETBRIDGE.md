# Gadgetbridge Setup Guide for buzzit

`buzzit` delivers watch notifications directly through [Gadgetbridge](https://gadgetbridge.org/) using Gadgetbridge's Intent API — without needing phone notifications or Bluetooth permissions.

Official Gadgetbridge references:
* [Gadgetbridge Automation Intents Reference](https://gadgetbridge.org/internals/automations/intents/)
* [Gadgetbridge Notifications Guide](https://gadgetbridge.org/basics/features/notifications/)

## Supported Gadgetbridge Builds

`buzzit` automatically detects the following installed Gadgetbridge packages via Android's `<queries>` manifest declaration:

* `nodomain.freeyourgadget.gadgetbridge` (Standard / F-Droid / Codeberg)
* `nodomain.freeyourgadget.gadgetbridge.nightly` (Nightly builds)
* `nodomain.freeyourgadget.gadgetbridge.debug` (Debug builds)
* `com.espruino.gadgetbridge.banglejs` (Bangle.js Gadgetbridge fork)

---

## 1. Enable Custom Debug Notifications (Direct Watch Alerts Without Phone Notifications)

1. Open **Gadgetbridge** and tap the **sidebar menu**.
2. Go to **Settings → Developer options → Intent API**.
3. Toggle **ON** **Allow Debug Commands**.
4. In the same **Intent API** screen, toggle **ON** **Bluetooth Intent API** so `buzzit` can link and detect watch connect/disconnect events.

---

## 2. Choose Delivery Mode in buzzit Lab

Open **buzzit → Lab**:
* **Phone Mirror Notification OFF (Default):** Sends alerts straight to your watch via Gadgetbridge's Intent API (`Custom` / `PebbleKit` / `Both`) without showing phone notifications.
* **Phone Mirror Notification ON:** Posts standard local phone notifications via `buzzit` (useful if you want phone notifications or Gadgetbridge's Notification Access listener to forward them).

---

## 3. Connection Status Detection

`buzzit` monitors Gadgetbridge availability and connection health automatically:
* Detects if Gadgetbridge is uninstalled or disabled.
* Detects if Gadgetbridge has been force-stopped / closed (`FLAG_STOPPED`).
* Detects if phone Bluetooth is turned off.
* Listens for live `BLUETOOTH_CONNECTED` and `BLUETOOTH_DISCONNECTED` broadcasts from Gadgetbridge.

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


