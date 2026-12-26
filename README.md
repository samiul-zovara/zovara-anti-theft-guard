<div align="center">

<img src="assets/logo.png" alt="Zovara logo" width="140" />

# Zovara: Anti-Theft Guard

**Even if your phone is stolen, Zovara stands guard.**

Z means **zero chance for thieves**.

[![Platform](https://img.shields.io/badge/platform-Android-22C55E)](#)
[![Min SDK](https://img.shields.io/badge/min%20SDK-26%20(Android%208)-0A1628)](#)
[![Target SDK](https://img.shields.io/badge/target%20SDK-36%20(Android%2016)-0A1628)](#)
[![Status](https://img.shields.io/badge/status-Phase%201%20MVP-F59E0B)](#roadmap)
[![License](https://img.shields.io/badge/license-TBD-lightgrey)](#license)

</div>

---

## What is Zovara?

Zovara is an Android anti-theft app that helps you protect your phone **before** it is stolen and react fast **after** it is taken. It combines a loud alarm, motion and charger guards, wrong-PIN intruder selfies, SIM-change detection, location saving, Device Admin locking, a Lost Mode screen, and a Factory Reset Protection (FRP) checklist in one simple, large-button interface.

> **Current status:** Phase 1 is a real, installable Android app where the features below run **on the phone itself**. Remote control from another phone (backend account + push notifications) is Phase 2 and is clearly labelled in the app. Nothing in Phase 1 pretends to be remote-controlled.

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

### Planned (Phase 2+)

- Backend account and **push-based remote lock / alarm / location** from another phone
- Background guard service (motion/charger guards without keeping the app open)
- Real app-lock enforcement using Usage Access
- Automatic alert delivery to the trusted contact (photo + location)
- Fake shutdown (needs advanced device-owner setup)
- Signed Android App Bundle (AAB) and Google Play release

### Screenshots

> Screenshots will be added here before the Play Store release.
> Placeholder folder: [`docs/screenshots/`](docs/screenshots/)

| Home | Protection | Thief Test | Contacts |
| --- | --- | --- | --- |
| _coming soon_ | _coming soon_ | _coming soon_ | _coming soon_ |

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

---

## Safety, privacy, and honest limitations

### What data Zovara stores, and where

Phase 1 has **no backend and no account**. Everything stays **on your phone**, in the app's private storage:

| Data | Stored where | Why |
| --- | --- | --- |
| Zovara PIN | On-device, as a salted SHA-256 hash (never plain text) | Protect Lost Mode exit and settings |
| Trusted contact name/number | On-device | Shown on Lost Mode screen; alert recipient in Phase 2 |
| IMEI you enter | On-device | Police GD / IMEI blocking after theft |
| Last known location + time | On-device | Recovery help |
| SIM fingerprint | On-device | Detect SIM change |
| Intruder selfies | On-device, app-private files | Evidence after wrong PIN entries |
| Activity log | On-device | See what happened and when |
| Checklist/toggle choices | On-device | Remember your setup |

Zovara Phase 1 does **not** upload your location, photos, contacts, or any personal data to a server, and contains no ads or analytics trackers. When the Phase 2 backend arrives, this README and the privacy policy will be updated **before** any data leaves the phone, and sharing will require your explicit consent.

### Permissions and why each is needed

| Permission | Why Zovara needs it |
| --- | --- |
| Location (fine/coarse) | Show and save your phone's location for recovery. Requested only when you tap a location action. |
| Camera | Wrong-PIN intruder selfie. Requested only for that feature; can be turned off. |
| Phone state (`READ_PHONE_STATE`) | Read SIM operator/country/state for SIM-change detection. Zovara does **not** read call logs or phone numbers of callers. |
| Vibrate | Vibrate together with the loud alarm. |
| Device Admin (optional, you activate it) | Lock the phone immediately and count failed unlock attempts. You can deactivate it any time in Android Settings. |

**No SMS or call-log permissions.** Google Play strictly restricts SMS/call-log access (mainly to default SMS/Phone apps), so the Play Store version of Zovara deliberately does **not** request them. Remote commands in Phase 2 will use push notifications instead of SMS.

### What Zovara cannot do (honest limitations)

- ❌ It cannot survive a **factory reset** — no normal app can. Use the FRP checklist + IMEI blocking.
- ❌ It cannot track the phone if it is **switched off**, out of battery, or has no signal/GPS. Last saved location is the fallback.
- ❌ Phase 1 cannot be controlled **from another phone** yet — remote lock/alarm/location needs the Phase 2 backend.
- ❌ Motion/charger guards currently need Zovara **open and armed**; background guarding is Phase 2.
- ❌ App-lock choices are saved now, but **enforcement** (blocking other apps) needs Usage Access and is Phase 2.
- ❌ Fake shutdown needs advanced device-owner provisioning and is not in v1.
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
With Device Admin active, uninstalling requires deactivating Device Admin first, which slows a thief down. A factory reset still removes Zovara — see the FRP section.

**What happens after a factory reset?**
Zovara is gone, but with the FRP checklist done the phone asks for your Google account password during setup, and you can block the IMEI via police GD + operator.

**Does Zovara read my SMS or call history?**
No. Zovara requests no SMS or call-log permissions, by design and for Google Play policy compliance.

**Where are intruder selfies stored?**
In Zovara's private app storage on the phone. They are not uploaded anywhere in Phase 1.

**I forgot my Zovara PIN. What now?**
There is no PIN recovery in Phase 1 (by design — a recovery backdoor helps thieves too). Clearing the app's data in Android Settings resets Zovara, including the PIN and saved setup.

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
- [ ] **Phase 2 — Backend + push:** account, remote lock/alarm/location/Lost Mode, trusted-contact alerts, background guard service, app-lock enforcement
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
│   ├── MainActivity.java        # All screens: Home, Protection, Thief Test, Contacts, Play Store
│   ├── ZovaraAdminReceiver.java # Device Admin: lock + failed-unlock counting
│   └── Store.java               # Local storage, PIN hashing, activity log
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
