package com.gamespace.boost

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Animasi startup: cincin neon berputar + logo GS + judul muncul + loading bar. */
class SplashView(ctx: Context, private val onDone: () -> Unit) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var prog = 0f

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2600
        interpolator = LinearInterpolator()
        addUpdateListener { prog = it.animatedValue as Float; invalidate() }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(a: Animator) { onDone() }
        })
    }

    init {
        setBackgroundColor(Ui.BG)
        anim.start()
    }

    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    private fun ease(v: Float) = v.coerceIn(0f, 1f)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val base = min(w, h)
        val cx = w / 2f
        val cy = h * 0.42f
        val r = base * 0.19f

        // glow berdenyut
        val pulse = 0.5f + 0.5f * sin((prog * 2 * PI * 3).toFloat())
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, r * 2.4f, Ui.alpha(Ui.ACCENT, (50 + 60 * pulse).toInt()),
            Ui.alpha(Ui.ACCENT, 0), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 2.4f, p)
        p.shader = null

        // cincin berputar
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = base * 0.013f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        p.color = Ui.ACCENT
        canvas.drawArc(rect, prog * 720f, 100f + 140f * prog, false, p)
        val r2 = r * 0.8f
        rect.set(cx - r2, cy - r2, cx + r2, cy + r2)
        p.color = Ui.ACCENT2
        canvas.drawArc(rect, -prog * 900f, 130f, false, p)
        val r3 = r * 1.18f
        rect.set(cx - r3, cy - r3, cx + r3, cy + r3)
        p.color = Ui.alpha(Ui.PURPLE, 160)
        canvas.drawArc(rect, prog * 360f + 90f, 60f, false, p)

        // logo GS
        p.style = Paint.Style.FILL
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = r * 0.85f
        p.color = Ui.alpha(Color.WHITE, (255 * ease(prog * 3)).toInt())
        p.setShadowLayer(r * 0.3f, 0f, 0f, Ui.ACCENT)
        canvas.drawText("GS", cx, cy + r * 0.3f, p)
        p.clearShadowLayer()

        // judul
        val a = ease((prog - 0.25f) * 3f)
        p.textSize = base * 0.055f
        p.letterSpacing = 0.3f
        p.color = Ui.alpha(Ui.TEXT, (255 * a).toInt())
        canvas.drawText("GAME SPACE", cx, cy + r * 2.1f + (1f - a) * Ui.dp(context, 14), p)
        val a2 = ease((prog - 0.4f) * 3f)
        p.textSize = base * 0.028f
        p.letterSpacing = 0.25f
        p.color = Ui.alpha(Ui.ACCENT, (200 * a2).toInt())
        canvas.drawText("LEVEL UP YOUR GAME", cx, cy + r * 2.1f + base * 0.07f, p)
        p.letterSpacing = 0f

        // loading bar
        val bw = w * 0.5f
        val bl = (w - bw) / 2f
        val by = h * 0.82f
        val bh = Ui.dp(context, 4).toFloat()
        p.color = Ui.alpha(Color.WHITE, 40)
        canvas.drawRoundRect(bl, by, bl + bw, by + bh, bh, bh, p)
        p.shader = LinearGradient(bl, 0f, bl + bw, 0f, Ui.ACCENT2, Ui.ACCENT, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(bl, by, bl + bw * prog, by + bh, bh, bh, p)
        p.shader = null
    }
}
