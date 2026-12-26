<div align="center">

<img src="assets/logo.png" alt="Zovara logo" width="140" />

# Zovara: Anti-Theft Guard

**Even if your phone is stolen, Zovara stands guard.**

Z means **zero chance for thieves**.

[![Platform](https://img.shields.io/badge/platform-Android-22C55E)](#)
[![Min SDK](https://img.shields.io/badge/min%20SDK-26%20(Android%208)-0A1628)](#)
[![Target SDK](https://img.shields.io/badge/target%20SDK-36%20(Android%2016)-0A1628)](#)
[![Status](https://img.shields.io/badge/status-Phase%205%20shield%20%2B%20map-F59E0B)](#roadmap)
[![License](https://img.shields.io/badge/license-TBD-lightgrey)](#license)

</div>

---

## What is Zovara?

Zovara is an Android anti-theft app that helps you protect your phone **before** it is stolen and react fast **after** it is taken. It combines a loud alarm, motion and charger guards, wrong-PIN intruder selfies, SIM-change detection, location saving, Device Admin locking, a Lost Mode screen, and a Factory Reset Protection (FRP) checklist in one simple, large-button interface.

> **Current status:** Phase 1 on-device protection is real and installable. **Phase 2 foundation is now in the app**: pairing (Device ID + pairing code), opt-in live tracking with a foreground service, and a remote-command panel (Locate / Alarm / Lock / Lost Mode) with command history. Cloud delivery needs Firebase setup (below) — until then the Remote tab honestly runs in **local test mode**. **Phase 3 adds a Track tab** with a real map (OpenStreetMap street tiles / Esri satellite tiles), device + battery card, SIM-alert card, and Track Live / Refresh / Open Maps buttons. The map shows **this phone** until Firebase is set up; paired-phone live position appears after cloud go-live. **Phase 4 adds** Low Battery Guard (10% last-location save), a GPS satellite check, a Fake Power Off decoy screen, PIN-gated sensitive settings, and a typed trigger-history tab. **v1.5 adds the optional Accessibility Shield** (PIN before shutdown, Zovara uninstall/Device Admin off, and optionally Settings — off until the owner enables it in Android Settings) **and a map upgrade** (location trail, accuracy circle, speed/compass, address line, dark map style, home point + geofence alert). Zovara does not pretend cloud sync works before it does.

## Features

### Working now (Phase 1, on-device)

| Feature | What it does |
| --- | --- |
| 🛡️ Protection score | Home screen shows how complete your setup is (PIN, trusted contact, IMEI, Device Admin, location, SIM, FRP checklist). |
| 🔢 Zovara PIN | 4–6 digit PIN, stored only as a salted SHA-256 hash — never in plain text. |
| 🚨 Loud alarm | Plays the alarm sound at maximum alarm volume with vibration. |
| 📳 Motion alarm | Arm it, put the phone down; picking the phone up triggers the loud alarm. |
| 🔌 Charger-unplug alarm | Arm it while charging; unplugging the charger triggers the loud alarm. |
| 📸 Wrong-PIN intruder selfie | A wrong PIN entry in Zovara takes a front-camera photo and saves it inside the app's private storage. |
| 📍 Location | Shows current location, saves the last known location with time, and can open it in Maps. |
| 📶 SIM-change detection | Saves a SIM fingerprint (operator / country / network). If the SIM changes, Zovara warns when the app opens. |
| 🔒 Device Admin lock | With your permission, Zovara can lock the phone immediately and counts failed unlock attempts on the system lock screen. |
| 🆘 Lost Mode | Full-screen "THIS PHONE IS LOST" message with a one-tap call button for your trusted contact; exiting needs the owner PIN. |
| 👤 Trusted contact | Name and number shown on the Lost Mode screen; alert recipient in Phase 2. |
| 🔢 IMEI backup | Save your IMEI (dial `*#06#`) for police GD and IMEI blocking. |
| ✅ FRP checklist | Step-by-step checklist so a factory reset makes the phone useless to a thief. |
| 🧪 Thief Test | Safely simulate thief scenarios: wrong PIN, alarm, motion, SIM change, charger unplug, factory reset. |
| 📝 Activity log | On-device log of protection events (alarm, wrong PIN, SIM change, lock, …). |

### Phase 2 foundation (in this build)

| Feature | What it does |
| --- | --- |
| 🔗 Pairing | This phone gets a Device ID (e.g. `ZVR-8F3K2Q`) and can generate a 6-digit pairing code (valid 10 minutes). Enter another phone's ID + code to pair it. |
| 📡 Live tracking (opt-in) | Foreground service shares location about every 30 seconds, with a permanent visible notification and clear consent dialog first. Restart after reboot if left ON. Uses extra battery. |
| 🎛️ Remote commands | Locate / Alarm / Lock / Lost Mode panel for the paired phone, with queued-command history. Local test queue works today; cloud delivery via Firebase + FCM after setup. |
| 🔌 USB Guard | Optional: when a USB cable/charger is connected, a full-screen Zovara PIN prompt appears; wrong PIN triggers alarm + intruder selfie and logs the event. **Limit:** a normal app cannot fully block MTP file transfer or USB debugging without Device Owner — USB Guard locks the screen, alarms, and logs. |

### Phase 3 map (in this build, v1.2)

| Feature | What it does |
| --- | --- |
| 🗺️ Track tab map | Native map view (no WebView, no remote code) showing this phone's current/last location with a pulsing marker that glides between fixes, smooth pinch/button zoom, drag with inertia, double-tap / two-finger-tap zoom, a Recenter fly-to button, tile fade-in (no blank grid while loading), and Street/Satellite toggle. Street tiles © OpenStreetMap contributors; satellite tiles Esri, Maxar, Earthstar Geographics — attribution shown on the map. Map tiles load over the internet, so tile servers see the approximate map area (see privacy). |
| 🔋 Device card | Phone model, battery % + charging state, guard status (live tracking on/off), protection score, Device ID, GPS coordinates and last update time. |
| 📶 SIM alert card | After a real detected SIM change, a red dismissible card shows the alert time, old/new SIM, GPS at alert time, and an Open Maps link. |
| ⚡ Track Live / Refresh / Open Maps | Start/stop the opt-in live-tracking service (same consent flow), refresh GPS, or open the saved position in your Maps app. While live tracking is ON, the map marker updates automatically. |

### Phase 4 guards (in this build, v1.3)

| Feature | What it does |
| --- | --- |
| 🔋 Low Battery Guard | Optional (on by default): at **10% battery while not charging**, Zovara saves the last known location, logs a `[LOW BATTERY]` event, posts a notification, and shows an alert card on the Track tab — once per discharge cycle. Uses `BATTERY_LOW`/`BATTERY_OKAY`/power-connected broadcasts plus dynamic battery checks in-app and during live tracking (Android does not allow `BATTERY_CHANGED` in the manifest). |
| 🛰️ GPS satellite check | Track tab → *Refresh satellites*: satellites in view / used in fix, per-satellite constellation + signal bars (dB-Hz) via `GnssStatus`, GPS on/off, accuracy and last-fix time. Works offline; needs location permission. |
| 🎭 Fake Power Off | Optional decoy: a "Shutting down…" screen fades to pure black and looks powered off while Zovara silently saves location and logs `[FAKE POWER OFF]`. Owner exits with double-tap/long-press + PIN. Trigger from Protection tab or long-press the Zovara app icon → *Fake Power Off* shortcut. For a PIN on the **real** power menu, use the Accessibility Shield (v1.5, below). |
| 🔐 PIN-gated settings | Turning any guard OFF, changing the PIN, unpairing a phone, stopping live tracking, and clearing history all require the Zovara PIN. Wrong PIN is logged and can trigger the intruder selfie. |
| 📜 Trigger history | New **History** tab: unified typed security events (`[USB]`, `[SIM]`, `[LOW BATTERY]`, `[FAKE POWER OFF]`, `[WRONG PIN]`, `[SETTINGS]`, alarms, locks) with time and details. Clearing needs the PIN. |
| 🔒 App lock list | Choose apps to protect. Settings itself can be PIN-locked via the Accessibility Shield (Settings Lock). Locking other apps still needs Usage Access enforcement (planned, opt-in, OFF by default); choices are saved and Usage Access status is shown. Zovara's own settings are PIN-protected today. |

### Accessibility Shield + map upgrade (in this build, v1.5)

| Feature | What it does |
| --- | --- |
| 🛡️ Accessibility Shield (optional, OFF by default) | Owner enables **Zovara Shield** in Android Settings → Accessibility. It only watches for: the **power menu** (Shutdown Guard), **Zovara uninstall / app-info / Device Admin** screens (Uninstall Guard), and optionally the **Settings app** (Settings Lock, separate toggle). When one appears, a full-screen Zovara PIN gate opens; wrong PIN alarms, logs `[SHIELD]`/`[WRONG PIN]`, and can take an intruder selfie. Correct PIN always exits and gives a 90-second grace window; Cancel goes Home and blocks the action. With no PIN set, the shield does nothing. |
| 🔐 Uninstall protection | Device Admin active = Android refuses uninstall until Device Admin is deactivated; the shield PIN-gates that deactivation screen, and `onDisableRequested` shows a warning. Owner removal path: Zovara PIN → deactivate Device Admin → uninstall. |
| 🧭 Map upgrade | Track tab: **location trail** polyline (live-tracking + manual fixes, show/hide toggle, PIN-gated clear, stored on-device, max 500 points), **GPS accuracy circle**, **speed + heading** and a live **compass** indicator with heading arrow, **current address** via Android Geocoder (coordinates fallback offline), **Street / Satellite / Dark** (CARTO) map styles, and **home point + distance-from-home + geofence** (100 m / 500 m / 1 km; `[GEOFENCE]` log + notification when the phone leaves the radius). Smooth map animation kept. |

> **Play policy warning:** Google Play restricts Accessibility Service use. Before any Play submission, Zovara needs an Accessibility declaration, a demo video showing the shield's core anti-theft purpose, and prominent in-app disclosure (already in the Protection tab). Play may still reject it; the shield is optional and off by default, and Samiul explicitly approved adding it after this warning.

### Planned next

- Firebase cloud go-live: account sign-in, Firestore sync, FCM push delivery of remote commands (structure is in code; needs Samiul's Firebase project — see below)
- Background guard service (motion/charger guards without keeping the app open)
- Real app-lock enforcement using Usage Access (opt-in, disclosed; list + status already in app)
- Automatic alert delivery to the trusted contact (photo + location)
- Signed Android App Bundle (AAB) and Google Play release

### Screenshots

> ⚠️ The images below are **design mockups** (labelled "MOCKUP" on each image), created from the app's UI design because no Android emulator was available in the build environment. Real device screenshots will replace them before the Play Store release.

| Home | Protection | Thief Test | Contacts | Lost Mode |
| --- | --- | --- | --- | --- |
| ![Home mockup](docs/screenshots/home-mockup.png) | ![Protection mockup](docs/screenshots/protection-mockup.png) | ![Thief Test mockup](docs/screenshots/thief-test-mockup.png) | ![Contacts mockup](docs/screenshots/contacts-mockup.png) | ![Lost Mode mockup](docs/screenshots/lost-mode-mockup.png) |

---

## How to use Zovara

### 1. Install

**From the debug APK (testing):**

1. Copy `app-debug.apk` to your Android phone.
2. Open it and allow "Install unknown apps" for your file manager/browser when Android asks.
3. Tap **Install**, then open **Zovara**.

**From Google Play:** coming after the Play Store release process in the [roadmap](#roadmap). The Play listing title will be **"Zovara: Anti-Theft Guard"**.

### 2. First setup (5 minutes)

Do these steps once, in order. The Home protection score rises as you finish each one.

1. **Set your Zovara PIN** — Protection tab → *Set PIN*. Choose 4–6 digits you will remember but a thief cannot guess. Do not use your birth year.
2. **Add a trusted contact** — Contacts tab → name + phone number of a family member or close friend → *Save trusted contact*. This number appears on the Lost Mode screen.
3. **Save your IMEI** — dial `*#06#`, then Contacts tab → *IMEI backup* → save it. Also write it on paper at home.
4. **Activate Device Admin** — Protection tab → *Activate Device Admin* → confirm. This lets Zovara lock the phone immediately.
5. **Allow location** — Home → *Show my location* → allow location permission. Zovara saves your last known location.
6. **Save your SIM** — Protection tab → *Save current SIM* → allow phone permission if asked.
7. **Finish the FRP checklist** — Protection tab → tick every item (details in [Factory reset protection](#factory-reset-protection-frp) below).
8. **Test it** — Thief Test tab → try the wrong-PIN test and the loud alarm test so you know how Zovara reacts.

### 3. Everyday protection

- **Leaving your phone on a table/café counter:** Protection tab → *Arm motion alarm*, put the phone down. If someone picks it up, the loud alarm starts.
- **Charging in a public place:** plug in the charger, then *Arm charger-unplug alarm*. Unplugging triggers the alarm.
- **Pocket/bag safety:** arm the motion alarm before putting the phone in your pocket or bag.
- **Quick alarm:** Home → *Play loud alarm* to find the phone nearby or scare off a thief; *Stop loud alarm* to silence it.
- **Lock immediately:** Home or Protection tab → *Lock phone now* (needs Device Admin).

> Motion and charger guards currently work while Zovara is open and armed. A background guard service is planned for Phase 2.

### 4. If your phone is stolen

Act fast — the first hour matters most.

1. **Locate and lock:** from another phone/computer, open **Google Find My Device**, sign in with your Google account, and try *Locate*, *Secure device*, or *Erase* as a last resort.
2. **Check Zovara evidence (Phase 2):** intruder selfies, SIM-change alerts, and location updates will be delivered to your trusted contact once the backend is live. In Phase 1, evidence is stored on the phone itself.
3. **Warn people:** call your trusted contact and family. Thieves often call contacts asking for money or OTP codes — tell everyone never to share codes.
4. **File a police GD** with your IMEI number, phone model, and purchase receipt/box if you have them.
5. **Block SIM and IMEI:** contact your mobile operator to block the SIM and request IMEI blocking with the GD copy.
6. **Secure your accounts:** change passwords for Google, bKash/mobile banking, and banking apps from a safe device; turn on 2-Step Verification everywhere.
7. **Do not pay ransom:** do not pay anyone who claims they found your phone without solid proof, and never share OTP codes with callers.

### 5. Lost Mode

Home → *Turn on Lost Mode* shows a full-screen message: **"THIS PHONE IS LOST"**, with a one-tap button to call your trusted contact. Only the owner PIN exits Lost Mode; wrong PIN entries are logged and can trigger an intruder selfie. In Phase 2, Lost Mode can be turned on remotely from another phone.

### 6. Wrong-PIN intruder selfie

If someone enters a wrong PIN in Zovara (including on the Lost Mode exit screen), Zovara uses the front camera to take a photo and saves it in the app's private storage, with an entry in the activity log. Camera permission is requested only for this feature, and you can turn the feature off in the Protection tab.

### 7. SIM change

Zovara saves a fingerprint of your SIM (operator, country, network, state). If a thief inserts a different SIM, Zovara detects the change and warns when the app opens, logging the old and new SIM details. Automatic alerting to the trusted contact arrives with the Phase 2 backend.

### 8. Factory Reset Protection (FRP)

Be honest with yourself about this: **if a thief factory-resets the phone, Zovara is removed** — no normal app survives a factory reset. That is exactly why the FRP checklist exists. With it done, after a reset the phone demands **your Google account password**, so the thief cannot set it up or sell it as a working phone. Combined with IMEI blocking, the stolen phone becomes nearly useless.

FRP checklist (Protection tab):

- [ ] Google account signed in on the phone
- [ ] Strong screen lock (PIN / pattern / fingerprint)
- [ ] Google 2-Step Verification turned on
- [ ] Find My Device turned on
- [ ] Android Theft Protection turned on (if your phone supports it)
- [ ] Recovery phone and email added to the Google account
- [ ] IMEI saved in Zovara **and** on paper
- [ ] Phone box / receipt kept safely

### 9. IMEI and police GD steps

1. Find the IMEI now, before anything happens: dial `*#06#` or check the phone box.
2. Save it in Zovara (Contacts tab) and on paper at home.
3. If stolen: file a **GD (General Diary)** at the nearest police station with the IMEI, model, and your ID.
4. Take the GD copy to your mobile operator and request **SIM block + IMEI block**.
5. Keep the GD copy — you may need it if the phone is recovered.

### 10. Phase 2: pairing, live tracking, remote commands, USB Guard

**Pair two phones:** on phone A open **Remote** tab → note its **Device ID** → *Generate pairing code*. On phone B open **Remote** tab → *Pair another phone* → enter phone A's Device ID + 6-digit code → *Save paired phone*.

**Live tracking:** Remote tab → *Turn ON live tracking* → read the consent message → *I agree*. Allow location (choose **Allow all the time** if Android asks, so tracking survives reboot). A notification stays visible while tracking is ON — it is never secret. Turn it OFF in the same tab when not needed; it uses extra battery (updates about every 30 seconds).

**Remote commands:** Remote tab → *Locate / Alarm / Lock / Lost Mode on paired phone*. Today (local test mode) commands are queued and shown in **Command history**; use *Test: run queued commands on THIS phone* to see them execute. After Firebase setup, the same buttons deliver through the cloud by push notification — **never by SMS**.

**Track tab (Phase 3):** open **Track** to see this phone on the map with battery, guard status, GPS and last update. Drag to move the map, pinch or double-tap to zoom in, two-finger tap to zoom out, use **+ / −** for animated zoom, **◎ Recenter** to fly back to your phone, and the **Street/Satellite/Dark** button to switch map style (v1.5 adds trail, accuracy circle, speed/compass, address, and home geofence — see below). **Track Live** starts/stops live tracking (consent first); **Refresh location** gets a fresh GPS fix; **Open Maps** opens the position in your Maps app. If a SIM change was detected, a red alert card appears with time, GPS and a Maps link — dismiss it after checking. Until Firebase setup, this map shows **this phone only**.

**Phase 4 guards:** Protection tab → **Low Battery Guard** (on by default) saves your last location at 10% battery — check the Track tab alert card after charging. **Fake Power Off**: turn it on, then *Test Fake Power Off now* (or long-press the Zovara icon → *Fake Power Off*); the screen fades to black like a real shutdown — double-tap and enter your PIN to exit. **GPS satellite check:** Track tab → *Refresh satellites* (outdoors works best). **History tab** shows every typed security event. Turning guards off, changing PIN, unpairing, stopping live tracking, or clearing history asks for your PIN first.

**Accessibility Shield (v1.5, optional):** first set your Zovara PIN. Then Protection tab → **Accessibility Shield** → read the disclosure → *Turn on Shield in Accessibility settings* → in Android Settings tap **Zovara Shield** → turn it **ON** → Allow. (Some phones: Settings → Accessibility → Installed apps → Zovara Shield.) Choose **Shutdown Guard**, **Uninstall Guard**, and optionally **Settings Lock** in the Protection tab; turning any of them off asks for your PIN. Test: long-press the power button — the PIN gate should appear; correct PIN gives you 90 seconds, Cancel goes Home. **Emergency / forgot PIN:** there is no PIN recovery. Boot into **Safe Mode** (long-press power, long-press "Power off" on screen, tap Safe Mode — steps vary by brand; third-party apps including the shield are disabled there), then clear Zovara app data or uninstall, and restart normally. Keep your PIN somewhere safe offline.

**Map upgrade (v1.5):** Track tab now shows address, speed, heading and compass under the device card. The **Street/Satellite/Dark** button cycles map styles. *Show location trail* toggles the trail line; *Clear location trail* needs your PIN. **Home & geofence:** at home, tap Refresh location, then *Set home here*, pick 100 m / 500 m / 1 km, and turn on *Home geofence alert* — leaving the radius logs a `[GEOFENCE]` event and notifies you.

**USB Guard:** Protection tab → turn on **USB Guard** (set your PIN first). When a USB cable/charger is connected, Zovara shows a full-screen PIN prompt; wrong PIN starts the loud alarm + intruder selfie and logs the event. Honest limit: without Device Owner mode Zovara cannot fully block MTP file transfer or USB debugging — it locks the screen, alarms, and logs.

### Firebase setup for Samiul (simple steps, needed for real cloud)

1. On a computer/phone browser go to **console.firebase.google.com** and sign in with your Google account.
2. **Create a project** named `Zovara` (free Spark plan is enough to start).
3. Click **Add app → Android**. Package name: `com.zovara.antitheft`. App nickname: `Zovara`.
4. Download **`google-services.json`** and send that file to Muse — it goes into the `app/` folder. (This file is not a password, but still share it only with Muse/your developer.)
5. In the Firebase console turn on: **Authentication** (Email/Password or Google), **Firestore Database**, and **Cloud Messaging**.
6. Tell Muse "Firebase ready" — Muse then wires Firestore sync + FCM push commands, adds security rules so only you can access your phones, rebuilds the APK, and updates this README/privacy policy before any location leaves the phone.

Until step 6 is done: **no cloud, no upload, local test mode only** — the app says so on the Remote tab.

---

## Safety, privacy, and honest limitations

### What data Zovara stores, and where

Phase 2 foundation has **no live cloud yet** (Firebase setup pending). Everything below stays **on your phone**, in the app's private storage, until Firebase is configured and you opt in:

| Data | Stored where | Why |
| --- | --- | --- |
| Zovara PIN | On-device, as a salted SHA-256 hash (never plain text) | Protect Lost Mode exit and settings |
| Trusted contact name/number | On-device | Shown on Lost Mode screen; alert recipient in Phase 2 |
| IMEI you enter | On-device | Police GD / IMEI blocking after theft |
| Last known location + time | On-device | Recovery help |
| SIM fingerprint | On-device | Detect SIM change |
| Intruder selfies | On-device, app-private files | Evidence after wrong PIN entries |
| Activity log | On-device | See what happened and when |
| Device ID, pairing code, paired phone | On-device (Firestore after Firebase setup + sign-in) | Pair your phones for remote commands |
| Live-tracking location points | On-device today; your Firebase project after setup, only while you keep live tracking ON | Find a lost/stolen phone |
| Remote command history | On-device today; Firestore after setup | See commands sent/received and their status |
| Checklist/toggle choices | On-device | Remember your setup |
| Location trail (max 500 points) + home point | On-device | Trail line on the map; distance-from-home and geofence alerts. Clear trail/home with your PIN in the Track tab |
| Shield events (`[SHIELD]`, wrong PINs) | On-device (trigger history) | See shutdown/uninstall/settings attempts. The shield itself stores no screen content |

One exception to "nothing leaves the phone": **map tiles and address lookup**. When you open the Track tab, Zovara downloads map tile images from OpenStreetMap (street), Esri (satellite), or CARTO (dark) servers, which reveals the approximate map area being viewed (tile coordinates) to those servers — like any map app. The address line uses Android's Geocoder, which may send the coordinates to the device maker's geocoding service; offline it falls back to showing coordinates. No account, no tracking ID is sent by Zovara. Zovara does **not** upload your location, photos, contacts, or any personal data to a Zovara/Firebase server until Firebase setup is complete **and** you turn live tracking ON with explicit consent. Live tracking always shows a visible notification and can be turned off any time. No ads or analytics trackers.

### Permissions and why each is needed

| Permission | Why Zovara needs it |
| --- | --- |
| Location (fine/coarse) | Show and save your phone's location for recovery. Requested only when you tap a location action. |
| Camera | Wrong-PIN intruder selfie. Requested only for that feature; can be turned off. |
| Phone state (`READ_PHONE_STATE`) | Read SIM operator/country/state for SIM-change detection. Zovara does **not** read call logs or phone numbers of callers. |
| Vibrate | Vibrate together with the loud alarm. |
| Device Admin (optional, you activate it) | Lock the phone immediately and count failed unlock attempts. You can deactivate it any time in Android Settings. |
| Background location (Phase 2, opt-in) | Only for live tracking you turn ON in the Remote tab, after the in-app disclosure. Choose "Allow all the time" so tracking survives reboot; otherwise tracking works while the app/service runs. |
| Foreground service + notifications (Phase 2) | Keeps live tracking running with a permanent visible notification — tracking is never secret. |
| Boot completed (Phase 2) | Restart live tracking after reboot only if you left it ON. |
| Internet + network state (Phase 3) | Download OpenStreetMap / Esri / CARTO map tile images for the Track tab only. No WebView and no remote code is loaded. |
| Accessibility Service (v1.5, optional, OFF by default) | Only if you enable **Zovara Shield** in Android Settings: detect power-menu, Zovara uninstall/app-info/Device Admin, and optionally Settings windows to show the PIN gate. It does not read messages/chats/passwords/content; on those system screens it only checks whether the screen mentions Zovara / Power off, on-device, storing nothing. Play declaration required before submission. |

**No SMS or call-log permissions.** Google Play strictly restricts SMS/call-log access (mainly to default SMS/Phone apps), so the Play Store version of Zovara deliberately does **not** request them. Remote commands in Phase 2 will use push notifications instead of SMS.

### What Zovara cannot do (honest limitations)

- ❌ It cannot survive a **factory reset** — no normal app can. Use the FRP checklist + IMEI blocking.
- ❌ It cannot track the phone if it is **switched off**, out of battery, or has no signal/GPS. Last saved location is the fallback.
- ❌ Remote commands cannot reach **another phone** until Firebase setup is complete — today they run through the local test queue on the same phone.
- ❌ USB Guard cannot fully block **MTP file transfer or USB debugging** without Device Owner mode; it locks the screen behind your PIN, alarms on wrong PIN, and logs the connection.
- ❌ Motion/charger guards currently need Zovara **open and armed**; background guarding is Phase 2.
- ❌ App-lock choices for other apps are saved, but **enforcement** for those apps needs Usage Access (planned, opt-in). Settings itself can be locked with the optional Accessibility Shield (Settings Lock).
- ❌ The Accessibility Shield's power-menu detection is **heuristic and varies by phone brand** — test it on your phone. It cannot block a **hardware force-restart** (long power + volume) or a shutdown from recovery; no normal app can. Fake Power Off remains a decoy screen. Saved location + FRP checklist are the fallback.
- ❌ Google Play may **reject** the Accessibility Shield even with a declaration; it is optional/off by default so a Play build could ship without enabling it.
- ❌ It cannot guarantee recovery of a stolen phone. It improves your chances and makes the phone harder to use or sell.

### Safety tips (do these today)

1. **Strong Google password** — long, unique, not reused anywhere else.
2. **2-Step Verification** on your Google account and banking/mobile-money apps.
3. **Strong screen lock** — PIN/pattern plus fingerprint; avoid birth years and `1234`.
4. **Find My Device ON** and test it once from another device.
5. **IMEI saved** in Zovara and on paper; keep the box/receipt.
6. **Never share OTP codes** with anyone who calls or messages you — banks and operators never ask for them.
7. **Trusted contact** who actually answers calls, saved in Zovara.

---

## FAQ

**Is Zovara free?**
Phase 1 is a free MVP for testing. Pricing for later versions has not been decided.

**Does Zovara work without internet?**
Yes for on-device features: alarm, motion/charger guards, PIN, intruder selfie, Lost Mode, SIM detection, and checklists all work offline. Location needs GPS/signal; remote features in Phase 2 will need internet.

**Can a thief just uninstall Zovara?**
With Device Admin active, uninstalling requires deactivating Device Admin first. With the Accessibility Shield on (Uninstall Guard), that deactivation/uninstall screen also asks for your Zovara PIN, alarms on wrong PIN, and logs the attempt. A factory reset still removes Zovara — see the FRP section.

**What happens after a factory reset?**
Zovara is gone, but with the FRP checklist done the phone asks for your Google account password during setup, and you can block the IMEI via police GD + operator.

**Does Zovara read my SMS or call history?**
No. Zovara requests no SMS or call-log permissions, by design and for Google Play policy compliance.

**Where are intruder selfies stored?**
In Zovara's private app storage on the phone. They are not uploaded anywhere in Phase 1.

**I forgot my Zovara PIN. What now?**
There is no PIN recovery (by design — a recovery backdoor helps thieves too). If the Accessibility Shield/Settings Lock is on and you forgot the PIN, boot into Safe Mode (shield disabled there), clear Zovara app data or uninstall, then restart normally. Otherwise clearing app data in Android Settings resets Zovara, including the PIN and saved setup.

**Why does Zovara need Device Admin?**
Only to lock the phone immediately and notice failed unlock attempts. It does not wipe data or control other apps. You can deactivate it any time in Android Settings → Security → Device admin apps.

**Which Android versions are supported?**
Android 8.0 (API 26) and above. The app targets Android 16 (API 36).

**When is it coming to Google Play?**
After Phase 2 (backend/push), privacy policy, Data Safety form, signed AAB, Play Console account setup, and Google's closed-testing requirement (12 testers for 14 days for new personal accounts). See the roadmap below.

---

## Roadmap / Play Store plan

- [x] **Phase 0 — Prototype:** interactive web prototype (features, FRP checklist, Play Store plan)
- [x] **Phase 1 — Real Android MVP (this repo):** on-device protection features, debug APK
- [x] **Phase 2 foundation:** pairing, opt-in live-tracking service, remote-command panel + history, USB Guard, Firebase-ready backend layer (local test mode)
- [x] **Phase 3 map UI (v1.2):** Track tab with OSM/Esri map, device/battery card, SIM-alert card, Track Live / Refresh / Open Maps
- [x] **Phase 4 guards (v1.3):** Low Battery Guard, GPS satellite check, Fake Power Off decoy, PIN-gated settings, typed trigger history
- [x] **Map animation polish (v1.4):** smooth fractional zoom, pan inertia, pulsing/gliding marker, tile fade-in with scaled fallback tiles, Recenter fly-to
- [x] **Accessibility Shield + map upgrade (v1.5):** optional shutdown/uninstall/settings PIN gate, uninstall protection, location trail, accuracy circle, speed/compass, address line, dark map style, home geofence
- [ ] **Phase 2 cloud go-live:** Samiul's Firebase project + google-services.json, Auth, Firestore sync, FCM push delivery, security rules, trusted-contact alerts, background guard service, app-lock enforcement
- [ ] **Phase 3 — Play Store readiness:**
  - [ ] Privacy policy page (public URL)
  - [ ] Data Safety form and sensitive-permission declarations (location, camera)
  - [ ] Store listing: icon, feature graphic, screenshots, short/full descriptions
  - [ ] Content rating questionnaire
  - [ ] Signed Android App Bundle (AAB), target API 36
  - [ ] Play Console developer account (one-time US$25) + identity/device verification
  - [ ] Closed test: at least 12 testers opted in for 14 continuous days (new personal accounts)
  - [ ] Production release review

> Only the account owner can pay the US$25 Play Console fee, complete identity verification, and recruit the 12 testers. Everything else can be prepared in this repo.

## Build from source

Requirements: JDK 17, Android SDK (platform 36, build-tools 36.0.0).

```bash
git clone <this-repo-url>
cd zovara-android
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Package name: `com.zovara.antitheft` · Min SDK 26 · Target SDK 36 · UI language: English

## Project structure

```
zovara-android/
├── app/src/main/java/com/zovara/antitheft/
│   ├── MainActivity.java        # All screens: Home, Track, Protection, Remote, History, Thief Test, Contacts, Play Store
│   ├── TileMapView.java         # Native map (OSM/Esri/CARTO-dark tiles, trail, accuracy, heading, home)
│   ├── ZovaraAccessibilityService.java # Optional shield: power/uninstall/settings detection
│   ├── ShieldPinActivity.java   # Full-screen PIN gate shown by the shield
│   ├── ZovaraBackend.java       # Phase 2 backend contract (pairing, commands, location)
│   ├── LocalBackend.java        # On-device pairing + command queue (test mode)
│   ├── FirebaseBackend.java     # Firestore/FCM structure; live after Firebase setup
│   ├── RemoteCommand.java       # Locate/Alarm/Lock/Lost Mode command model
│   ├── LiveTrackingService.java # Opt-in foreground live-tracking service
│   ├── UsbGuardReceiver.java    # USB Guard PIN prompt on cable connect
│   ├── LowBatteryReceiver.java  # Phase 4: 10% battery last-location save + alert
│   ├── FakePowerOffActivity.java # Phase 4: decoy shutdown screen (PIN exit)
│   ├── BootReceiver.java        # Restart live tracking after reboot if left ON
│   ├── ZovaraAdminReceiver.java # Device Admin: lock + failed-unlock counting
│   └── Store.java               # Local storage, PIN hashing, log, trail, geofence
├── app/src/main/AndroidManifest.xml
├── assets/logo.png              # Zovara logo (green shield + phone + padlock on dark navy)
├── docs/screenshots/            # Store screenshots (coming soon)
└── README.md
```

## Contributing

Contributions, bug reports, and feature ideas are welcome once the repository is public.

1. Fork the repository and create a feature branch.
2. Keep changes focused; match the existing code style (plain Java, no unnecessary dependencies).
3. Test on a real device, especially alarm, motion, camera, and Device Admin flows.
4. Open a pull request describing what changed and how you tested it.

Please do **not** add SMS/call-log permissions, trackers, or data collection without discussing it first — privacy and Play Store compliance are core design constraints.

## License

License to be decided before public release (placeholder). Until a license file is added, all rights are reserved by the project owner.

---

<div align="center">

**Zovara: Anti-Theft Guard** — Even if your phone is stolen, Zovara stands guard. 🛡️

</div>
