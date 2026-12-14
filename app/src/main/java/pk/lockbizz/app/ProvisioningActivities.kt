package pk.lockbizz.app

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Bundle

/** Android 10+ asks the app which mode to set up: always a fully managed (Device Owner) phone. */
class GetProvisioningModeActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Provisioning.save(this, Provisioning.extrasOf(intent))
        setResult(RESULT_OK, Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE,
            DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE))
        finish()
    }
}

/** Android 10+ final setup step: receives the QR extras (device id, token, secret). */
class PolicyComplianceActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Provisioning.save(this, Provisioning.extrasOf(intent))
        runCatching { LockManager.applyBasePolicy(this) }
        setResult(RESULT_OK)
        finish()
    }
}
