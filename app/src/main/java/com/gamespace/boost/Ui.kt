package com.gamespace.boost

import android.animation.ObjectAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** Helper tema gaming liquid-glass (transparan + neon). */
object Ui {
    val BG = 0xFF05070D.toInt()
    val ACCENT = 0xFF22D3EE.toInt()
    val ACCENT2 = 0xFF3B82F6.toInt()
    val PURPLE = 0xFF8B5CF6.toInt()
    val TEXT = 0xFFF1F5F9.toInt()
    val MUTED = 0xFF9AA8B8.toInt()
    val OK = 0xFF34D399.toInt()
    val WARN = 0xFFF59E0B.toInt()
    val DANGER = 0xFFEF4444.toInt()
    val TILE = 0x22FFFFFF

    fun alpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun round(c: Context, color: Int, r: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(c, r).toFloat()
    }

    fun glass(c: Context, r: Int = 20) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, intArrayOf(0x30FFFFFF, 0x0DFFFFFF)
    ).apply {
        cornerRadius = dp(c, r).toFloat()
        setStroke(dp(c, 1), 0x38FFFFFF)
    }

    fun gradient(c: Context, r: Int) = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT2, ACCENT)
    ).apply { cornerRadius = dp(c, r).toFloat() }

    fun params(c: Context, bottom: Int = 12) =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(c, bottom)) }

    fun label(c: Context, t: String, size: Float, color: Int, bold: Boolean = false, spacing: Float = 0f) =
        TextView(c).apply {
            this.text = t
            textSize = size
            setTextColor(color)
            letterSpacing = spacing
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    fun neon(tv: TextView, color: Int = ACCENT): TextView {
        tv.setShadowLayer(tv.textSize * 0.6f, 0f, 0f, color)
        return tv
    }

    fun card(c: Context) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
        background = glass(c, 20)
        layoutParams = params(c)
    }

    /** Efek tekan: mengecil sedikit lalu balik. */
    fun pressAnim(v: View) {
        v.setOnTouchListener { x, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    x.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    /** Berkedip halus (otomatis berhenti saat view dilepas). */
    fun pulse(v: View, from: Float = 1f, to: Float = 0.35f, ms: Long = 900) {
        val a = ObjectAnimator.ofFloat(v, "alpha", from, to).apply {
            duration = ms
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
        }
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) {}
            override fun onViewDetachedFromWindow(x: View) { a.cancel() }
        })
        a.start()
    }

    fun gradBtn(c: Context, t: String, size: Float = 14f, v: Int = 10, onClick: () -> Unit) =
        Button(c).apply {
            this.text = t
            textSize = size
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#04141A"))
            background = gradient(c, 14)
            stateListAnimator = null
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
            setPadding(dp(c, 16), dp(c, v), dp(c, 16), dp(c, v))
            setOnClickListener { onClick() }
            pressAnim(this)
        }

    fun ghostBtn(c: Context, t: String, size: Float = 13f, v: Int = 8, onClick: () -> Unit) =
        Button(c).apply {
            this.text = t
            textSize = size
            isAllCaps = false
            setTextColor(TEXT)
            background = glass(c, 14)
            stateListAnimator = null
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
            setPadding(dp(c, 12), dp(c, v), dp(c, 12), dp(c, v))
            setOnClickListener { onClick() }
            pressAnim(this)
        }

    fun tintSwitch(s: Switch) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        s.thumbTintList = ColorStateList(states, intArrayOf(ACCENT, 0xFFB4BEC9.toInt()))
        s.trackTintList = ColorStateList(states, intArrayOf(0x6622D3EE, 0x33FFFFFF))
    }
}
