package pk.lockbizz.app

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONObject

/** FCM data message: { "kind":"command", "command": "{...json...}" } or { "kind":"sync" } */
class LockbizzMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(m: RemoteMessage) {
        when (m.data["kind"]) {
            "command" -> m.data["command"]?.let { Commands.handle(this, JSONObject(it)) }
            else -> androidx.work.WorkManager.getInstance(this)
                .enqueue(androidx.work.OneTimeWorkRequestBuilder<HeartbeatWorker>().build())
        }
    }
    override fun onNewToken(token: String) = EventQueue.add(this, "fcm_token", mapOf("token" to token))
}
