package com.jinisoft.jinibasket.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 화면 연출(파티클·점수 팝업·흔들림). 좌표는 놀이 영역 0~1 비율입니다.
 */
class FxState {

    class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        var ttl: Float,
        var color: Color,
        var size: Float,
        var spin: Float
    )

    class Popup(
        var x: Float,
        var y: Float,
        var text: String,
        var life: Float,
        var ttl: Float,
        var color: Color,
        var scale: Float
    )

    val particles = ArrayList<Particle>(140)
    val popups = ArrayList<Popup>(16)

    var time = 0f
        private set

    var shakeTime = 0f
        private set
    var shakeStrength = 0f
        private set

    var feverFlash = 0f
        private set

    var basketFlash = 0f
        private set

    private val random = Random(System.nanoTime())

    fun clear() {
        particles.clear()
        popups.clear()
        shakeTime = 0f
        shakeStrength = 0f
        feverFlash = 0f
        basketFlash = 0f
    }

    fun update(dt: Float) {
        time += dt
        var i = 0
        while (i < particles.size) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 1.35f * dt
            p.vx *= 0.985f
            p.spin += dt * 3f
            i++
        }
        var j = 0
        while (j < popups.size) {
            val p = popups[j]
            p.life -= dt
            if (p.life <= 0f) {
                popups.removeAt(j)
                continue
            }
            p.y -= 0.30f * dt
            j++
        }
        if (shakeTime > 0f) shakeTime = (shakeTime - dt).coerceAtLeast(0f)
        feverFlash = (feverFlash - dt * 0.9f).coerceAtLeast(0f)
        basketFlash = (basketFlash - dt * 3.4f).coerceAtLeast(0f)
    }

    fun burst(x: Float, y: Float, color: Color, count: Int, power: Float = 1f) {
        repeat(count) {
            val angle = random.nextFloat() * 6.2832f
            val speed = (0.12f + random.nextFloat() * 0.42f) * power
            val ttl = 0.35f + random.nextFloat() * 0.55f
            particles += Particle(
                x = x,
                y = y,
                vx = cos(angle) * speed * 0.6f,
                vy = sin(angle) * speed,
                life = ttl,
                ttl = ttl,
                color = color,
                size = 0.004f + random.nextFloat() * 0.008f,
                spin = random.nextFloat() * 6.28f
            )
        }
    }

    fun popup(x: Float, y: Float, text: String, color: Color, ttl: Float = 0.9f, scale: Float = 1f) {
        popups += Popup(x = x, y = y, text = text, life = ttl, ttl = ttl, color = color, scale = scale)
    }

    fun shake(strength: Float, duration: Float = 0.38f) {
        shakeStrength = strength
        shakeTime = duration
    }

    fun flashFever() {
        feverFlash = 1f
    }

    fun flashBasket() {
        basketFlash = 1f
    }

    /** 화면 흔들림 오프셋(비율). */
    fun shakeOffset(): Pair<Float, Float> {
        if (shakeTime <= 0f) return 0f to 0f
        val decay = shakeTime / 0.38f
        val amp = shakeStrength * decay
        return (sin(time * 62f) * amp) to (cos(time * 51f) * amp * 0.8f)
    }
}
