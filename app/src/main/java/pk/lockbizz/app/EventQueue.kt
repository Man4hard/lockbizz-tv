package pk.lockbizz.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persistent offline retry queue for device_events. Flushed by heartbeat. */
object EventQueue {
    private const val FILE = "event_queue.json"
    @Synchronized fun add(ctx: Context, type: String, payload: Map<String, Any?>) {
        val arr = read(ctx)
        arr.put(JSONObject().put("type", type).put("payload", JSONObject(payload))
            .put("ts", ClockGuard.trustedNow(ctx)).put("id", java.util.UUID.randomUUID().toString()))
        while (arr.length() > 500) arr.remove(0)
        ctx.openFileOutput(FILE, Context.MODE_PRIVATE).use { it.write(arr.toString().toByteArray()) }
    }
    @Synchronized fun drain(ctx: Context): JSONArray = read(ctx)
    @Synchronized fun clear(ctx: Context, n: Int) {
        val arr = read(ctx); val rest = JSONArray()
        for (i in n until arr.length()) rest.put(arr.get(i))
        ctx.openFileOutput(FILE, Context.MODE_PRIVATE).use { it.write(rest.toString().toByteArray()) }
    }
    private fun read(ctx: Context) = runCatching { JSONArray(ctx.openFileInput(FILE).bufferedReader().readText()) }.getOrElse { JSONArray() }
    fun flushBlocking(ctx: Context) = runCatching { Api.sendEvents(ctx) }
}
