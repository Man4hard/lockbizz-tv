package pk.lockbizz.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import org.json.JSONArray

/** Landscape, remote-only TV interface. Contact QR never includes enrollment credentials. */
object TvUi {
    private const val TEAL = 0xff003441.toInt()
    fun dp(c: Context, n: Int) = (c.resources.displayMetrics.density * n).toInt()
    fun english(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("english", false)
    fun text(c: Context, en: String, ur: String) = if (english(c)) en else ur
    fun toggle(c: Context) { c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("english", !english(c)).apply() }
    fun label(c: Context, value: String, size: Float = 20f): TextView = TextView(c).apply {
        text = value; textSize = size; setTextColor(TEAL); setPadding(0, dp(c,4),0,dp(c,4))
        if (!english(c)) typeface = runCatching { ResourcesCompat.getFont(c,R.font.nastaliq) }.getOrNull()
    }
    private fun bg(color: Int, stroke: Int = color) = GradientDrawable().apply { setColor(color); cornerRadius=12f; setStroke(3,stroke) }
    fun button(c: Context, value: String, action: () -> Unit): Button = Button(c).apply {
        text = value; textSize=18f; isFocusable=true; isFocusableInTouchMode=true; minimumHeight=dp(c,52)
        val colors = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused),bg(TEAL,0xfff59e0b.toInt()))
            addState(intArrayOf(android.R.attr.state_pressed),bg(TEAL))
            addState(intArrayOf(),bg(0xffe7f0f1.toInt(),TEAL))
        }
        background=colors; setTextColor(android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_focused),intArrayOf()),intArrayOf(Color.WHITE,TEAL)))
        setOnClickListener { action() }
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(c,10) }
    }
    class Screen(val shop:TextView,val state:TextView,val amount:TextView,val due:TextView,val wallet:TextView,val support:TextView,val management:TextView) {
        fun refresh(a:AppCompatActivity) {
            val s=SecureStore(a)
            shop.text=s.shopName.ifEmpty { "Lockbizz TV" }
            state.text=when {s.released->text(a,"Released","ٹی وی ریلیز ہو گیا"); s.locked->text(a,"TV Locked","ٹی وی لاک ہے"); s.deviceId.isEmpty()->text(a,"Not linked","لنک نہیں ہے"); else->text(a,"Active","فعال")}
            amount.text="PKR "+(s.dueAmount.toLongOrNull()?.let { "%,d".format(it) }?:s.dueAmount.ifEmpty {"0"})
            due.text=text(a,"Due date: ","آخری تاریخ: ")+(InstallmentDate.inPakistan(s.dueDateMillis)?.toString()?:"—")
            support.text=text(a,"Shop contact: ","دکان کا نمبر: ")+s.supportPhone
            management.text=if(LockManager.isOwner(a))text(a,"Device management active — model testing still required","ڈیوائس انتظام فعال ہے — اصل ماڈل کی آزمائش ضروری ہے") else text(a,"Not managed: linking alone does not protect this TV","انتظام فعال نہیں: صرف لنک ہونے سے ٹی وی محفوظ نہیں ہوتا")
            val ep=runCatching { val arr=JSONArray(s.walletsJson.ifEmpty {"[]"}); (0 until arr.length()).map{arr.getJSONObject(it)}.firstOrNull{it.optString("id")=="easypaisa"} }.getOrNull()
            wallet.text=ep?.let{text(a,"Pay to Easypaisa\n","ایزی پیسہ پر ادائیگی کریں\n")+it.optString("number")+"\n"+it.optString("title")}.orEmpty()
            wallet.visibility=if(wallet.text.isEmpty())View.GONE else View.VISIBLE
        }
    }
    fun screen(a:AppCompatActivity,locked:Boolean,onCode:()->Unit,onLink:()->Unit,onLanguage:()->Unit):Screen {
        val scroll=ScrollView(a).apply {setBackgroundColor(0xfff4f7f7.toInt());isFillViewport=true}
        val row=LinearLayout(a).apply {orientation=LinearLayout.HORIZONTAL;setPadding(dp(a,40),dp(a,28),dp(a,40),dp(a,28));gravity=Gravity.CENTER_VERTICAL;layoutDirection=if(english(a))View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL}
        scroll.addView(row)
        val card=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;background=bg(Color.WHITE);setPadding(dp(a,28),dp(a,20),dp(a,28),dp(a,20))}
        row.addView(card,LinearLayout.LayoutParams(0,-2,1.3f).apply {marginEnd=dp(a,28)})
        val shop=label(a,"",28f);val state=label(a,"",30f);val amount=label(a,"",36f);val due=label(a,"");val wallet=label(a,"");val support=label(a,"");val management=label(a,"",16f)
        listOf(shop,state,amount,due,wallet,support,management).forEach{card.addView(it)}
        val actions=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL};row.addView(actions,LinearLayout.LayoutParams(0,-2,1f))
        actions.addView(button(a,text(a,"Contact Shop","دکان سے رابطہ")){contact(a)})
        if(locked)actions.addView(button(a,text(a,"Enter unlock code","اَن لاک کوڈ درج کریں"),onCode))
        else actions.addView(button(a,text(a,"Check in now","ابھی رابطہ کریں")){Scheduler.checkInNow(a);Toast.makeText(a,text(a,"Check-in queued","رابطے کی درخواست بھیج دی"),Toast.LENGTH_SHORT).show()})
        if(!locked&&SecureStore(a).deviceId.isEmpty())actions.addView(button(a,text(a,"Link this TV","ٹی وی لنک کریں"),onLink))
        actions.addView(button(a,if(english(a))"اردو" else "English",onLanguage))
        actions.addView(label(a,text(a,"Use the remote arrow keys and OK. Your shop records payments. Other TV inputs may remain available.","ریموٹ کے تیر اور او کے استعمال کریں۔ ادائیگی دکان درج کرے گی۔ دوسرے ٹی وی ان پٹ کھلے رہ سکتے ہیں۔"),16f))
        a.setContentView(scroll);return Screen(shop,state,amount,due,wallet,support,management).also{it.refresh(a)}
    }
    fun contact(a:AppCompatActivity) {
        val s=SecureStore(a);val box=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(a,24),dp(a,16),dp(a,24),dp(a,16))}
        box.addView(label(a,s.shopName+"\n"+s.supportPhone))
        val digits=s.supportPhone.filter{it.isDigit()}.let{if(it.startsWith("0"))"92"+it.drop(1) else it}
        if(digits.isNotEmpty()) {
            val m=MultiFormatWriter().encode("https://wa.me/$digits",BarcodeFormat.QR_CODE,320,320)
            val bmp=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888)
            for(y in 0 until 320)for(x in 0 until 320)bmp.setPixel(x,y,if(m[x,y])Color.BLACK else Color.WHITE)
            box.addView(ImageView(a).apply{setImageBitmap(bmp);contentDescription="Shop WhatsApp QR"},LinearLayout.LayoutParams(dp(a,220),dp(a,220)).apply{gravity=Gravity.CENTER_HORIZONTAL})
            box.addView(label(a,text(a,"Scan with your phone to contact the shop.","دکان سے رابطے کے لیے اپنے فون سے اسکین کریں۔")))
        } else box.addView(label(a,text(a,"Shop contact is not set yet.","دکان کا نمبر ابھی درج نہیں ہے۔")))
        AlertDialog.Builder(a).setTitle(text(a,"Contact Shop","دکان سے رابطہ")).setView(box).setPositiveButton(text(a,"Close","بند کریں"),null).show()
    }
    fun keypad(a:AppCompatActivity,title:String,alphabet:String,max:Int,onSubmit:(String)->Boolean) {
        val box=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(a,20),dp(a,12),dp(a,20),dp(a,12))}
        val value=StringBuilder();val display=label(a,"",24f).apply{typeface=Typeface.MONOSPACE;textDirection=View.TEXT_DIRECTION_LTR};box.addView(display)
        val grid=GridLayout(a).apply{columnCount=if(alphabet.length>10)8 else 3}
        box.addView(grid)
        alphabet.forEach {ch-> grid.addView(button(a,ch.toString()){if(value.length<max){value.append(ch);display.text=value.toString()}},GridLayout.LayoutParams().apply{width=dp(a,58);height=dp(a,46);setMargins(3,3,3,3)}) }
        box.addView(button(a,text(a,"Delete","حذف")){if(value.isNotEmpty()){value.deleteCharAt(value.length-1);display.text=value.toString()}})
        val feedback=label(a,"");box.addView(feedback)
        val dlg=AlertDialog.Builder(a).setTitle(title).setView(box).setNegativeButton(text(a,"Cancel","واپس"),null).create()
        box.addView(button(a,text(a,"Submit","درج کریں")){if(onSubmit(value.toString()))dlg.dismiss() else feedback.text=text(a,"Invalid code or link request in progress.","کوڈ غلط ہے یا رابطہ جاری ہے۔")})
        dlg.show()
    }
}
