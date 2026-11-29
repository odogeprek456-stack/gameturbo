package com.gamespace.boost

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** Helper tema modern (dark + aksen cyan/biru). */
object Ui {
    val BG = 0xFF0E1116.toInt()
    val CARD = 0xFF171B22.toInt()
    val TILE = 0xFF1F2530.toInt()
    val ACCENT = 0xFF22D3EE.toInt()
    val ACCENT2 = 0xFF3B82F6.toInt()
    val TEXT = 0xFFE6EDF3.toInt()
    val MUTED = 0xFF8B98A5.toInt()
    val OK = 0xFF34D399.toInt()
    val WARN = 0xFFF59E0B.toInt()

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun round(c: Context, color: Int, r: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(c, r).toFloat()
    }

    fun gradient(c: Context, r: Int) = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT2, ACCENT)
    ).apply { cornerRadius = dp(c, r).toFloat() }

    fun params(c: Context, bottom: Int = 12) =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(c, bottom)) }

    fun label(c: Context, t: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(c).apply {
            this.text = t
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    fun card(c: Context) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        background = round(c, CARD, 16)
        layoutParams = params(c)
    }

    fun gradBtn(c: Context, t: String, size: Float = 14f, v: Int = 10, onClick: () -> Unit) =
        Button(c).apply {
            this.text = t
            textSize = size
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#06222B"))
            background = gradient(c, 12)
            stateListAnimator = null
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
            setPadding(dp(c, 14), dp(c, v), dp(c, 14), dp(c, v))
            setOnClickListener { onClick() }
        }

    fun ghostBtn(c: Context, t: String, size: Float = 13f, v: Int = 8, onClick: () -> Unit) =
        Button(c).apply {
            this.text = t
            textSize = size
            isAllCaps = false
            setTextColor(TEXT)
            background = round(c, 0xFF2A323D.toInt(), 12)
            stateListAnimator = null
            minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
            setPadding(dp(c, 12), dp(c, v), dp(c, 12), dp(c, v))
            setOnClickListener { onClick() }
        }

    fun tintSwitch(s: Switch) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        s.thumbTintList = ColorStateList(states, intArrayOf(ACCENT, 0xFF9AA5B1.toInt()))
        s.trackTintList = ColorStateList(states, intArrayOf(0x6622D3EE, 0x33FFFFFF))
    }
}
