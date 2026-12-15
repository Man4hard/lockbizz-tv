package pk.lockbizz.app

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import org.json.JSONArray
import org.json.JSONObject
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Landscape, remote-only TV interface in the owner's light card design.
 * Every control is reachable with the remote arrows and OK. Contact QR never includes enrollment credentials.
 */
object TvUi {
    private const val TEAL = 0xff003441.toInt()
    private const val TEAL_SOFT = 0xffe8f1f3.toInt()
    private const val INK = 0xff10272d.toInt()
    private const val MUTED = 0xff5b6b70.toInt()
    private const val LINE = 0xffd5e0e3.toInt()
    private const val RED = 0xffd92d20.toInt()
    private const val RED_SOFT = 0xfffdecea.toInt()
    private const val GREEN = 0xff12805c.toInt()
    private const val GREEN_SOFT = 0xffe6f6ef.toInt()
    private const val AMBER = 0xfff59e0b.toInt()
    private const val AMBER_DARK = 0xffb45309.toInt()
    private const val AMBER_SOFT = 0xfffef3c7.toInt()
    private const val PAGE_TOP = 0xfff8fbfb.toInt()
    private const val PAGE_BOTTOM = 0xffe2ecee.toInt()
    private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    enum class Kind { PRIMARY, OUTLINE, QUIET, KEY }

    private var urduFace: Typeface? = null
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun dp(c: Context, n: Int) = (c.resources.displayMetrics.density * n).toInt()
    fun english(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("english", false)
    fun text(c: Context, en: String, ur: String) = if (english(c)) en else ur
    fun toggle(c: Context) { c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("english", !english(c)).apply() }

    private fun direction(c: Context) = if (english(c)) View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
    private fun nastaliq(c: Context): Typeface? =
        urduFace ?: runCatching { ResourcesCompat.getFont(c, R.font.nastaliq) }.getOrNull()?.also { urduFace = it }

    /** [latin] is for numbers and codes: always left to right in the plain typeface, even on the Urdu screen. */
    fun label(c: Context, value: String, size: Float = 20f, color: Int = INK, bold: Boolean = false, latin: Boolean = false): TextView =
        TextView(c).apply {
            text = value; textSize = size; setTextColor(color)
            val urdu = if (latin || english(c)) null else nastaliq(c)
            typeface = urdu ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (latin) textDirection = View.TEXT_DIRECTION_LTR
        }

    private fun shape(c: Context, fill: Int, radius: Int, stroke: Int = Color.TRANSPARENT, strokeDp: Int = 0) =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(c, radius).toFloat()
            if (strokeDp > 0) setStroke(dp(c, strokeDp), stroke)
        }

    private fun column(c: Context) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false
    }

    private fun params(width: Int = MATCH, height: Int = WRAP, top: Int = 0) =
        LinearLayout.LayoutParams(width, height).apply { topMargin = top }

    /** A remote-friendly button: the focused one fills dark teal, gains an amber ring and grows slightly. */
    fun button(c: Context, value: String, kind: Kind = Kind.OUTLINE, action: () -> Unit): TextView =
        label(c, value, if (kind == Kind.QUIET) 17f else 20f, bold = true, latin = kind == Kind.KEY).apply {
            gravity = Gravity.CENTER
            isClickable = true; isFocusable = true; isFocusableInTouchMode = false
            minHeight = dp(c, if (kind == Kind.QUIET) 46 else 58)
            setPadding(dp(c, 18), dp(c, 4), dp(c, 18), dp(c, 4))
            val radius = if (kind == Kind.KEY) 12 else 16
            val idleFill = when (kind) { Kind.PRIMARY -> TEAL; Kind.OUTLINE -> Color.WHITE; Kind.QUIET -> Color.TRANSPARENT; Kind.KEY -> TEAL_SOFT }
            val idleStroke = when (kind) { Kind.OUTLINE -> TEAL; Kind.QUIET -> LINE; else -> idleFill }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), shape(c, TEAL, radius, AMBER, 4))
                addState(intArrayOf(android.R.attr.state_pressed), shape(c, TEAL, radius))
                addState(intArrayOf(), shape(c, idleFill, radius, idleStroke, 2))
            }
            val idleText = when (kind) { Kind.PRIMARY -> Color.WHITE; Kind.QUIET -> MUTED; else -> TEAL }
            setTextColor(ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf(android.R.attr.state_pressed), intArrayOf()),
                intArrayOf(Color.WHITE, Color.WHITE, idleText),
            ))
            setOnFocusChangeListener { v, focused ->
                val scale = if (focused) 1.05f else 1f
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start()
            }
            setOnClickListener { action() }
        }

    class Screen internal constructor(private val update: (AppCompatActivity) -> Unit) {
        fun refresh(a: AppCompatActivity) = update(a)
    }

    private class Tone(val title: String, val body: String, val color: Int, val soft: Int, val glyph: String?)

    private fun tone(a: AppCompatActivity, s: SecureStore): Tone = when {
        s.released -> Tone(
            text(a, "TV Released", "ٹی وی ریلیز ہو گیا"),
            text(a, "All installments are paid. This TV is yours.", "تمام قسطیں ادا ہو گئیں۔ یہ ٹی وی اب آپ کا ہے۔"),
            GREEN, GREEN_SOFT, "✓")
        s.locked -> Tone(
            text(a, "TV Locked", "ٹی وی لاک ہے"),
            text(a, "This TV is locked by your shop. Pay your installment, then contact the shop to unlock it.",
                "یہ ٹی وی دکان کی طرف سے لاک ہے۔ قسط ادا کریں، پھر ٹی وی کھلوانے کے لیے دکان سے رابطہ کریں۔"),
            RED, RED_SOFT, null)
        s.deviceId.isEmpty() -> Tone(
            text(a, "Not linked", "ٹی وی لنک نہیں ہے"),
            text(a, "Enter the link code from your shop to connect this TV.", "ٹی وی جوڑنے کے لیے دکان سے ملا ہوا کوڈ درج کریں۔"),
            AMBER_DARK, AMBER_SOFT, "!")
        else -> Tone(
            text(a, "Active", "ٹی وی فعال ہے"),
            text(a, "Pay your installment on time to keep this TV unlocked.", "ٹی وی کھلا رکھنے کے لیے قسط وقت پر ادا کریں۔"),
            GREEN, GREEN_SOFT, "✓")
    }

    private fun wallets(s: SecureStore): List<JSONObject> = runCatching {
        val arr = JSONArray(s.walletsJson.ifEmpty { "[]" })
        (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optString("number").isNotEmpty() }
    }.getOrDefault(emptyList())

    private fun isEasypaisa(w: JSONObject) =
        w.optString("id") == "easypaisa" || w.optString("label").contains("easypaisa", ignoreCase = true)

    private fun money(raw: String) = "PKR " + (raw.toLongOrNull()?.let { "%,d".format(Locale.ENGLISH, it) } ?: raw.ifEmpty { "0" })

    fun screen(a: AppCompatActivity, locked: Boolean, onCode: () -> Unit, onLink: () -> Unit, onLanguage: () -> Unit): Screen {
        a.window.setBackgroundDrawable(ColorDrawable(PAGE_TOP))
        val scroll = ScrollView(a).apply {
            isFillViewport = true; isFocusable = false; layoutDirection = direction(a)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(PAGE_TOP, PAGE_BOTTOM))
        }
        val page = column(a).apply { gravity = Gravity.CENTER; setPadding(dp(a, 56), dp(a, 22), dp(a, 56), dp(a, 22)) }
        scroll.addView(page, FrameLayout.LayoutParams(MATCH, WRAP))

        // Shop name, centred at the top.
        val shop = label(a, "", 26f, TEAL, bold = true).apply { gravity = Gravity.CENTER }
        page.addView(shop, params())

        val card = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false
            background = shape(a, Color.WHITE, 28, LINE, 1); elevation = dp(a, 6).toFloat()
            setPadding(dp(a, 32), dp(a, 26), dp(a, 32), dp(a, 26))
        }
        page.addView(card, params(top = dp(a, 12)))

        // Status side: what happened and how much is owed.
        val status = column(a).apply { gravity = Gravity.CENTER_HORIZONTAL }
        card.addView(status, LinearLayout.LayoutParams(0, WRAP, 1.2f).apply { gravity = Gravity.CENTER_VERTICAL })
        val badge = FrameLayout(a)
        val lockIcon = ImageView(a).apply { setImageResource(R.drawable.ls_ic_lock) }
        val glyph = label(a, "", 34f, bold = true, latin = true).apply { gravity = Gravity.CENTER }
        badge.addView(lockIcon, FrameLayout.LayoutParams(dp(a, 38), dp(a, 38), Gravity.CENTER))
        badge.addView(glyph, FrameLayout.LayoutParams(MATCH, MATCH))
        status.addView(badge, params(dp(a, 72), dp(a, 72)))
        val state = label(a, "", 30f, bold = true).apply { gravity = Gravity.CENTER }
        status.addView(state, params(top = dp(a, 8)))
        val message = label(a, "", 17f, MUTED).apply { gravity = Gravity.CENTER }
        status.addView(message, params(top = dp(a, 2)))

        val amountBox = column(a).apply {
            gravity = Gravity.CENTER_HORIZONTAL; background = shape(a, TEAL_SOFT, 18)
            setPadding(dp(a, 20), dp(a, 10), dp(a, 20), dp(a, 12))
        }
        val amountCaption = label(a, "", 15f, MUTED).apply { gravity = Gravity.CENTER }
        val amount = label(a, "", 42f, TEAL, bold = true, latin = true).apply { gravity = Gravity.CENTER }
        val due = label(a, "", 17f, INK).apply { gravity = Gravity.CENTER }
        amountBox.addView(amountCaption, params()); amountBox.addView(amount, params()); amountBox.addView(due, params())
        status.addView(amountBox, params(top = dp(a, 12)))

        val progressCaption = label(a, "", 15f, MUTED).apply { gravity = Gravity.CENTER }
        val paidBar = View(a).apply { background = shape(a, GREEN, 4) }
        val restBar = View(a)
        val bar = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; background = shape(a, LINE, 4) }
        bar.addView(paidBar, LinearLayout.LayoutParams(0, MATCH, 0f)); bar.addView(restBar, LinearLayout.LayoutParams(0, MATCH, 1f))
        status.addView(progressCaption, params(top = dp(a, 10)))
        status.addView(bar, params(height = dp(a, 8), top = dp(a, 4)))

        card.addView(View(a).apply { setBackgroundColor(LINE) },
            LinearLayout.LayoutParams(dp(a, 1), MATCH).apply { marginStart = dp(a, 28); marginEnd = dp(a, 28) })

        // Action side: where to pay and what the remote can do.
        val actions = column(a)
        card.addView(actions, LinearLayout.LayoutParams(0, WRAP, 1f).apply { gravity = Gravity.CENTER_VERTICAL })
        val walletBox = column(a).apply {
            background = shape(a, GREEN_SOFT, 18, GREEN, 1); setPadding(dp(a, 18), dp(a, 8), dp(a, 18), dp(a, 10))
        }
        val walletCaption = label(a, text(a, "Pay to Easypaisa", "ایزی پیسہ پر ادائیگی کریں"), 15f, GREEN, bold = true)
        val walletNumber = label(a, "", 30f, INK, bold = true, latin = true)
        val walletTitle = label(a, "", 16f, MUTED)
        walletBox.addView(walletCaption, params()); walletBox.addView(walletNumber, params()); walletBox.addView(walletTitle, params())
        actions.addView(walletBox, params())
        val support = label(a, "", 17f, MUTED)
        actions.addView(support, params(top = dp(a, 6)))

        val linked = SecureStore(a).deviceId.isNotEmpty()
        val buttons = mutableListOf<TextView>()
        if (locked) {
            buttons += button(a, text(a, "Contact Shop", "دکان سے رابطہ"), Kind.OUTLINE) { contact(a) }
            buttons += button(a, text(a, "Enter Code", "کوڈ درج کریں"), Kind.PRIMARY, onCode)
        } else {
            if (!linked) buttons += button(a, text(a, "Link this TV", "ٹی وی لنک کریں"), Kind.PRIMARY, onLink)
            buttons += button(a, text(a, "Contact Shop", "دکان سے رابطہ"), Kind.OUTLINE) { contact(a) }
        }
        // The other language's name is shown in its own script, so it is readable before switching.
        buttons += button(a, if (english(a)) "اردو" else "English", Kind.QUIET, onLanguage).apply {
            typeface = if (english(a)) nastaliq(a) ?: Typeface.DEFAULT_BOLD else Typeface.DEFAULT_BOLD
        }
        buttons.forEach { actions.addView(it, params(top = dp(a, 12))) }

        val hint = label(a, text(a,
            "Use the remote arrows and OK. Your shop records the payment and unlocks the TV.",
            "ریموٹ کے تیر اور او کے استعمال کریں۔ دکان ادائیگی درج کر کے ٹی وی کھول دے گی۔"), 15f, MUTED).apply { gravity = Gravity.CENTER }
        page.addView(hint, params(top = dp(a, 12)))
        val management = label(a, "", 13f, MUTED).apply { gravity = Gravity.CENTER; visibility = if (locked) View.GONE else View.VISIBLE }
        page.addView(management, params())

        a.setContentView(scroll)
        // The first button starts focused, so OK works straight away.
        focusFirst(buttons.first())

        return Screen { act ->
            val s = SecureStore(act)
            val t = tone(act, s)
            shop.text = s.shopName.ifEmpty { "Lockbizz TV" }
            badge.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(t.soft) }
            lockIcon.visibility = if (t.glyph == null) View.VISIBLE else View.GONE
            lockIcon.setColorFilter(t.color)
            glyph.text = t.glyph.orEmpty(); glyph.setTextColor(t.color)
            glyph.visibility = if (t.glyph == null) View.GONE else View.VISIBLE
            state.text = t.title; state.setTextColor(t.color)
            message.text = t.body

            val owes = s.deviceId.isNotEmpty() && !s.released && (s.dueAmount.isNotEmpty() || s.dueDateMillis > 0L)
            amountBox.visibility = if (owes) View.VISIBLE else View.GONE
            amountCaption.text = if (s.locked) text(act, "Amount due", "واجب الادا رقم") else text(act, "Next installment", "اگلی قسط")
            amount.text = money(s.dueAmount)
            val date = InstallmentDate.inPakistan(s.dueDateMillis)?.format(dateFormat)
            due.text = text(act, "Due date: ", "آخری تاریخ: ") + (date ?: "—")
            due.visibility = if (date == null) View.GONE else View.VISIBLE

            val total = s.installmentsTotal; val paid = s.installmentsPaid.coerceIn(0L, total.coerceAtLeast(0L))
            val showProgress = owes && total > 0L
            progressCaption.visibility = if (showProgress) View.VISIBLE else View.GONE
            bar.visibility = progressCaption.visibility
            if (showProgress) {
                progressCaption.text = text(act, "Installments paid: $paid of $total", "ادا شدہ قسطیں: $total میں سے $paid")
                (paidBar.layoutParams as LinearLayout.LayoutParams).weight = paid.toFloat()
                (restBar.layoutParams as LinearLayout.LayoutParams).weight = (total - paid).toFloat()
                bar.requestLayout()
            }

            val ep = wallets(s).firstOrNull { isEasypaisa(it) }
            walletBox.visibility = if (ep == null) View.GONE else View.VISIBLE
            walletNumber.text = ep?.optString("number").orEmpty()
            walletTitle.text = ep?.optString("title").orEmpty()
            walletTitle.visibility = if (walletTitle.text.isEmpty()) View.GONE else View.VISIBLE
            support.text = text(act, "Shop contact: ", "دکان کا نمبر: ") + s.supportPhone
            support.visibility = if (s.supportPhone.isEmpty()) View.GONE else View.VISIBLE

            management.text = if (LockManager.isOwner(act))
                text(act, "Device management active — model testing still required", "ڈیوائس انتظام فعال ہے — اصل ماڈل کی آزمائش ضروری ہے")
            else text(act, "Not managed: linking alone does not protect this TV", "انتظام فعال نہیں: صرف لنک ہونے سے ٹی وی محفوظ نہیں ہوتا")
        }.also { it.refresh(a) }
    }

    /** A white card pop-up in the same style as the screen (system dialogs turn dark on TVs in night mode). */
    private fun sheet(a: AppCompatActivity, widthDp: Int, cancelable: Boolean = true): Pair<Dialog, LinearLayout> {
        val dialog = Dialog(a)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelable); dialog.setCanceledOnTouchOutside(cancelable)
        val box = column(a).apply {
            background = shape(a, Color.WHITE, 24); layoutDirection = direction(a)
            setPadding(dp(a, 28), dp(a, 22), dp(a, 28), dp(a, 24))
        }
        val width = minOf(dp(a, widthDp), a.resources.displayMetrics.widthPixels - dp(a, 48))
        dialog.setContentView(box, ViewGroup.LayoutParams(width, WRAP))
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(width, WRAP)
        return dialog to box
    }

    private fun focusFirst(v: View) { v.post { v.requestFocus() } }

    /** One message with one button; the remote cannot dismiss it any other way. */
    fun notice(a: AppCompatActivity, title: String, message: String, confirm: String, onConfirm: () -> Unit) {
        val (dialog, box) = sheet(a, 640, cancelable = false)
        box.addView(label(a, title, 24f, TEAL, bold = true), params())
        box.addView(label(a, message, 18f, INK), params(top = dp(a, 8)))
        val ok = button(a, confirm, Kind.PRIMARY) { dialog.dismiss(); onConfirm() }
        box.addView(ok, params(top = dp(a, 18)))
        dialog.show(); focusFirst(ok)
    }

    private fun qr(content: String, size: Int): Bitmap {
        val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    fun contact(a: AppCompatActivity) {
        val s = SecureStore(a)
        val digits = s.supportPhone.filter { it.isDigit() }.let { if (it.startsWith("0")) "92" + it.drop(1) else it }
        val (dialog, box) = sheet(a, if (digits.isEmpty()) 520 else 720)
        box.addView(label(a, text(a, "Contact Shop", "دکان سے رابطہ"), 24f, TEAL, bold = true), params())
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
        box.addView(row, params(top = dp(a, 10)))
        val details = column(a)
        if (digits.isNotEmpty()) {
            val code = column(a).apply { gravity = Gravity.CENTER_HORIZONTAL }
            code.addView(ImageView(a).apply {
                setImageBitmap(qr("https://wa.me/$digits", 360)); contentDescription = "Shop WhatsApp QR"
                background = shape(a, Color.WHITE, 12, LINE, 1); setPadding(dp(a, 6), dp(a, 6), dp(a, 6), dp(a, 6))
            }, params(dp(a, 200), dp(a, 200)))
            code.addView(label(a, text(a, "Scan with your phone", "اپنے فون سے اسکین کریں"), 15f, MUTED).apply { gravity = Gravity.CENTER },
                params(dp(a, 200), top = dp(a, 4)))
            row.addView(code, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(a, 24) })
        }
        row.addView(details, LinearLayout.LayoutParams(0, WRAP, 1f))
        details.addView(label(a, s.shopName.ifEmpty { "Lockbizz TV" }, 22f, INK, bold = true), params())
        if (s.supportPhone.isNotEmpty()) {
            details.addView(label(a, text(a, "Phone / WhatsApp", "فون / واٹس ایپ"), 15f, MUTED), params(top = dp(a, 4)))
            details.addView(label(a, s.supportPhone, 26f, TEAL, bold = true, latin = true), params())
        } else details.addView(label(a, text(a, "Shop contact is not set yet.", "دکان کا نمبر ابھی درج نہیں ہے۔"), 17f, MUTED), params(top = dp(a, 4)))
        wallets(s).take(3).forEach { w ->
            val name = w.optString("label").ifEmpty { w.optString("id") }
            val holder = w.optString("title")
            details.addView(label(a, if (holder.isEmpty()) name else "$name — $holder", 15f, MUTED), params(top = dp(a, 6)))
            details.addView(label(a, w.optString("number"), 22f, INK, bold = true, latin = true), params())
        }
        val close = button(a, text(a, "Close", "بند کریں"), Kind.PRIMARY) { dialog.dismiss() }
        details.addView(close, params(top = dp(a, 14)))
        dialog.show(); focusFirst(close)
    }

    /** On-screen keypad. The remote's own number keys also type, and its delete key removes the last character. */
    fun keypad(a: AppCompatActivity, title: String, alphabet: String, max: Int, onSubmit: (String) -> Boolean) {
        val columns = if (alphabet.length > 10) 8 else 5
        val keyWidth = if (alphabet.length > 10) 50 else 66
        val gridWidth = columns * (keyWidth + 8)
        val (dialog, box) = sheet(a, 250 + 24 + gridWidth + 56)
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
        box.addView(row, params())
        val side = column(a)
        row.addView(side, LinearLayout.LayoutParams(dp(a, 250), WRAP).apply { marginEnd = dp(a, 24) })
        val grid = GridLayout(a).apply { columnCount = columns; layoutDirection = View.LAYOUT_DIRECTION_LTR; clipChildren = false; clipToPadding = false }
        row.addView(grid, LinearLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER_VERTICAL })

        val value = StringBuilder()
        side.addView(label(a, title, 22f, TEAL, bold = true), params())
        val display = label(a, "", 26f, TEAL, bold = true, latin = true).apply {
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; letterSpacing = 0.12f
            background = shape(a, TEAL_SOFT, 12); minHeight = dp(a, 54)
        }
        side.addView(display, params(top = dp(a, 8)))
        val feedback = label(a, "", 15f, RED)
        side.addView(feedback, params(top = dp(a, 4)))
        fun show() {
            display.text = value.toString() + "•".repeat(max - value.length)
            feedback.text = ""
        }
        fun type(ch: Char) { if (value.length < max) { value.append(ch); show() } }
        fun erase() { if (value.isNotEmpty()) { value.deleteCharAt(value.length - 1); show() } }
        show()

        alphabet.forEach { ch ->
            grid.addView(button(a, ch.toString(), Kind.KEY) { type(ch) }, GridLayout.LayoutParams().apply {
                width = dp(a, keyWidth); height = dp(a, 50); setMargins(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 4))
            })
        }
        side.addView(button(a, text(a, "Submit", "درج کریں"), Kind.PRIMARY) {
            if (value.length != max) {
                feedback.text = text(a, "Enter all $max characters.", "تمام $max حروف درج کریں۔")
            } else {
                val accepted = runCatching { onSubmit(value.toString()) }
                if (accepted.getOrDefault(false)) dialog.dismiss()
                else feedback.text = if (accepted.isFailure)
                    text(a, "Could not complete this action. Try again or contact your shop.", "یہ عمل مکمل نہیں ہوا۔ دوبارہ کوشش کریں یا دکان سے رابطہ کریں۔")
                else text(a, "Code not accepted. Check it or ask your shop for a new code.", "کوڈ قبول نہیں ہوا۔ کوڈ چیک کریں یا دکان سے نیا کوڈ لیں۔")
            }
        }, params(top = dp(a, 8)))
        side.addView(button(a, text(a, "Delete", "حذف کریں"), Kind.OUTLINE) { erase() }, params(top = dp(a, 10)))
        side.addView(button(a, text(a, "Cancel", "واپس"), Kind.QUIET) { dialog.dismiss() }, params(top = dp(a, 10)))

        dialog.setOnKeyListener { _, code, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            if (code == KeyEvent.KEYCODE_DEL) { erase(); return@setOnKeyListener true }
            val ch = when (code) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> '0' + (code - KeyEvent.KEYCODE_0)
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> '0' + (code - KeyEvent.KEYCODE_NUMPAD_0)
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 'A' + (code - KeyEvent.KEYCODE_A)
                else -> null
            }
            if (ch != null && alphabet.contains(ch)) { type(ch); true } else false
        }
        dialog.show(); focusFirst(grid.getChildAt(0))
    }
}
