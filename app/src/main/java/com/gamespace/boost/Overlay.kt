package com.gamespace.boost

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs

/** Bubble "GS" melayang di atas game. Tap = buka panel info + tombol cepat. */
class Overlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var container: LinearLayout? = null
    private var panel: LinearLayout? = null
    private var info: TextView? = null
    private var boostBtn: Button? = null

    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = 200
    }

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    private fun prefs() = ctx.getSharedPreferences("gs", 0)

    fun show() {
        h.post {
            if (container != null || !Settings.canDrawOverlays(ctx)) return@post
            build()
        }
    }

    fun hide() {
        h.post {
            container?.let { try { wm.removeView(it) } catch (_: Exception) {} }
            container = null
            panel = null
        }
    }

    private fun build() {
        val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val bubble = TextView(ctx).apply {
            text = "GS"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 13f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC1E88E5.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        }

        val p = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(240), LinearLayout.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0xEE202020.toInt())
            }
        }
        val infoView = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 11f }
        p.addView(infoView)
        val bb = smallBtn("") {
            val on = !prefs().getBoolean("boost", true)
            prefs().edit().putBoolean("boost", on).apply()
            if (!on) Thread { Boost.restore() }.start()
            updateBoostLabel()
        }
        boostBtn = bb
        val ram = smallBtn("Bersihkan RAM") {
            Toast.makeText(ctx, "Dibersihkan (${cleanRam()} app)", Toast.LENGTH_SHORT).show()
        }
        val open = smallBtn("Buka GS") {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
        val close = smallBtn("Tutup") { p.visibility = View.GONE }
        p.addView(rowOf(ram, bb))
        p.addView(rowOf(open, close))

        c.addView(bubble)
        c.addView(p)
        container = c
        panel = p
        info = infoView
        updateBoostLabel()

        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f; var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = lp.x; sy = lp.y; dx = e.rawX; dy = e.rawY; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (e.rawX - dx).toInt()
                    val my = (e.rawY - dy).toInt()
                    if (abs(mx) > 10 || abs(my) > 10) moved = true
                    if (moved) {
                        lp.x = sx + mx; lp.y = sy + my
                        container?.let { wm.updateViewLayout(it, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) togglePanel(); true }
                else -> false
            }
        }
        wm.addView(c, lp)
    }

    private fun smallBtn(label: String, onClick: () -> Unit) = Button(ctx).apply {
        text = label
        textSize = 11f
        isAllCaps = false
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(4), dp(6), dp(4), dp(6))
        setOnClickListener { onClick() }
    }

    private fun rowOf(a: View, b: View) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(a, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun updateBoostLabel() {
        boostBtn?.text = if (prefs().getBoolean("boost", true)) "Boost: ON" else "Boost: OFF"
    }

    private fun togglePanel() {
        val p = panel ?: return
        if (p.visibility == View.VISIBLE) {
            p.visibility = View.GONE
        } else {
            p.visibility = View.VISIBLE
            refresh()
        }
    }

    private fun refresh() {
        val p = panel ?: return
        if (p.visibility != View.VISIBLE) return
        info?.text = infoText()
        h.postDelayed({ refresh() }, 2000)
    }

    private fun infoText(): String {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        val free = mi.availMem / 1048576
        val total = mi.totalMem / 1048576
        val last = Runtime.getRuntime().availableProcessors() - 1
        return "Baterai: $level% | Suhu: $temp°C\n" +
            "RAM kosong: $free / $total MB\n" +
            "CPU0: ${freq(0)} MHz | CPU$last: ${freq(last)} MHz"
    }

    private fun freq(cpu: Int): String = try {
        val v = File("/sys/devices/system/cpu/cpu$cpu/cpufreq/scaling_cur_freq").readText().trim().toLong()
        (v / 1000).toString()
    } catch (e: Exception) { "-" }

    private fun cleanRam(): Int {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val keep = prefs().getStringSet("games", emptySet()) ?: emptySet()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        var n = 0
        ctx.packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != ctx.packageName && it !in keep }
            .forEach { am.killBackgroundProcesses(it); n++ }
        return n
    }
}
