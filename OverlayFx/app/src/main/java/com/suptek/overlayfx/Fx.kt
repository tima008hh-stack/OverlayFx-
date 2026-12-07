package com.suptek.overlayfx

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.*
import kotlin.random.Random

object Cfg {
    val EVENTS = listOf("headset" to "Наушники", "charger" to "Зарядка", "camera" to "Камера")
    val HUE = mapOf("headset" to 200f, "charger" to 130f, "camera" to 340f)
    val FX0 = mapOf("headset" to 0, "charger" to 1, "camera" to 4)
    val FX = listOf("Волны", "Ударная волна", "Неон-кольцо", "Взрыв частиц", "Свечение краёв", "Жидкая капля", "Аврора", "Глитч")
    fun sp(c: Context) = c.getSharedPreferences("fx", Context.MODE_PRIVATE)
}

class FxView(ctx: Context) : View(ctx) {
    var fx = 0; var hue = 200f; var size = 1f; var ax = .5f; var ay = .5f
    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = Random(7)
    private val pa = FloatArray(70) { rnd.nextFloat() * 6.2832f }
    private val ps = FloatArray(70) { .3f + rnd.nextFloat() }
    private var anim: ValueAnimator? = null

    fun play(ms: Long, done: () -> Unit) {
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms; interpolator = LinearInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() { override fun onAnimationEnd(a: Animator) { done() } })
            start()
        }
    }
    fun stop() { anim?.removeAllListeners(); anim?.cancel() }

    private fun col(a: Float, hh: Float = hue, s: Float = .75f, v: Float = 1f) =
        Color.HSVToColor((a.coerceIn(0f, 1f) * 255).toInt(), floatArrayOf(((hh % 360) + 360) % 360, s, v))

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cx = ax * w; val cy = ay * h
        val R = min(w, h) * .5f * size
        val e = min(1f, min(t * 6f, (1 - t) * 3f)).coerceAtLeast(0f)
        p.shader = null; p.style = Paint.Style.FILL; p.alpha = 255; p.strokeCap = Paint.Cap.ROUND
        when (fx) {
            0 -> for (k in 0..3) { // волнистые расходящиеся кольца
                val q = t * 1.6f - k * .14f
                if (q <= 0f || q >= 1f) continue
                path.reset()
                val r = R * 2.2f * q
                for (i in 0..120) {
                    val a = i / 120f * 6.2832f
                    val rr = r * (1f + .05f * sin(a * 7 + t * 25 + k))
                    val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                p.style = Paint.Style.STROKE; p.strokeWidth = (4f + 14f * (1 - q)) * d
                p.color = col((1 - q) * .9f, hue + k * 18)
                c.drawPath(path, p)
            }
            1 -> { // ударная волна-линза
                val r = max(1f, hypot(w, h) * .85f * t * size)
                p.shader = RadialGradient(cx, cy, r, intArrayOf(0, col(.05f), col(.9f * (1 - t)), 0), floatArrayOf(0f, .7f, .93f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
            }
            2 -> { // неон-кольцо
                val r = R * .5f * (1 - (1 - min(1f, t * 4)).pow(3)) + 1f
                val sg = SweepGradient(cx, cy, intArrayOf(col(0f), col(1f), col(1f, hue + 60), col(0f)), floatArrayOf(0f, .5f, .9f, 1f))
                sg.setLocalMatrix(Matrix().apply { setRotate(t * 720, cx, cy) }); p.shader = sg
                p.style = Paint.Style.STROKE
                for (i in 3 downTo 0) { p.strokeWidth = (8 + i * 12) * d; p.alpha = (e * 255 / (i * 2 + 1)).toInt(); c.drawCircle(cx, cy, r, p) }
            }
            3 -> { // взрыв частиц
                val k = 1 - (1 - t).pow(3)
                for (i in pa.indices) {
                    val dist = R * 2.2f * ps[i] * k
                    val x = cx + cos(pa[i]) * dist; val y = cy + sin(pa[i]) * dist + 300f * d * t * t * ps[i]
                    p.color = col(1 - t, hue + i * 3)
                    c.drawCircle(x, y, (6 + 8 * ps[i]) * d * (1 - t), p)
                }
            }
            4 -> { // свечение краёв экрана
                val sg = SweepGradient(w / 2, h / 2, intArrayOf(col(1f), col(1f, hue + 70), col(1f, hue + 140), col(1f)), null)
                sg.setLocalMatrix(Matrix().apply { setRotate(t * 360, w / 2, h / 2) }); p.shader = sg
                p.style = Paint.Style.STROKE
                for (i in 3 downTo 0) { p.strokeWidth = (6 + i * 22) * d * size; p.alpha = (e * 255 / (i * 2 + 1)).toInt(); c.drawRoundRect(0f, 0f, w, h, 70 * d, 70 * d, p) }
            }
            5 -> { // жидкая капля
                val base = R * .6f * sin(PI.toFloat() * t).pow(.6f)
                path.reset()
                for (i in 0..90) {
                    val a = i / 90f * 6.2832f
                    val rr = base * (1f + .14f * sin(3 * a + t * 14) + .09f * sin(5 * a - t * 10) + .05f * sin(8 * a + t * 20))
                    val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                p.shader = RadialGradient(cx, cy, base * 1.3f + 1f, col(.95f, hue + 50), col(.85f), Shader.TileMode.CLAMP)
                p.alpha = (e * 255).toInt()
                c.drawPath(path, p)
            }
            6 -> for (k in 0..3) { // аврора
                val amp = (50 + k * 25) * d; val bot = cy + h * .35f
                path.reset(); path.moveTo(0f, bot)
                var x = 0f
                while (x <= w + 20 * d) {
                    path.lineTo(x, cy + sin(x / w * (2f + k) * 3.1416f + t * 9 + k * 1.7f) * amp * e + k * 20 * d)
                    x += 16 * d
                }
                path.lineTo(w, bot); path.close()
                p.shader = LinearGradient(0f, cy - amp, 0f, bot, col(.6f * e, hue + k * 35), 0, Shader.TileMode.CLAMP)
                c.drawPath(path, p)
            }
            7 -> { // глитч
                val r = Random((t * 22).toInt() * 97)
                for (i in 0..13) {
                    val y = cy + (r.nextFloat() - .5f) * h * .6f * size
                    val bh = (4 + r.nextFloat() * 36) * d
                    val x0 = r.nextFloat() * w * .6f; val bw = w * (.2f + r.nextFloat() * .8f)
                    val dx = (r.nextFloat() - .5f) * 40 * d
                    p.color = col(.55f * e, hue + (i % 3) * 120)
                    c.drawRect(x0 + dx, y, x0 + bw + dx, y + bh, p)
                }
            }
        }
    }
}
