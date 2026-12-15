package com.omari.bobo

import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class Mood { IDLE, HAPPY, SCARED, SURPRISED, DIZZY, LOVE, SLEEP }

class Particle(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    var life: Float, val kind: Int, val size: Float
) {
    val maxLife = life
}

/** منطق الشخصية والفيزياء. كل شيء بالبكسل والثواني. */
class Pet {
    var w = 0f
    var h = 0f
    var inited = false

    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f

    var held = false
    private var grabDx = 0f
    private var grabDy = 0f
    private var targetX = 0f
    private var targetY = 0f

    var squash = 1f
    private var squashVel = 0f
    var tilt = 0f
    private var tiltVel = 0f
    var ant = 0f
    private var antVel = 0f

    var eyeX = 0f
    var eyeY = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var lookT = 0f

    private var blink = 0f
    private var nextBlink = 2f
    val blinkAmount: Float
        get() = if (blink <= 0f) 0f else (1f - abs(blink - 1f)).coerceIn(0f, 1f)

    var mood = Mood.IDLE
    private var moodT = 0f
    var petting = false
    var armUp = 0f
    var time = 0f
    var dim = 0f
    var onGround = false

    private var idleT = 0f
    private var hopT = 3f
    private var heartT = 0f
    private var zzzT = 0f
    private var purrT = 0f

    val particles = ArrayList<Particle>()

    var sfx: (Sound) -> Unit = {}
    var haptic: (Int) -> Unit = {}

    val S: Float get() = min(w, h) * 0.2f
    val ground: Float get() = h * 0.8f
    private val g: Float get() = h * 2.4f
    val rx: Float get() = S / sqrt(squash)
    val ry: Float get() = S * 1.1f * squash

    fun resize(nw: Float, nh: Float) {
        if (nw <= 0f || nh <= 0f) return
        val ox = if (inited && w > 0f) x / w else 0.5f
        w = nw
        h = nh
        x = ox * w
        y = ground - ry
        vx = 0f
        vy = 0f
        inited = true
    }

    fun hit(px: Float, py: Float): Boolean {
        val a = (px - x) / (rx * 1.2f)
        val b = (py - y) / (ry * 1.2f)
        return a * a + b * b <= 1f
    }

    fun look(px: Float, py: Float) {
        lookX = px
        lookY = py
        lookT = 2.5f
        idleT = 0f
        wake()
    }

    fun wake() {
        idleT = 0f
        if (mood == Mood.SLEEP) {
            mood = Mood.SURPRISED
            moodT = 0.9f
            squashVel += 3f
            sfx(Sound.SQUEAK)
        }
    }

    fun grab(px: Float, py: Float) {
        wake()
        held = true
        grabDx = px - x
        grabDy = py - y
        targetX = px
        targetY = py
        vx = 0f
        vy = 0f
        sfx(Sound.SQUEAK)
        haptic(1)
    }

    fun dragTo(px: Float, py: Float) {
        targetX = px
        targetY = py
        idleT = 0f
    }

    fun release(v: Velocity) {
        held = false
        val maxV = h * 3f
        vx = v.x.coerceIn(-maxV, maxV)
        vy = v.y.coerceIn(-maxV, maxV)
        val speed = sqrt(vx * vx + vy * vy)
        if (speed > h * 0.8f) sfx(Sound.WHEE)
        mood = Mood.SURPRISED
        moodT = 0.8f
        haptic(0)
    }

    fun startPetting() {
        wake()
        petting = true
        mood = Mood.LOVE
        moodT = 1f
        sfx(Sound.PURR)
        haptic(1)
    }

    fun stopPetting() {
        petting = false
        mood = Mood.HAPPY
        moodT = 1.2f
    }

    fun tap(px: Float, py: Float) {
        wake()
        val rel = (py - y) / ry
        mood = Mood.HAPPY
        moodT = 1.6f
        if (rel < -0.45f) {
            // نقر على الرأس: يقفز
            hop(0f, 1.2f)
            sfx(Sound.BOING)
        } else {
            // نقر على البطن: يضحك ويتمايل
            squashVel -= 9f
            sfx(Sound.GIGGLE)
            burst(1, 3, x, y - ry * 0.6f)
        }
        haptic(0)
    }

    /** المس مكاناً فارغاً: يقفز نحوه. */
    fun callTo(px: Float) {
        idleT = 0f
        if (held || !onGround || mood == Mood.SLEEP) return
        val vyJump = -sqrt(2f * g * S * 0.9f)
        val air = 2f * (-vyJump) / g
        vy = vyJump
        vx = ((px - x) / air).coerceIn(-S * 5f, S * 5f)
        squashVel += 2.5f
        sfx(Sound.BOING)
    }

    private fun hop(dirX: Float, heightMul: Float) {
        if (!onGround) return
        vy = -sqrt(2f * g * S * 0.9f * heightMul)
        vx = dirX * S * 2.5f
        squashVel += 2.5f
    }

    private fun burst(kind: Int, n: Int, px: Float, py: Float) {
        repeat(n) {
            particles.add(
                Particle(
                    px + (Random.nextFloat() - 0.5f) * S * 0.6f, py,
                    (Random.nextFloat() - 0.5f) * S * 0.8f, -S * (0.6f + Random.nextFloat() * 0.6f),
                    1.4f, kind, S * 0.12f
                )
            )
        }
    }

    fun step(dtRaw: Float) {
        if (!inited) return
        val dt = dtRaw.coerceIn(0.001f, 0.033f)
        time += dt
        moodT -= dt
        lookT -= dt
        if (!held && !petting && mood != Mood.SLEEP && mood != Mood.IDLE && moodT <= 0f) mood = Mood.IDLE

        // رمش
        nextBlink -= dt
        if (nextBlink < 0f && blink == 0f) {
            blink = 0.0001f
            nextBlink = 2f + Random.nextFloat() * 3f
        }
        if (blink > 0f) {
            blink += dt * 9f
            if (blink >= 2f) blink = 0f
        }

        // اليدان
        val armTarget = when {
            held -> 1f
            mood == Mood.HAPPY -> 0.6f
            petting -> 0.3f
            else -> 0f
        }
        armUp += (armTarget - armUp) * min(1f, dt * 10f)

        if (held) stepHeld(dt) else stepFree(dt)

        // نابض الضغط/التمدد
        var rest = if (held) 1.12f else 1f
        rest += if (mood == Mood.SLEEP) sin(time * 1.4f) * 0.03f else sin(time * 2.2f) * 0.012f
        if (petting) rest += sin(time * 8f) * 0.03f
        if (held) rest += (-vy / 4000f).coerceIn(-0.15f, 0.15f)
        squashVel += (-260f * (squash - rest) - 14f * squashVel) * dt
        squash = (squash + squashVel * dt).coerceIn(0.55f, 1.5f)

        // الميلان والهوائي
        val tiltTarget = if (held) (vx / 3500f).coerceIn(-0.6f, 0.6f)
        else if (mood == Mood.DIZZY) sin(time * 5f) * 0.15f else 0f
        tiltVel += (-60f * (tilt - tiltTarget) - 8f * tiltVel) * dt
        tilt += tiltVel * dt
        val antTarget = (-vx / 2500f - squashVel * 0.03f).coerceIn(-0.9f, 0.9f)
        antVel += (-120f * (ant - antTarget) - 7f * antVel) * dt
        ant = (ant + antVel * dt).coerceIn(-1.2f, 1.2f)

        // العينان
        if (lookT <= 0f) {
            lookX = x + sin(time * 0.7f) * S * 2f
            lookY = y + sin(time * 0.5f) * S
        }
        val dx = lookX - x
        val dy = lookY - (y - ry * 0.2f)
        val len = max(1f, sqrt(dx * dx + dy * dy))
        val k = min(1f, len / (S * 3f))
        eyeX += (dx / len * k - eyeX) * min(1f, dt * 10f)
        eyeY += (dy / len * k - eyeY) * min(1f, dt * 10f)

        // نوم
        dim += ((if (mood == Mood.SLEEP) 0.35f else 0f) - dim) * min(1f, dt * 2f)
        if (mood == Mood.SLEEP) {
            zzzT -= dt
            if (zzzT <= 0f) {
                zzzT = 1.4f
                particles.add(Particle(x + rx * 0.6f, y - ry * 0.9f, S * 0.2f, -S * 0.4f, 2f, 2, S * 0.18f))
            }
        }

        // تدليل
        if (petting) {
            heartT -= dt
            if (heartT <= 0f) {
                heartT = 0.3f
                particles.add(
                    Particle(
                        x + (Random.nextFloat() - 0.5f) * rx, y - ry * 0.8f,
                        (Random.nextFloat() - 0.5f) * S * 0.3f, -S * 0.8f, 1.4f, 1, S * 0.14f
                    )
                )
            }
            purrT -= dt
            if (purrT <= 0f) {
                purrT = 1.3f
                sfx(Sound.PURR)
            }
        }

        // الجسيمات
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.kind == 3) p.vy *= 0.95f
            if (p.life <= 0f) it.remove()
        }
    }

    private fun stepHeld(dt: Float) {
        val tx = (targetX - grabDx).coerceIn(rx, w - rx)
        val ty = (targetY - grabDy).coerceIn(ry, h - ry)
        val nx = x + (tx - x) * min(1f, dt * 22f)
        val ny = y + (ty - y) * min(1f, dt * 22f)
        vx = (nx - x) / dt
        vy = (ny - y) / dt
        x = nx
        y = ny
        onGround = false
        val height = ground - (y + ry)
        mood = if (height > S * 2.2f) Mood.SCARED else Mood.SURPRISED
        moodT = 0.25f
    }

    private fun stepFree(dt: Float) {
        vy += g * dt
        x += vx * dt
        y += vy * dt
        if (x < rx) {
            x = rx
            vx = -vx * 0.6f
            squashVel += 1.5f
        }
        if (x > w - rx) {
            x = w - rx
            vx = -vx * 0.6f
            squashVel += 1.5f
        }
        if (y - ry < 0f) {
            y = ry
            vy = -vy * 0.5f
        }
        val bottom = y + ry
        if (bottom >= ground) {
            y = ground - ry
            if (vy > h * 0.35f) {
                val impact = vy / h
                squashVel -= min(impact * 9f, 14f)
                vy = -vy * 0.38f
                sfx(Sound.THUD)
                haptic(if (impact > 1.2f) 1 else 0)
                burst(3, 4, x, ground)
                if (impact > 1.3f) {
                    mood = Mood.DIZZY
                    moodT = 2.5f
                }
            } else {
                vy = 0f
            }
            onGround = true
            vx *= (1f - min(1f, 6f * dt))
        } else {
            onGround = false
        }

        // سلوك عفوي
        idleT += dt
        if (idleT > 20f && mood != Mood.SLEEP) {
            mood = Mood.SLEEP
            moodT = 1e9f
            sfx(Sound.YAWN)
        }
        if (mood != Mood.SLEEP && !petting) {
            hopT -= dt
            if (hopT <= 0f && onGround && abs(vx) < 30f) {
                hopT = 2.5f + Random.nextFloat() * 4f
                val dir = when {
                    x < w * 0.25f -> 1f
                    x > w * 0.75f -> -1f
                    Random.nextBoolean() -> 1f
                    else -> -1f
                }
                hop(dir, 0.8f)
            }
        }
    }
}
