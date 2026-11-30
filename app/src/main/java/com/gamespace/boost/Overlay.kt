package com.gamespace.boost

import android.animation.ObjectAnimator
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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

/** Bubble "GS" + panel liquid-glass. Tap bubble = buka panel (suhu, baterai, RAM, ping, sesi). */
class Overlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var container: LinearLayout? = null
    private var panel: LinearLayout? = null
    private var bubble: TextView? = null
    private var pulseAnim: ObjectAnimator? = null
    private var boostBtn: Button? = null
    private var flipped = false
    private var tickGen = 0

    private var tvTemp: TextView? = null
    private var tvBat: TextView? = null
    private var tvRam: TextView? = null
    private var tvRouter: TextView? = null
    private var tvNet: TextView? = null
    private var tvSess: TextView? = null
    private var tvCpu: TextView? = null
    private var tvLive: TextView? = null

    private val panelW get() = dp(280)
    private val panelMargin get() = dp(6)

    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = 120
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
            pulseAnim?.cancel()
            pulseAnim = null
            container?.let { try { wm.removeView(it) } catch (_: Exception) {} }
            container = null
            panel = null
            bubble = null
            flipped = false
            tickGen++
        }
    }

    private fun tile(label: String): Pair<LinearLayout, TextView> {
        val v = Ui.label(ctx, "-", 14f, Ui.TEXT, true).apply { gravity = Gravity.CENTER }
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(6))
            background = Ui.round(ctx, Ui.TILE, 12)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(dp(2), 0, dp(2), 0) }
        }
        t.addView(v)
        t.addView(Ui.label(ctx, label, 9f, Ui.MUTED).apply { gravity = Gravity.CENTER })
        return t to v
    }

    private fun tileRow(a: View, b: View, c: View) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
        addView(a); addView(b); addView(c)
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
        val c = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }

        val bub = TextView(ctx).apply {
            text = "GS"
            setTextColor(Ui.BG)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        }
        bubble = bub
        paintBubble(false)
        pulseAnim = ObjectAnimator.ofFloat(bub, "alpha", 1f, 0.7f).apply {
            duration = 1200
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }

        val p = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(panelW, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(panelMargin, 0, panelMargin, 0) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(0xEE1A2233.toInt(), 0xEE0B0F1A.toInt())
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0x6622D3EE)
            }
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(Ui.neon(Ui.label(ctx, "GAME SPACE", 13f, Ui.TEXT, true, 0.08f)).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val live = Ui.label(ctx, "● LIVE", 10f, Ui.OK, true)
        tvLive = live
        header.addView(live)
        p.addView(header)

        val (t1, v1) = tile("SUHU")
        val (t2, v2) = tile("BATERAI")
        val (t3, v3) = tile("RAM KOSONG")
        p.addView(tileRow(t1, t2, t3))
        tvTemp = v1; tvBat = v2; tvRam = v3

        val (t4, v4) = tile("ROUTER")
        val (t5, v5) = tile("INTERNET")
        val (t6, v6) = tile("SESI")
        p.addView(tileRow(t4, t5, t6))
        tvRouter = v4; tvNet = v5; tvSess = v6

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
        val close = Ui.ghostBtn(ctx, "Tutup", 12f, 7) { setPanel(false) }
        p.addView(rowOf(bb, ram))
        p.addView(rowOf(open, close))

        c.addView(bub)
        c.addView(p)
        container = c
        panel = p
        flipped = false
        updateBoostLabel()

        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f; var moved = false
        bub.setOnTouchListener { _, e ->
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
                MotionEvent.ACTION_UP -> {
                    if (!moved) setPanel(panel?.visibility != View.VISIBLE)
                    true
                }
                else -> false
            }
        }
        wm.addView(c, lp)
        tickGen++
        tick(tickGen)
    }

    private fun paintBubble(hot: Boolean) {
        val colors = if (hot) intArrayOf(Ui.DANGER, Ui.WARN) else intArrayOf(Ui.ACCENT2, Ui.ACCENT)
        bubble?.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colors)
            .apply { shape = GradientDrawable.OVAL }
    }

    /** Buka/tutup panel. Kalau bubble dekat tepi kanan, panel muncul di sisi kiri. */
    private fun setPanel(open: Boolean) {
        val c = container ?: return
        val p = panel ?: return
        val b = bubble ?: return
        if (open) {
            val screenW = ctx.resources.displayMetrics.widthPixels
            val total = panelW + panelMargin * 2
            flipped = lp.x + dp(44) + total > screenW
            if (flipped) {
                c.removeAllViews(); c.addView(p); c.addView(b)
                lp.x = (lp.x - total).coerceAtLeast(0)
            }
            p.alpha = 0f
            p.visibility = View.VISIBLE
            p.animate().alpha(1f).setDuration(160).start()
            try { wm.updateViewLayout(c, lp) } catch (_: Exception) {}
            refreshTexts()
        } else {
            p.visibility = View.GONE
            if (flipped) {
                c.removeAllViews(); c.addView(b); c.addView(p)
                lp.x += panelW + panelMargin * 2
                flipped = false
            }
            try { wm.updateViewLayout(c, lp) } catch (_: Exception) {}
        }
    }

    private fun updateBoostLabel() {
        boostBtn?.text = if (prefs().getBoolean("boost", true)) "Boost: ON" else "Boost: OFF"
    }

    private fun tick(gen: Int) {
        if (gen != tickGen || container == null) return
        paintBubble(State.throttled)
        if (panel?.visibility == View.VISIBLE) refreshTexts()
        h.postDelayed({ tick(gen) }, 2000)
    }

    private fun pingText(tv: TextView?, ms: Int) {
        tv ?: return
        tv.text = if (ms < 0) "-" else "$ms ms"
        tv.setTextColor(when {
            ms < 0 -> Ui.MUTED
            ms <= 40 -> Ui.OK
            ms <= 100 -> Ui.WARN
            else -> Ui.DANGER
        })
    }

    private fun refreshTexts() {
        val temp = State.batteryTemp(ctx)
        val level = State.batteryLevel(ctx)
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        val freeGb = mi.availMem / 1073741824.0
        val last = Runtime.getRuntime().availableProcessors() - 1
        tvTemp?.text = "$temp°C"
        tvTemp?.setTextColor(if (State.throttled) Ui.DANGER else if (temp >= 40.0) Ui.WARN else Ui.TEXT)
        tvBat?.text = "$level%"
        tvRam?.text = String.format("%.1f GB", freeGb)
        pingText(tvRouter, State.routerMs)
        pingText(tvNet, State.netMs)
        val secs = if (State.sessionStart > 0) (System.currentTimeMillis() - State.sessionStart) / 1000 else 0L
        tvSess?.text = String.format("%02d:%02d", secs / 60, secs % 60)
        tvCpu?.text = "CPU0 ${freq(0)} MHz  •  CPU$last ${freq(last)} MHz"
        if (State.throttled) {
            tvLive?.text = "● PANAS, BOOST DITURUNIN"
            tvLive?.setTextColor(Ui.DANGER)
        } else {
            tvLive?.text = "● LIVE"
            tvLive?.setTextColor(Ui.OK)
        }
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
