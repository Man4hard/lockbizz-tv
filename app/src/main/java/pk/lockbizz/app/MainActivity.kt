package pk.lockbizz.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** TV status screen: shows the installment, links the TV to a sale and checks in with the shop. */
class MainActivity : AppCompatActivity() {
    private lateinit var screen: TvUi.Screen
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { screen.refresh(this@MainActivity); handler.postDelayed(this, 5000) }
    }
    private var linking = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        render()
        val s = SecureStore(this)
        if (!s.consentAccepted) TvUi.notice(
            this,
            TvUi.text(this, "TV installment agreement", "ٹی وی قسطوں کا معاہدہ"),
            TvUi.text(
                this,
                "This financed TV may lock when payments are unpaid. Management protection depends on the tested model. This app does not collect location or SIM information. Final payment requests removal of the app's restrictions.",
                "قسط ادا نہ ہونے پر ٹی وی لاک ہو سکتا ہے۔ حفاظت اصل ماڈل کی آزمائش پر منحصر ہے۔ ایپ لوکیشن یا سم معلومات نہیں لیتی۔ آخری ادائیگی پر پابندیاں ہٹانے کی درخواست ہوتی ہے۔",
            ),
            TvUi.text(this, "I agree", "میں متفق ہوں"),
        ) { s.consentAccepted = true; askLink() }
    }

    private fun render() {
        screen = TvUi.screen(this, false, {}, { askLink() }, { TvUi.toggle(this); render() })
    }

    override fun onResume() {
        super.onResume()
        LockManager.ensureKiosk(this)
        LockManager.evaluate(this)
        screen.refresh(this)
        Scheduler.checkInNow(this)
        handler.removeCallbacks(refresh)
        handler.post(refresh)
        askNotifications()
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    /** Asked once per app start and never while locked: asking on every return made the screen flash in a loop. */
    private fun askNotifications() {
        if (askedNotifications || Build.VERSION.SDK_INT < 33 || SecureStore(this).locked) return
        askedNotifications = true
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun askLink() {
        if (SecureStore(this).deviceId.isNotEmpty()) return
        TvUi.keypad(this, TvUi.text(this, "Link this TV", "ٹی وی لنک کریں"), "ABCDEFGHJKLMNPQRSTUVWXYZ23456789", 10) { code ->
            if (linking || code.length != 10) false else {
                linking = true
                Thread {
                    val result = runCatching { Api.link(this, code) }
                    runOnUiThread {
                        linking = false
                        if (result.getOrNull() == true) {
                            render()
                            Scheduler.checkInNow(this)
                            Toast.makeText(this, TvUi.text(this, "TV linked; verify device management separately", "ٹی وی لنک ہو گیا، ڈیوائس انتظام الگ تصدیق کریں"), Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(this, TvUi.text(this, "Link failed. Check Wi-Fi and get a fresh code.", "لنک نہیں ہوا۔ وائی فائی اور نیا کوڈ چیک کریں۔"), Toast.LENGTH_LONG).show()
                            askLink()
                        }
                    }
                }.start()
                true
            }
        }
    }

    companion object { private var askedNotifications = false }
}
