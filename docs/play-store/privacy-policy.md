# Zovara: Anti-Theft Guard — Privacy Policy

_Last updated: 26 December 2026 (Phase 4 guards)_

Zovara is an Android anti-theft app. This policy explains what data Zovara uses and why.

## Data Zovara uses

- **Location** — to show your phone's current and last known location if it is lost or stolen. With **Live Tracking** (Phase 2, off by default), Zovara collects location in the background about every 30 seconds **only after you read the in-app disclosure and tap "I agree"**. A notification stays visible while live tracking is on, and you can turn it off any time in the Remote tab.
- **Camera** — to take an intruder selfie after a wrong PIN entry inside Zovara (including the USB Guard and Lost Mode screens). Photos are stored in the app's private storage on your device.
- **SIM information** — a SIM fingerprint (operator/country/network) to detect SIM changes.
- **Trusted contact** — the name and number you enter, shown on the Lost Mode screen.
- **IMEI** — only if you save it yourself, for police reporting and IMEI blocking.
- **PIN** — stored only as a salted hash, never in plain text.
- **Device ID, pairing code, paired phone, remote command history** (Phase 2) — to pair your phones and send Locate / Alarm / Lock / Lost Mode commands between them.
- **USB/charger connection events** (USB Guard, optional) — logged on-device when a cable is connected while USB Guard is on.
- **Low battery events** (Low Battery Guard, optional, on by default) — at 10% battery Zovara saves the last known location on-device, logs the event, and posts a notification. Nothing is uploaded.
- **Fake Power Off events** (optional) — when you trigger the decoy shutdown screen, Zovara silently saves the current location on-device and logs the event. Zovara does not use an Accessibility Service.
- **GPS satellite information** — the satellite check reads satellite signal data on-device to display it to you; it is not stored or sent anywhere.
- **Trigger history** — typed security events (USB, SIM, low battery, Fake Power Off, wrong PIN, settings changes) stored only on your device; clearing it requires your PIN.

## Map tiles (Phase 3)

The Track tab shows a map. Map tile images are downloaded from **OpenStreetMap** (street view) or **Esri World Imagery** (satellite view) servers. Like any map app, this reveals the approximate map area being viewed (tile coordinates) and your IP address to those tile servers. Zovara sends no account, device ID, or tracking identifier with tile requests, and loads no remote code (no WebView). If you never open the Track tab, no tile requests are made.

## Cloud storage (Phase 2)

Cloud sync is **not live yet**. Until the Firebase project is configured, all data above stays on your device and nothing is uploaded to Zovara/Firebase (map tile requests in the Track tab are the only network traffic, described above). After Firebase setup and sign-in, live-tracking location points, device/pairing info, and command history will be stored in the owner's Firebase (Firestore) project so paired phones can sync, and remote commands will be delivered by push notification (FCM). This policy will be updated again before cloud sync is enabled for users. Intruder selfies and your PIN are never uploaded.

## What Zovara does not do

- Zovara does not sell your data and contains no ads or analytics trackers.
- Zovara does not request SMS or call-log permissions. Remote commands use push/backend, never SMS.
- Live tracking is never secret: it needs your explicit consent and always shows a notification.

## Permissions

Location (including background location only for opt-in live tracking), internet (map tiles only), camera, notifications, foreground service, boot restart (only to resume live tracking you left on), device admin, and motion sensors are used only for the anti-theft features described in the app, with your consent.

## Your control

Turn live tracking and USB Guard off any time in the app. You can remove permissions, clear app data, or uninstall Zovara at any time. Uninstalling deletes on-device Zovara data. After cloud launch, account/data deletion instructions will be added here.

## Contact

GitHub: https://github.com/samiul-zovara/zovara-anti-theft-guard
