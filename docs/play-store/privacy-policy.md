# Zovara: Anti-Theft Guard — Privacy Policy

_Last updated: 26 December 2026 (v1.5 Accessibility Shield + map upgrade)_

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
- **Fake Power Off events** (optional) — when you trigger the decoy shutdown screen, Zovara silently saves the current location on-device and logs the event.
- **Accessibility Shield** (optional, **off by default**; you enable "Zovara Shield" yourself in Android Settings → Accessibility) — watches only for the power menu, Zovara uninstall/app-info/Device Admin screens, and optionally the Settings app, and shows a PIN gate. It does **not** read messages, chats, passwords, or app content. On those system screens only, it checks on-device whether the screen mentions "Zovara" / "Power off" so other apps' pages are not blocked; that text is discarded immediately, never stored or sent. Shield attempts (time + type) are logged in the on-device trigger history.
- **Location trail + home point** — saved location points (live tracking + manual fixes, max 500) and an optional home point/geofence radius, stored only on your device. You can clear the trail/home with your PIN in the Track tab. Geofence leaving/returning events are logged on-device and notified locally.
- **Address lookup** — the Track tab address line uses Android's Geocoder, which may send the coordinates to your device maker's geocoding service to return a street address. Offline, Zovara shows coordinates instead.
- **GPS satellite information** — the satellite check reads satellite signal data on-device to display it to you; it is not stored or sent anywhere.
- **Trigger history** — typed security events (USB, SIM, low battery, Fake Power Off, wrong PIN, shield, geofence, settings changes) stored only on your device; clearing it requires your PIN.

## Map tiles (Phase 3)

The Track tab shows a map. Map tile images are downloaded from **OpenStreetMap** (street view), **Esri World Imagery** (satellite view), or **CARTO** (dark view) servers. Like any map app, this reveals the approximate map area being viewed (tile coordinates) and your IP address to those tile servers. Zovara sends no account, device ID, or tracking identifier with tile requests, and loads no remote code (no WebView). If you never open the Track tab, no tile requests are made.

## Cloud storage (Phase 2)

Cloud sync is **not live yet**. Until the Firebase project is configured, all data above stays on your device and nothing is uploaded to Zovara/Firebase (map tile requests in the Track tab are the only network traffic, described above). After Firebase setup and sign-in, live-tracking location points, device/pairing info, and command history will be stored in the owner's Firebase (Firestore) project so paired phones can sync, and remote commands will be delivered by push notification (FCM). This policy will be updated again before cloud sync is enabled for users. Intruder selfies and your PIN are never uploaded.

## What Zovara does not do

- Zovara does not sell your data and contains no ads or analytics trackers.
- Zovara does not request SMS or call-log permissions. Remote commands use push/backend, never SMS.
- Live tracking is never secret: it needs your explicit consent and always shows a notification.

## Permissions

Location (including background location only for opt-in live tracking), internet (map tiles only), camera, notifications, foreground service, boot restart (only to resume live tracking you left on), device admin, motion/compass sensors, and the optional Accessibility Shield (only if you enable it in Android Settings, as described above) are used only for the anti-theft features described in the app, with your consent.

## Your control

Turn live tracking and USB Guard off any time in the app (PIN required for guards). Turn the Accessibility Shield off any time in Android Settings → Accessibility → Zovara Shield (enter your PIN if Settings Lock asks). To uninstall: enter your PIN, deactivate Device Admin (Protection tab), then uninstall. If you forgot your PIN, Safe Mode disables the shield so you can clear data/uninstall. Uninstalling deletes on-device Zovara data, including the trail and home point. After cloud launch, account/data deletion instructions will be added here.

## Contact

GitHub: https://github.com/samiul-zovara/zovara-anti-theft-guard
