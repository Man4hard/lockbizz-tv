package pk.lockbizz.app

import android.annotation.SuppressLint
import android.content.Context
import android.telephony.SubscriptionManager

object SimWatcher {
    @SuppressLint("MissingPermission")
    fun check(ctx: Context) {
        val s = SecureStore(ctx)
        val current = runCatching {
            ctx.getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList
                ?.joinToString(",") { "${it.subscriptionId}:${it.carrierName}:${it.number ?: ""}" } ?: ""
        }.getOrDefault("")
        if (s.simSerial.isNotEmpty() && current != s.simSerial)
            EventQueue.add(ctx, "sim_change", mapOf("old" to s.simSerial, "new" to current))
        s.simSerial = current
    }
}
