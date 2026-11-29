package com.gamespace.boost

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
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

/** Bubble "GS" melayang di atas game. Tap = buka panel modern (info + tombol cepat). */
class Overlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var container: LinearLayout? = null
    private var panel: LinearLayout? = null
    private var boostBtn: Button? = null
    private var tvTemp: TextView? = null
    private var tvBat: TextView? = null
    private var tvRam: TextView? = null
    private var tvCpu: TextView? = null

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

    private fun dp(v: Int) = Ui.dp(ctx, v)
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

    /** Kotak statistik kecil: nilai besar + label kecil. */
    private fun tile(label: String): Pair<LinearLayout, TextView> {
        val v = Ui.label(ctx, "-", 14f, Ui.TEXT, true).apply { gravity = Gravity.CENTER }
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(6))
            background = Ui.round(ctx, Ui.TILE, 10)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(dp(2), 0, dp(2), 0) }
        }
        t.addView(v)
        t.addView(Ui.label(ctx, label, 9f, Ui.MUTED).apply { gravity = Gravity.CENTER })
        return t to v
    }

    private fun rowOf(a: View, b: View) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
        addView(a, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { marginEnd = dp(3) })
        addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { marginStart = dp(3) })
    }

    private fun build() {
        val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val bubble = TextView(ctx).apply {
            text = "GS"
            setTextColor(Ui.BG)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            textSize = 13f
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(Ui.ACCENT2, Ui.ACCENT)
            ).apply { shape = GradientDrawable.OVAL }
            alpha = 0.92f
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        }

        val p = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(260), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(6) }
            background = GradientDrawable().apply {
                setColor(0xF2141820.toInt())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), 0x5522D3EE)
            }
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(Ui.label(ctx, "Game Space", 14f, Ui.TEXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(Ui.label(ctx, "● LIVE", 10f, Ui.OK, true))
        p.addView(header)

        val tiles = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val (t1, v1) = tile("SUHU")
        val (t2, v2) = tile("BATERAI")
        val (t3, v3) = tile("RAM KOSONG")
        tiles.addView(t1); tiles.addView(t2); tiles.addView(t3)
        p.addView(tiles)
        tvTemp = v1; tvBat = v2; tvRam = v3

        val cpu = Ui.label(ctx, "CPU -", 11f, Ui.MUTED).apply { setPadding(dp(2), dp(8), 0, 0) }
        tvCpu = cpu
        p.addView(cpu)

        val bb = Ui.gradBtn(ctx, "", 12f, 7) {
            val on = !prefs().getBoolean("boost", true)
            prefs().edit().putBoolean("boost", on).apply()
            if (!on) Thread { Boost.restore() }.start()
            updateBoostLabel()
        }
        boostBtn = bb
        val ram = Ui.ghostBtn(ctx, "Bersihkan RAM", 12f, 7) {
            Toast.makeText(ctx, "Dibersihkan (${cleanRam()} app)", Toast.LENGTH_SHORT).show()
        }
        val open = Ui.ghostBtn(ctx, "Buka GS", 12f, 7) {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
        val close = Ui.ghostBtn(ctx, "Tutup", 12f, 7) { p.visibility = View.GONE }
        p.addView(rowOf(bb, ram))
        p.addView(rowOf(open, close))

        c.addView(bubble)
        c.addView(p)
        container = c
        panel = p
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
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        val freeGb = mi.availMem / 1073741824.0
        val last = Runtime.getRuntime().availableProcessors() - 1
        tvTemp?.text = "$temp°C"
        tvTemp?.setTextColor(if (temp >= 42.0) Ui.WARN else Ui.TEXT)
        tvBat?.text = "$level%"
        tvRam?.text = String.format("%.1f GB", freeGb)
        tvCpu?.text = "CPU0 ${freq(0)} MHz  •  CPU$last ${freq(last)} MHz"
        h.postDelayed({ refresh() }, 2000)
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
