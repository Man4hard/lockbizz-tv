# Lockbizz TV architecture
- This repository delivers only the TV APK (`pk.lockbizz.tv`); keep the Kotlin namespace stable when reusing mobile logic. Why: separate releases without breaking shared protocol code.
- OfflineCode.kt remains byte-identical to current mobile OfflineCode.kt and pinned against its reference vectors. Why: the dashboard generates the same signed offline codes.
- TvUi owns remote focus, landscape layout and in-app contact QR; no dialer, SIM or location calls. Why: TVs do not promise handset hardware.
- Preserve signed heartbeat/enrollment-token checks and encrypted state. Why: TV control must not weaken mobile security.
- Only declare protection for real models that pass the README checklist; linking alone is not Device Owner proof. Why: consumer TV firmware varies.
- Timing uses ReminderPlan and LockManager.lockAt with Pakistan dates and the server's zero grace. Why: match the owner's existing installment rules.
- Release is confirmed locally only after Device Owner and restrictions are removed. Why: failed policy calls must not create a false release.
