package com.nanoos

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

class LauncherActivity : Activity() {

    private class AppEntry(val label: String, val pkg: String, val icon: Drawable)

    private val apps = ArrayList<AppEntry>()
    private lateinit var batteryText: TextView
    private lateinit var panel: LinearLayout
    private var panelOpen = false
    private var downY = 0f

    private val reqApk = 77

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private val adapter = object : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(position: Int): Any = apps[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val a = apps[position]
            return tile(a.label, a.icon, null, 0)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) batteryText.text = "🔋 ${level * 100 / scale}%"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#0F2027"),
                Color.parseColor("#203A43"),
                Color.parseColor("#2C5364")
            )
        )

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL

        // شريط الحالة
        val statusRow = LinearLayout(this)
        statusRow.orientation = LinearLayout.HORIZONTAL
        statusRow.gravity = Gravity.CENTER_VERTICAL
        statusRow.setPadding(dp(16), 0, dp(16), 0)
        val clock = TextClock(this)
        clock.format12Hour = "h:mm a"
        clock.format24Hour = "HH:mm"
        clock.textSize = 14f
        clock.setTextColor(Color.WHITE)
        val spacer = View(this)
        batteryText = TextView(this)
        batteryText.textSize = 13f
        batteryText.setTextColor(Color.WHITE)
        statusRow.addView(clock)
        statusRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        statusRow.addView(batteryText)
        content.addView(
            statusRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28))
        )

        // شبكة التطبيقات الحقيقية
        val grid = GridView(this)
        grid.numColumns = GridView.AUTO_FIT
        grid.columnWidth = dp(88)
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.verticalSpacing = dp(8)
        grid.setPadding(dp(24), dp(8), dp(24), dp(8))
        grid.clipToPadding = false
        grid.selector = GradientDrawable()
        grid.adapter = adapter
        grid.setOnItemClickListener { _, _, pos, _ -> launchApp(apps[pos]) }
        grid.setOnItemLongClickListener { _, _, pos, _ -> showAppMenu(apps[pos]); true }
        content.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // الشريط السفلي (Dock)
        val dock = LinearLayout(this)
        dock.orientation = LinearLayout.HORIZONTAL
        dock.gravity = Gravity.CENTER
        dock.setPadding(dp(12), dp(6), dp(12), dp(6))
        val dockBg = GradientDrawable()
        dockBg.cornerRadius = dp(26).toFloat()
        dockBg.setColor(Color.parseColor("#33FFFFFF"))
        dock.background = dockBg
        addDock(dock, "Linux", "🐧", "#E64A19") { startActivity(Intent(this, MainActivity::class.java)) }
        addDock(dock, "الملفات", "📁", "#1E88E5") { openFiles() }
        addDock(dock, "المتجر", "🛒", "#43A047") { openStore() }
        addDock(dock, "تثبيت APK", "📦", "#8E24AA") { pickApk() }
        addDock(dock, "الإعدادات", "⚙️", "#546E7A") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        val dockLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dockLp.gravity = Gravity.CENTER_HORIZONTAL
        dockLp.setMargins(0, dp(4), 0, dp(10))
        content.addView(dock, dockLp)

        root.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        // لوحة الإعدادات السريعة (اسحب من أعلى الشاشة)
        panel = LinearLayout(this)
        panel.orientation = LinearLayout.HORIZONTAL
        panel.gravity = Gravity.CENTER
        val panelBg = GradientDrawable()
        panelBg.cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat())
        panelBg.setColor(Color.parseColor("#EE1B2733"))
        panel.background = panelBg
        addQuick("📶", "Wi-Fi", Settings.ACTION_WIFI_SETTINGS)
        addQuick("🔵", "بلوتوث", Settings.ACTION_BLUETOOTH_SETTINGS)
        addQuick("☀️", "الشاشة", Settings.ACTION_DISPLAY_SETTINGS)
        addQuick("🔊", "الصوت", Settings.ACTION_SOUND_SETTINGS)
        addQuick("💾", "التخزين", Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        root.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)))
        panel.translationY = -dp(130).toFloat()

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        loadApps()
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(batteryReceiver) } catch (e: Exception) { }
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (panelOpen) setPanel(false)
        // الشاشة الرئيسية لا تُغلق بزر الرجوع
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> downY = ev.y
            MotionEvent.ACTION_UP -> {
                val dy = ev.y - downY
                if (!panelOpen && downY < dp(32) && dy > dp(60)) setPanel(true)
                else if (panelOpen && dy < -dp(50)) setPanel(false)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun setPanel(open: Boolean) {
        panelOpen = open
        panel.animate().translationY(if (open) 0f else -dp(130).toFloat()).setDuration(200).start()
    }

    // ---------- بناء العناصر ----------

    private fun tile(label: String, icon: Drawable?, emoji: String?, color: Int): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(0, dp(6), 0, dp(6))

        val box: View
        if (icon != null) {
            val iv = ImageView(this)
            iv.setImageDrawable(icon)
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            box = iv
        } else {
            val tv = TextView(this)
            tv.text = emoji
            tv.textSize = 26f
            tv.gravity = Gravity.CENTER
            val bg = GradientDrawable()
            bg.cornerRadius = dp(14).toFloat()
            bg.setColor(color)
            tv.background = bg
            box = tv
        }
        box.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
            }
        }
        box.clipToOutline = true
        col.addView(box, LinearLayout.LayoutParams(dp(56), dp(56)))

        val name = TextView(this)
        name.text = label
        name.setTextColor(Color.WHITE)
        name.textSize = 11f
        name.maxLines = 1
        name.ellipsize = TextUtils.TruncateAt.END
        name.gravity = Gravity.CENTER
        name.setPadding(dp(2), dp(4), dp(2), 0)
        col.addView(
            name,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        return col
    }

    private fun addDock(dock: LinearLayout, label: String, emoji: String, color: String, action: () -> Unit) {
        val t = tile(label, null, emoji, Color.parseColor(color))
        t.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(dp(4), 0, dp(4), 0)
        dock.addView(t, lp)
    }

    private fun addQuick(emoji: String, label: String, action: String) {
        val t = tile(label, null, emoji, Color.parseColor("#33FFFFFF"))
        t.setOnClickListener {
            setPanel(false)
            try { startActivity(Intent(action)) } catch (e: Exception) { toast("غير متاح على هذا الجهاز") }
        }
        val lp = LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(dp(6), 0, dp(6), 0)
        panel.addView(t, lp)
    }

    // ---------- التطبيقات الحقيقية ----------

    private fun loadApps() {
        val pm = packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(main, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .sortedBy { it.label.lowercase() }
        apps.clear()
        apps.addAll(list)
        adapter.notifyDataSetChanged()
    }

    private fun launchApp(a: AppEntry) {
        val i = packageManager.getLaunchIntentForPackage(a.pkg)
        if (i != null) startActivity(i) else toast("تعذّر فتح التطبيق")
    }

    private fun showAppMenu(a: AppEntry) {
        AlertDialog.Builder(this)
            .setTitle(a.label)
            .setItems(arrayOf("معلومات التطبيق", "حذف التطبيق")) { _, which ->
                try {
                    if (which == 0) {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}")))
                    } else {
                        startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}")))
                    }
                } catch (e: Exception) {
                    toast("تعذّر تنفيذ الأمر")
                }
            }
            .show()
    }

    // ---------- الملفات والمتجر والتثبيت ----------

    private fun openFiles() {
        val pm = packageManager
        val myFiles = pm.getLaunchIntentForPackage("com.sec.android.app.myfiles")
        if (myFiles != null) { startActivity(myFiles); return }
        try {
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(
                Uri.parse("content://com.android.externalstorage.documents/root/primary"),
                "vnd.android.document/root"
            )
            startActivity(i)
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_GET_CONTENT).setType("*/*"))
            } catch (e2: Exception) {
                toast("لا يوجد تطبيق ملفات")
            }
        }
    }

    private fun openStore() {
        val pm = packageManager
        for (p in arrayOf("com.android.vending", "org.fdroid.fdroid")) {
            val i = pm.getLaunchIntentForPackage(p)
            if (i != null) { startActivity(i); return }
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org")))
        } catch (e: Exception) {
            toast("لا يوجد متجر أو متصفح")
        }
    }

    private fun pickApk() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("application/vnd.android.package-archive", "application/octet-stream")
        )
        try {
            startActivityForResult(i, reqApk)
        } catch (e: Exception) {
            toast("تعذّر فتح منتقي الملفات")
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqApk && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null) installApk(uri)
        }
    }

    private fun installApk(uri: Uri) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            toast("اسمح لـ NanoOS بتثبيت التطبيقات ثم اختر الملف مرة أخرى")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(uri, "application/vnd.android.package-archive")
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {
            toast("تعذّر بدء التثبيت: ${e.message}")
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
