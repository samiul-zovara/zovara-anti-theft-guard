# Data Safety Draft — Zovara Phase 2 foundation

> Update this again when Firebase cloud sync goes live, before Play submission.

- **Location (precise + background, opt-in):** collected for anti-theft location and live tracking. Live tracking is off by default, needs in-app consent disclosure, shows a permanent notification, and can be turned off any time. Today points stay on-device (local test mode); after Firebase setup they are uploaded to the owner's Firestore project and shared only with the owner's paired phone. Not sold, no ads.
- **Photos (intruder selfie):** captured on device after wrong PIN (incl. USB Guard/Lost Mode); stored privately on device; never uploaded; not shared.
- **Personal info (trusted contact name/number, IMEI if entered):** stored on device only.
- **Device/pairing IDs + remote command history:** on-device today; Firestore after Firebase setup, visible only to the signed-in owner (security rules).
- **App activity (USB connection events, activity log):** on-device only.
- **Data encrypted in transit:** N/A until cloud launch; Firebase traffic is TLS-encrypted when live.
- **Data deletion:** uninstall / clear app data deletes on-device data; cloud account deletion flow to be added at cloud launch.
- **No SMS/call-log permissions.** Remote commands via FCM push, not SMS. No ads. No data sold.
- **Background location declaration:** core anti-theft live-tracking feature, prominent in-app disclosure + consent before the system prompt, demo video and reviewer account needed for Play review.
