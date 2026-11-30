package com.gamespace.boost

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Wallpaper gaming: gradient + orb neon bergerak + grid synthwave + bintang. Bisa diganti foto. */
class GameBackground(ctx: Context) : View(ctx) {
    var bitmap: Bitmap? = null
        set(v) { field = v; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mx = Matrix()
    private var t = 0f

    private class Orb(val x: Float, val y: Float, val r: Float, val color: Int, val phase: Float)

    private val orbs = listOf(
        Orb(0.15f, 0.20f, 0.55f, Ui.ACCENT2, 0f),
        Orb(0.85f, 0.35f, 0.50f, Ui.PURPLE, 0.33f),
        Orb(0.50f, 0.85f, 0.60f, Ui.ACCENT, 0.66f)
    )

    private val stars = FloatArray(60).also {
        val r = java.util.Random(7)
        for (i in it.indices) it[i] = r.nextFloat()
    }

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 14000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val bmp = bitmap
        if (bmp != null) {
            val s = max(w / bmp.width, h / bmp.height)
            mx.reset()
            mx.postScale(s, s)
            mx.postTranslate((w - bmp.width * s) / 2f, (h - bmp.height * s) / 2f)
            paint.shader = null
            canvas.drawBitmap(bmp, mx, paint)
            canvas.drawColor(0xA0060810.toInt())
            return
        }

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(0xFF05070D.toInt(), 0xFF0B1230.toInt(), 0xFF160A2E.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)

        for (o in orbs) {
            val a = (2 * PI * (t + o.phase)).toFloat()
            val cx = (o.x + 0.07f * sin(a)) * w
            val cy = (o.y + 0.05f * cos(a)) * h
            val r = o.r * min(w, h)
            paint.shader = RadialGradient(
                cx, cy, r, Ui.alpha(o.color, 0x55), Ui.alpha(o.color, 0), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
        }
        paint.shader = null

        // bintang berkedip
        for (i in 0 until 20) {
            val sx = stars[i * 3] * w
            val sy = stars[i * 3 + 1] * h * 0.6f
            val tw = 0.5f + 0.5f * sin((2 * PI * (t * 3 + stars[i * 3 + 2])).toFloat())
            paint.color = Ui.alpha(Color.WHITE, (40 + 120 * tw).toInt())
            canvas.drawCircle(sx, sy, Ui.dp(context, 1).toFloat() * (0.6f + tw * 0.6f), paint)
        }

        // grid synthwave
        val hz = h * 0.62f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = Ui.dp(context, 1).toFloat()
        for (i in 0 until 9) {
            val f = ((i + t * 9f) % 9f) / 9f
            val y = hz + (h - hz) * f * f
            paint.color = Ui.alpha(Ui.ACCENT, (10 + 60 * f).toInt())
            canvas.drawLine(0f, y, w, y, paint)
        }
        paint.color = Ui.alpha(Ui.ACCENT2, 0x30)
        for (k in -8..8) {
            val xb = w / 2f + k * (w / 8f)
            val xh = w / 2f + k * (w / 40f)
            canvas.drawLine(xh, hz, xb, h, paint)
        }
        paint.style = Paint.Style.FILL
    }
}
