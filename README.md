# Lockbizz TV — compatibility prototype

Separate TV app for Android TV, Google TV and Android TV boxes. Derived from the current Lockbizz-app source at commit 12185e4f0b4635fa6dd1066d9477b21d833cffcb. Mobile repository and mobile APK are unchanged. Application ID: `pk.lockbizz.tv`; Kotlin namespace remains `pk.lockbizz.app` to preserve the shared code.

## Build in Android Studio
Open this folder, use JDK 17 and Android SDK 34, and let Android Studio sync Gradle. The Google Services plugin is disabled; signed heartbeat polling does not need a Firebase configuration. Set `API_BASE` to the live Lockbizz `/api/public/` URL and configure a real certificate pin if required. The inherited pin is explicitly a placeholder and is not enabled.

Build a signed APK using a dedicated TV signing key; keep that same key for every TV update. Keep keys and passwords outside the repository. Upload the APK to an HTTPS location the TV can download without GitHub login, then set the TV APK URL and signature checksum in Super Admin → Prepaid Shops → TV shops. Private GitHub release URLs cannot be the public download URL.

Unit tests are under app/src/test. Use Android Studio's Gradle `testDebugUnitTest` task. This source has no Gradle wrapper; use Android Studio's configured Gradle installation (AGP 8.5.2 requires Gradle 8.7).

## Setup and compatibility gate
No real TV model is certified by this delivery. Use the Android TV emulator first, then a fresh real device for each model/firmware. Do not sell this as protected financing until its model is approved in the dashboard.

Create a separate TV shop in Super Admin. For compatibility work, mark it as the Super Admin TV compatibility test shop. Create a test TV from the TV billing/model panel; it has no customer or contract and uses no paid slots. Install this TV APK, accept the disclosure and enter the one-time link code with the remote. Linking is not Device Owner enrollment.

Management enrollment is vendor/model-specific. Where supported on a fresh laboratory device, the receiver component is `pk.lockbizz.tv/pk.lockbizz.app.LockbizzAdminReceiver`. Verify Device Owner status and every restriction on that model; do not assume phone welcome-screen QR provisioning works. Never apply management commands to a customer's existing TV without signed consent and a confirmed supported setup.

## Remote and lock behavior
Landscape screen, visible D-pad focus, amount and Pakistan due date, Easypaisa number, shop WhatsApp contact QR, Urdu/English switch and on-screen remote unlock keypad. Contact QR carries only the shop contact URL. No telephony, SIM reporting, location permissions or emergency dialer.

Two reminders: 2 days and 1 day before due at 10 am Pakistan time. No grace days: lock begins at midnight when the unpaid due date starts. A powered-off TV cannot show reminders or run a lock action; evaluate cached dates at startup. Payments recorded while offline arrive at the next signed check-in or use a valid offline code. OfflineCode.kt remains byte-identical to the mobile source.

## Real-device acceptance checklist
- App appears in TV launcher; every action and dialog works with D-pad and OK, focus is clear, Urdu and English are readable.
- Correct TV shop pairing, first amount/date and Easypaisa display, heartbeat and queued command acknowledgement.
- Management setup and lock-task availability verified, not merely screen pinning.
- Lock/unlock after reboot, power loss, offline due-date crossing, clock rollback, early/partial/full payment and reconnection.
- Test Home, Back, settings shortcuts, uninstall, safe boot and factory-reset escape attempts; record what cannot be prevented.
- Final release removes all restrictions and Device Owner; failed release must not be reported as confirmed.
- HDMI/live-TV/source switching and hardware reset limits documented. Locking a box cannot control the television's other inputs.

This app is not for Tizen/webOS and is not guaranteed to prevent hardware factory resets or every TV input. Shared security fixes need separate commits and tests in both mobile and TV repositories.
