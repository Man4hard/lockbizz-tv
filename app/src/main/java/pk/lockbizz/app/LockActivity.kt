package pk.lockbizz.app
import android.content.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
class LockActivity:AppCompatActivity() {
 private lateinit var screen:TvUi.Screen
 private val handler=Handler(Looper.getMainLooper())
 private val refresh=object:Runnable{override fun run(){screen.refresh(this@LockActivity);handler.postDelayed(this,5000)}}
 private val finisher=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){runCatching{stopLockTask()};finish()}}
 override fun onCreate(state:Bundle?){super.onCreate(state);render();onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){override fun handleOnBackPressed(){}});ContextCompat.registerReceiver(this,finisher,IntentFilter(ACTION_FINISH),ContextCompat.RECEIVER_NOT_EXPORTED)}
 private fun render(){screen=TvUi.screen(this,true,{TvUi.keypad(this,TvUi.text(this,"Enter unlock code","اَن لاک کوڈ درج کریں"),"1234567890",8){tryCode(it)}},{},{TvUi.toggle(this);render()})}
 override fun onResume(){super.onResume();if(!SecureStore(this).locked){finish();return};screen.refresh(this);LockManager.ensureKiosk(this);if(LockManager.isOwner(this))runCatching{startLockTask()};handler.post(refresh)}
 override fun onPause(){handler.removeCallbacks(refresh);super.onPause()}
    private fun tryCode(code: String): Boolean {
        val s = SecureStore(this)
        val nowHour = ClockGuard.trustedNow(this) / 3_600_000L
        val r = OfflineCode.verify(OfflineCode.hex(s.deviceSecretHex), s.deviceId, code, s.lastUsedCounter, nowHour)
        if (r == null) return false
        s.lastUsedCounter = r.counter
        EventQueue.add(this, "unlock", mapOf("method" to "offline_code", "counter" to r.counter, "action" to r.action))
        when (r.action) {
            "release" -> LockManager.release(this)
            "extend" -> { s.dueDateMillis = ClockGuard.trustedNow(this) + 3 * 86_400_000L; LockManager.unlock(this, "extend_code") }
            else -> LockManager.unlock(this, "offline_code")
        }
        Scheduler.scheduleAll(this)
        return true
    }

 override fun onDestroy(){unregisterReceiver(finisher);super.onDestroy()}
 companion object{const val ACTION_FINISH="pk.lockbizz.tv.FINISH_LOCK"}
}
