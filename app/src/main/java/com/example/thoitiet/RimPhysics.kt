package com.example.thoitiet

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Nuoc, tuyet, mua da va hoi am tren cac the kinh cua [RimView]. Kotlin thuan de thu duoc bang JVM.
 * Do dai tinh bang dp, thoi gian bang giay, khoi luong nuoc la lap phuong ban kinh giot.
 * Hat dang bay dung toa do trang; thu bam tren the dung toa do trong the nen di theo khi the doi cho.
 */
internal class RimPhysics(seed: Int = 1) {
    /**
     * Cac muc nhe, vua, manh chinh o day. Tham so la suc mua, tuyet, nom 0..1;
     * luong mua va tuyet tinh cho the rong 360dp, moi giay.
     */
    object Level {
        /** So hat mua dap mep tren. */
        fun hits(rain: Float) = if (rain <= 0) 0f else 1.5f + 58 * rain.pow(1.7f)
        /** Luong nuoc don ve mep duoi; [HOLD] la mot giot roi. */
        fun inflow(rain: Float) = if (rain <= 0) 0f else 5 + 290 * rain.pow(1.6f)
        /** Vua tanh: nuoc con lai thua dan theo so giay da qua. */
        fun leftover(age: Float) = 3 + 42 * exp(-age / 45)
        /** Lop tuyet day nhat (dp). Khe giua hai the la 12dp nen khong nen hon 13. */
        fun depth(snow: Float) = if (snow <= 0) 0f else 1 + 11.5f * snow.pow(1.25f)
        fun flakes(snow: Float) = if (snow <= 0) 0f else 1.5f + 14 * snow
        fun stones(hail: Boolean) = if (hail) 5f else 0f
        /** So hat suong tren moi dp vien the. */
        fun dew(damp: Float) = if (damp <= 0) 0f else 0.03f + 0.09f * damp
        /** Bang nhu chi co khi quanh 0 do. */
        fun icicles(frost: Float) = ((frost - 0.8f) / 0.2f).coerceIn(0f, 1f)
    }

    class Card(val seed: Int) {
        var x = 0f; var y = 0f; var w = 0f; var h = 0f
        /** Ban kinh goc that, the thap thi nho hon [RADIUS]. */
        var r = 1f
        var seen = false
        var topSeen = false
        internal var primed = false

        /** Giot bam vien: [beadAt] la quang duong tren vien theo chieu kim dong ho, tu dau trai cua mep tren. */
        val beadAt = FloatArray(BEADS)
        val beadMass = FloatArray(BEADS)
        internal val beadSpeed = FloatArray(BEADS)
        internal val beadHold = FloatArray(BEADS)
        var beads = 0; internal set

        /** Do day tuyet o tung cot rong [COLUMN]. */
        var snow = NONE; internal set
        internal var drift = NONE
        internal var slideIn = 0f

        var dewX = NONE; internal set
        var dewY = NONE; internal set
        var dewR = NONE; internal set
        var dews = 0; internal set

        /** Giot nom dang chay, moi giot mot vet gom [TRAIL] diem. */
        var runR = NONE; internal set
        var runX = NONE; internal set
        var runY = NONE; internal set
        internal var runSpeed = NONE
        internal var runTurn = NONE
        /** Do ro cua vet, mo dan sau khi giot da dung. */
        var runFade = NONE; internal set
        var trailX = NONE; internal set
        var trailY = NONE; internal set
        val trails = IntArray(RUNS)

        internal val flat get() = w - 2 * r
        internal val side get() = h - 2 * r
        internal val bend get() = r * PI.toFloat() / 2
        val around get() = 2 * (flat + side) + 4 * bend

        /** Goc bo lam mep tren (va mep duoi) lui vao bao nhieu tai [at]. */
        fun edge(at: Float): Float {
            val inside = if (at < r) r - at else if (at > w - r) at - (w - r) else return 0f
            return r - sqrt(maxOf(0f, r * r - inside * inside))
        }

        fun snowAt(at: Float) = if (snow.isEmpty()) 0f else snow[(at / COLUMN).toInt().coerceIn(0, snow.size - 1)]

        fun topAt(at: Float): Float {
            val x = at.coerceIn(0f, w)
            return when {
                x < r -> around - r * asin((r - x) / r)
                x > w - r -> flat + r * asin(((x - (w - r)) / r).coerceAtMost(1f))
                else -> x - r
            }
        }

        fun bottomAt(at: Float): Float {
            val x = at.coerceIn(0f, w)
            val start = flat + 2 * bend + side
            return when {
                x > w - r -> start - r * asin(((x - (w - r)) / r).coerceAtMost(1f))
                x < r -> start + flat + r * asin((r - x) / r)
                else -> start + (w - r - x)
            }
        }
    }

    enum class Kind { RAIN, SPLASH, DROP, HAIL, FLAKE, CLUMP, MELT }

    private val random = Random(seed)
    val cards = ArrayList<Card>()

    val kind = Array(PARTICLES) { Kind.RAIN }
    val x = FloatArray(PARTICLES)
    val y = FloatArray(PARTICLES)
    val vx = FloatArray(PARTICLES)
    val vy = FloatArray(PARTICLES)
    val size = FloatArray(PARTICLES)
    val age = FloatArray(PARTICLES)
    val life = FloatArray(PARTICLES)
    private val hits = IntArray(PARTICLES)
    var count = 0; private set

    /** Ket qua cua [place]: diem tren vien va huong di theo vien (chieu kim dong ho). */
    var atX = 0f; private set
    var atY = 0f; private set
    var alongX = 0f; private set
    var alongY = 0f; private set

    /** Nghieng may -1..1, duong la ben phai thap hon. */
    var tilt = 0f
    /** Anh phan chieu troi theo do nghieng nhu co quan tinh, kem dao dong cham. */
    var sway = 0f; private set
    private var swaySpeed = 0f

    var time = 0.0; private set
    private var left = 0f
    private var wetAge = 0f
    private var gravityX = 0f
    private var gravityY = 1f
    private var wind = 0f

    var sky: Sky? = null
        set(value) {
            val old = field
            field = value
            if (old?.wet != value?.wet) wetAge = 0f
            // Gio hay anh sang doi thi giu nguyen nuoc va tuyet dang co
            if (old == null || value == null || old.rain != value.rain || old.wet != value.wet || old.snow != value.snow ||
                old.hail != value.hail || old.damp != value.damp
            ) {
                cards.forEach { it.primed = false }
                count = 0
            }
        }

    /** Kich thuoc va cho dung moi cua the; giot o nua phai va nua duoi bam theo mep cua minh. */
    fun move(card: Card, x: Float, y: Float, w: Float, h: Float) {
        card.x = x
        card.y = y
        if (w == card.w && h == card.h) return
        val dw = w - card.w
        val dh = h - card.h
        val oldW = card.w
        val oldH = card.h
        val fresh = oldW <= 0 || oldH <= 0
        val spot = if (fresh) 0 else card.beads
        for (i in 0 until spot) {
            place(card, card.beadAt[i])
            moved[2 * i] = atX
            moved[2 * i + 1] = atY
        }
        card.w = w
        card.h = h
        card.r = minOf(RADIUS, w / 2, h / 2).coerceAtLeast(0.5f)
        if (fresh) return
        for (i in 0 until spot) {
            val bx = moved[2 * i]
            val by = moved[2 * i + 1]
            val nx = if (bx > oldW / 2) bx + dw else bx
            card.beadAt[i] = when {
                by > oldH - RADIUS -> card.bottomAt(nx)
                by < RADIUS -> card.topAt(nx)
                bx > oldW / 2 -> card.flat + card.bend + (by - card.r).coerceIn(0f, card.side)
                else -> card.around - card.bend - (by - card.r).coerceIn(0f, card.side)
            }
        }
        for (i in 0 until card.dews) {
            if (card.dewX[i] > oldW / 2) card.dewX[i] += dw
            if (card.dewY[i] > oldH / 2) card.dewY[i] += dh
        }
        if (card.runR.isNotEmpty()) for (i in 0 until RUNS) {
            card.runR[i] = 0f
            card.runFade[i] = 0f
        }
        if (dw != 0f && card.snow.isNotEmpty()) pile(card)
    }

    private val moved = FloatArray(2 * BEADS)

    /** Tra ve so buoc da tinh. Khoang nghi dai (doi tab, tat man hinh) bi cat bot, khong tinh bu. */
    fun advance(seconds: Float): Int {
        if (!(seconds > 0)) return 0
        left += minOf(seconds, MAX_GAP)
        var steps = 0
        while (left >= STEP) {
            left -= STEP
            step(STEP)
            steps++
        }
        return steps
    }

    /** Dat san nuoc, tuyet, hoi am hop voi troi luc nay de vua mo man hinh da thay. */
    fun prime(card: Card) {
        if (card.primed || card.w <= 0 || card.h <= 0) return
        card.primed = true
        card.beads = 0
        card.dews = 0
        card.runR.fill(0f)
        card.runFade.fill(0f)
        val sky = sky ?: return
        val water = if (sky.rain > 0) sky.rain else if (sky.wet) 0.45f else 0f
        if (water > 0) repeat((card.w / 360 * (6 + 26 * water)).toInt()) {
            val big = random.nextFloat()
            pour(card, card.bottomAt(random.nextFloat() * card.w), HOLD * (0.03f + 0.75f * big * big * (0.3f + 0.7f * water)))
        }
        if (sky.snow > 0) pile(card) else card.snow = NONE
        if (sky.damp > 0) {
            if (card.dewX.isEmpty()) {
                card.dewX = FloatArray(DEWS)
                card.dewY = FloatArray(DEWS)
                card.dewR = FloatArray(DEWS)
                card.runR = FloatArray(RUNS)
                card.runX = FloatArray(RUNS)
                card.runY = FloatArray(RUNS)
                card.runSpeed = FloatArray(RUNS)
                card.runTurn = FloatArray(RUNS)
                card.runFade = FloatArray(RUNS)
                card.trailX = FloatArray(RUNS * TRAIL)
                card.trailY = FloatArray(RUNS * TRAIL)
            }
            card.dews = (card.around * Level.dew(sky.damp)).toInt().coerceAtMost(DEWS)
            for (i in 0 until card.dews) {
                condense(card, i)
                card.dewR[i] = 0.4f + (DEW_FULL - 0.5f) * random.nextFloat().pow(1.6f)
            }
        }
    }

    private fun pile(card: Card) {
        val columns = (card.w / COLUMN).toInt().coerceAtLeast(1)
        if (card.snow.size != columns) {
            card.snow = FloatArray(columns)
            card.drift = FloatArray(columns) {
                // Mat tuyet nhap nho: hai lop nhieu rong hep khac nhau
                0.74f + 0.18f * smooth(card.seed, it / 9f) + 0.08f * smooth(card.seed + 50, it / 3f)
            }
        }
        val depth = Level.depth(sky?.snow ?: 0f)
        for (i in 0 until columns) card.snow[i] = depth * card.drift[i] * 0.9f
        // Vai luot de cho thua o goc truot het ra ngoai
        repeat(12) { settle(card, depth) }
        card.slideIn = 4 + 9 * random.nextFloat()
    }

    private fun smooth(seed: Int, at: Float): Float {
        val cell = at.toInt()
        val part = at - cell
        val ease = part * part * (3 - 2 * part)
        return Sky.noise(seed + cell, 7) * (1 - ease) + Sky.noise(seed + cell + 1, 7) * ease
    }

    private fun step(dt: Float) {
        val sky = sky ?: return
        time += dt
        wetAge += dt
        val gust = (0.6 * sin(time * 0.9) + 0.4 * sin(time * 2.3 + 1)).toFloat()
        // Trong SkyShader gio thoi sang trai
        wind = -sky.wind.coerceAtMost(110) * 2.6f * (1 + (0.25f + 0.25f * sky.gale) * gust)
        gravityX = (tilt * 0.95f + wind * 0.0009f).coerceIn(-0.95f, 0.95f)
        gravityY = sqrt(1 - gravityX * gravityX)
        val drift = (0.6 * sin(time * 0.31) + 0.4 * sin(time * 0.73 + 2)).toFloat() * 0.25f
        swaySpeed += ((tilt + drift - sway) * 16 - swaySpeed * 5) * dt
        sway += swaySpeed * dt

        var tops = 0
        for (i in cards.indices) if (cards[i].seen && cards[i].topSeen) tops++
        // Nhieu the cung hien thi chia nhau so hat
        val share = minOf(1f, 3.5f / maxOf(1, tops))
        for (i in cards.indices) {
            val card = cards[i]
            if (!card.seen || card.w <= 0) continue
            prime(card)
            feed(card, sky, share, dt)
            flow(card, sky, dt)
            if (card.snow.isNotEmpty()) snowfall(card, sky, dt)
            if (card.dews > 0) sweat(card, sky, dt)
        }
        fly(dt)
    }

    private fun times(rate: Float): Int {
        val whole = rate.toInt()
        return whole + if (random.nextFloat() < rate - whole) 1 else 0
    }

    private fun feed(card: Card, sky: Sky, share: Float, dt: Float) {
        val width = card.w / 360 * dt
        if (card.topSeen) {
            repeat(times(Level.hits(sky.rain) * width * share)) { above(card, Kind.RAIN, 540 + 160 * random.nextFloat(), 0.5f + 0.5f * sky.rain, 1f) }
            repeat(times(Level.flakes(sky.snow) * width * share)) {
                val near = random.nextFloat()
                above(card, Kind.FLAKE, 26 + 26 * near, 0.9f + 1.1f * near * (0.5f + 0.5f * sky.snow), 0.35f)
            }
            repeat(times(Level.stones(sky.hail) * width * share)) { above(card, Kind.HAIL, 400f, 1.5f + 1.3f * random.nextFloat(), 0.6f) }
            // Bong tuyet cham thang vao mat kinh gan mep roi tan
            if (random.nextFloat() < sky.snow * 1.6f * width) {
                val at = random.nextFloat() * card.w
                val i = spawn(Kind.MELT, card.x + at, card.y + card.edge(at) + 3 + 9 * random.nextFloat(), 0f, 0f, 1 + random.nextFloat(), 3.5f)
                if (i >= 0) vx[i] = 0f
            }
        }
        val water = if (sky.rain > 0) Level.inflow(sky.rain) else if (sky.wet) Level.leftover(wetAge) else 0f
        repeat(times(water * width / 3)) { pour(card, card.bottomAt(random.nextFloat() * card.w), 1 + 4 * random.nextFloat()) }
    }

    /** Tha mot hat o tren the sao cho roi trung mep tren; hat truot ra ngoai goc thi het ngay, khong roi qua cho co chu. */
    private fun above(card: Card, kind: Kind, speed: Float, size: Float, carried: Float) {
        val side = wind * carried
        val target = card.x + random.nextFloat() * card.w
        spawn(kind, target - side * ABOVE / speed, card.y - ABOVE, side, speed, size, if (kind == Kind.HAIL) 5f else (ABOVE + RADIUS + 4) / speed)
    }

    /** Tra ve cho cua hat, -1 neu da day. */
    fun spawn(kind: Kind, x: Float, y: Float, vx: Float, vy: Float, size: Float, life: Float): Int {
        if (count >= PARTICLES) return -1
        val i = count++
        this.kind[i] = kind
        this.x[i] = x
        this.y[i] = y
        this.vx[i] = vx
        this.vy[i] = vy
        this.size[i] = size
        this.life[i] = life
        age[i] = 0f
        hits[i] = 0
        return i
    }

    private fun remove(i: Int) {
        val last = --count
        if (i == last) return
        kind[i] = kind[last]
        x[i] = x[last]
        y[i] = y[last]
        vx[i] = vx[last]
        vy[i] = vy[last]
        size[i] = size[last]
        life[i] = life[last]
        age[i] = age[last]
        hits[i] = hits[last]
    }

    private fun fly(dt: Float) {
        for (i in count - 1 downTo 0) {
            age[i] += dt
            if (age[i] > life[i]) {
                remove(i)
                continue
            }
            when (kind[i]) {
                Kind.MELT -> continue
                Kind.RAIN -> Unit
                Kind.SPLASH -> {
                    vy[i] += GRAVITY * gravityY * dt
                    vx[i] += (GRAVITY * gravityX + (wind - vx[i]) * 0.8f) * dt
                }
                Kind.FLAKE -> vx[i] = wind * 0.35f + tilt * 12 + 13 * sin(age[i] * 2.4f + size[i] * 40)
                else -> {
                    val pull = if (kind[i] == Kind.CLUMP) 0.6f else 1f
                    // Suc can khong khi giu toc do khong vuot muc toi han
                    vy[i] = minOf(vy[i] + GRAVITY * pull * gravityY * dt, FASTEST)
                    vx[i] = (vx[i] + GRAVITY * pull * gravityX * dt).coerceIn(-FASTEST, FASTEST)
                }
            }
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            // Mang tuyet truot sat canh ben nen khong tinh va cham, khong thi no mac ngay o the cua minh
            if (kind[i] != Kind.CLUMP) land(i, dt)
        }
    }

    private fun land(i: Int, dt: Float) {
        for (c in cards.indices) {
            val card = cards[c]
            if (!card.seen) continue
            val at = x[i] - card.x
            if (at < 0 || at > card.w) continue
            val top = card.y + card.edge(at) - card.snowAt(at)
            val deep = y[i] - top
            if (deep < 0 || deep > maxOf(0f, vy[i]) * dt + 3) continue
            if (hit(i, card, at, top, dt)) remove(i)
            return
        }
    }

    /** Hat [i] cham mep tren. Tra ve true neu hat het. */
    private fun hit(i: Int, card: Card, at: Float, top: Float, dt: Float): Boolean {
        when (kind[i]) {
            Kind.RAIN -> {
                val power = size[i]
                splash(x[i], top, power, (1 + 3.4f * power * random.nextFloat()).toInt() + 1)
                pour(card, card.topAt(at), 0.5f + power * random.nextFloat())
            }
            Kind.DROP -> {
                splash(x[i], top, 0.45f + size[i] * 0.16f, 3 + size[i].toInt())
                pour(card, card.topAt(at), size[i] * size[i] * size[i])
            }
            Kind.SPLASH -> {
                if (hits[i] > 0 || vy[i] < 45) return true
                hits[i]++
                y[i] = top
                vy[i] *= -0.35f
                vx[i] *= 0.6f
                return false
            }
            Kind.FLAKE -> drop(card, at, size[i] * size[i] * 2.4f)
            Kind.HAIL -> {
                bounce(i, card, at, top, dt)
                return false
            }
            else -> Unit
        }
        return true
    }

    private fun bounce(i: Int, card: Card, at: Float, top: Float, dt: Float) {
        val nx = if (at < card.r) (at - card.r) / card.r else if (at > card.w - card.r) (at - card.w + card.r) / card.r else 0f
        val ny = -sqrt(maxOf(0.02f, 1 - nx * nx))
        y[i] = top
        val into = vx[i] * nx + vy[i] * ny
        if (into >= 0) return
        val give = if (-into < 35) 0f else BOUNCE * (0.75f + 0.25f * random.nextFloat())
        vx[i] -= (1 + give) * into * nx
        vy[i] -= (1 + give) * into * ny
        if (give > 0) {
            // Vien da khong tron nen moi lan nay lech mot chut, lay tu suc dap chu khong them nang luong dang ke
            vx[i] += (random.nextFloat() - 0.5f) * -into * 0.25f
            if (hits[i]++ == 0) splash(x[i], top, 0.4f, 2)
        } else {
            vx[i] *= 1 - 0.9f * dt
        }
    }

    private fun splash(px: Float, py: Float, power: Float, pieces: Int) = repeat(pieces) {
        val up = (45 + 95 * random.nextFloat()) * (0.45f + 0.65f * power)
        val out = (random.nextFloat() - 0.5f) * (90 + 110 * power) + wind * 0.25f
        spawn(Kind.SPLASH, px, py - 0.5f, out, -up, 0.4f + (0.3f + 0.4f * power) * random.nextFloat(), 0.7f)
    }

    /** Do nuoc vao vien tai [at]: nhap vao giot gan do, khong co thi thanh giot moi. */
    fun pour(card: Card, at: Float, mass: Float) {
        val s = wrap(card, at)
        var near = -1
        var gap = Float.MAX_VALUE
        for (i in 0 until card.beads) {
            val d = abs(card.beadAt[i] - s)
            if (d < gap) {
                gap = d
                near = i
            }
        }
        if (near >= 0 && (card.beads >= BEADS || gap < cbrt(card.beadMass[near]) + cbrt(mass))) {
            val sum = card.beadMass[near] + mass
            // O day cho thi giot nhan nuoc dung yen, khong nhay toi cho xa
            if (gap < 12) card.beadAt[near] += (s - card.beadAt[near]) * mass / sum
            card.beadMass[near] = sum
            return
        }
        val i = card.beads++
        card.beadAt[i] = s
        card.beadMass[i] = mass
        card.beadSpeed[i] = 0f
        card.beadHold[i] = 0.65f + 0.5f * random.nextFloat()
    }

    private fun wrap(card: Card, at: Float): Float {
        val around = card.around
        val s = at % around
        return if (s < 0) s + around else s
    }

    private fun dry(card: Card, i: Int) {
        val last = --card.beads
        card.beadAt[i] = card.beadAt[last]
        card.beadMass[i] = card.beadMass[last]
        card.beadSpeed[i] = card.beadSpeed[last]
        card.beadHold[i] = card.beadHold[last]
    }

    private fun flow(card: Card, sky: Sky, dt: Float) {
        for (i in card.beads - 1 downTo 0) {
            place(card, card.beadAt[i])
            // Luc doc vien keo giot chay, luc vuong goc voi vien keo giot dut ra
            var along = alongX * gravityX + alongY * gravityY
            val off = alongY * gravityX - alongX * gravityY
            // Nuoc tren mat phang day nhau dat ra hai dau
            if (alongX > 0.9f) along += if (card.beadAt[i] > card.flat / 2) 0.6f else -0.6f
            val r = cbrt(card.beadMass[i])
            var v = card.beadSpeed[i]
            if (abs(along) * r * r > STICK) v += (GRAVITY * along - v * 13 / r.coerceAtLeast(1f)) * dt
            else v = if (abs(v) < 4) 0f else v * (1 - 8 * dt)
            card.beadSpeed[i] = v
            card.beadAt[i] = wrap(card, card.beadAt[i] + v * dt)
            if (off > 0.35f && card.beadMass[i] * off > HOLD * card.beadHold[i] * (1 - 0.35f * sky.gale)) {
                fallOff(card, i, v)
                continue
            }
            card.beadMass[i] -= 0.06f * dt
            if (card.beadMass[i] < 0.03f) dry(card, i)
        }
        var i = 0
        while (i < card.beads) {
            var k = card.beads - 1
            while (k > i) {
                val gap = abs(card.beadAt[i] - card.beadAt[k])
                // Loai cap o xa truoc, khoi khai can bac ba cho moi cap
                if (gap < 8 && gap < (cbrt(card.beadMass[i]) + cbrt(card.beadMass[k])) * 0.8f) {
                    val a = card.beadMass[i]
                    val b = card.beadMass[k]
                    card.beadAt[i] = (card.beadAt[i] * a + card.beadAt[k] * b) / (a + b)
                    card.beadSpeed[i] = (card.beadSpeed[i] * a + card.beadSpeed[k] * b) / (a + b)
                    card.beadMass[i] = a + b
                    dry(card, k)
                }
                k--
            }
            i++
        }
    }

    /** Giot qua nang: phan lon roi xuong, mot it nuoc con bam lai. */
    private fun fallOff(card: Card, i: Int, speed: Float) {
        // Nuoc don ve mot cho qua nhieu thi cung chi dut tung giot
        val mass = minOf(card.beadMass[i] * 0.88f, HOLD * 1.3f)
        val px = card.x + atX
        val py = card.y + atY
        spawn(Kind.DROP, px, py + 2, alongX * speed * 0.5f, 12f, cbrt(mass), 1.6f)
        if (random.nextFloat() < 0.4f) spawn(Kind.DROP, px, py, alongX * speed * 0.4f, 0f, 0.9f, 1.6f)
        card.beadMass[i] -= mass
        card.beadSpeed[i] = 0f
        card.beadHold[i] = 0.65f + 0.5f * random.nextFloat()
    }

    /** Diem tren vien cach goc [at], ghi vao [atX], [atY], [alongX], [alongY]. */
    fun place(card: Card, at: Float) {
        val r = card.r
        val flat = card.flat
        val side = card.side
        val bend = card.bend
        var s = wrap(card, at)
        if (s < flat) return put(r + s, 0f, 1f, 0f)
        s -= flat
        if (s < bend) return sin(s / r).let { a -> cos(s / r).let { b -> put(card.w - r + r * a, r - r * b, b, a) } }
        s -= bend
        if (s < side) return put(card.w, r + s, 0f, 1f)
        s -= side
        if (s < bend) return sin(s / r).let { a -> cos(s / r).let { b -> put(card.w - r + r * b, card.h - r + r * a, -a, b) } }
        s -= bend
        if (s < flat) return put(card.w - r - s, card.h, -1f, 0f)
        s -= flat
        if (s < bend) return sin(s / r).let { a -> cos(s / r).let { b -> put(r - r * a, card.h - r + r * b, -b, -a) } }
        s -= bend
        if (s < side) return put(0f, card.h - r - s, 0f, -1f)
        s -= side
        val a = sin(s / r)
        val b = cos(s / r)
        put(r - r * b, r - r * a, a, -b)
    }

    private fun put(px: Float, py: Float, tx: Float, ty: Float) {
        atX = px
        atY = py
        alongX = tx
        alongY = ty
    }

    /** Bong tuyet dap xuong cot tai [at]. */
    private fun drop(card: Card, at: Float, volume: Float) {
        if (card.snow.isEmpty()) return
        val middle = (at / COLUMN).toInt()
        val depth = Level.depth(sky?.snow ?: 0f)
        for (k in -2..2) {
            val i = middle + k
            if (i !in card.snow.indices) continue
            card.snow[i] = minOf(depth * card.drift[i], card.snow[i] + volume / COLUMN * (0.3f - 0.1f * abs(k)))
        }
    }

    private fun snowfall(card: Card, sky: Sky, dt: Float) {
        settle(card, Level.depth(sky.snow))
        card.slideIn -= dt * (0.5f + sky.snow)
        if (card.slideIn < 0) {
            card.slideIn = 5 + 9 * random.nextFloat()
            slide(card, sky)
        }
    }

    /**
     * Tuyet khong dung vung tren suon doc hon goc nghi: quet tu hai dau vao, cho nao cao qua thi truot ra phia dau.
     * May nghieng thi suon ben thap kem vung hon.
     */
    private fun settle(card: Card, depth: Float) {
        val snow = card.snow
        val last = snow.size - 1
        val lean = gravityX.coerceIn(-1f, 1f) * 0.7f
        var outer = -card.r
        for (i in 0..last) outer = rest(card, i, i - 1, outer + REPOSE * (1 + lean) * COLUMN, depth)
        outer = -card.r
        for (i in last downTo 0) outer = rest(card, i, i + 1, outer + REPOSE * (1 - lean) * COLUMN, depth)
    }

    private fun rest(card: Card, i: Int, next: Int, most: Float, depth: Float): Float {
        val edge = card.edge((i + 0.5f) * COLUMN)
        val allowed = minOf(maxOf(0f, most + edge), depth * card.drift[i])
        val spare = card.snow[i] - allowed
        if (spare > 0) {
            card.snow[i] = allowed
            if (next in card.snow.indices) card.snow[next] = minOf(card.snow[next] + spare * 0.5f, depth * card.drift[next])
        }
        return card.snow[i] - edge
    }

    /** Mot mang tuyet o dau thap hon tuot khoi goc the. */
    private fun slide(card: Card, sky: Sky) {
        if (!card.topSeen || sky.snow < 0.15f) return
        val right = random.nextFloat() - 0.5f + gravityX * 2 > 0
        val columns = ((24 + 34 * random.nextFloat()) / COLUMN).toInt().coerceAtMost(card.snow.size / 2)
        var volume = 0f
        for (k in 0 until columns) {
            val i = if (right) card.snow.size - 1 - k else k
            val gone = card.snow[i] * 0.8f * (1 - (k / columns.toFloat()).pow(3))
            card.snow[i] -= gone
            volume += gone * COLUMN
        }
        val pieces = (3 + volume / 45).toInt().coerceAtMost(9)
        val each = sqrt(volume / pieces / PI.toFloat()).coerceIn(0.8f, 4f)
        repeat(pieces) {
            val inside = 14 * random.nextFloat()
            val out = 14 + 50 * random.nextFloat()
            spawn(
                Kind.CLUMP, if (right) card.x + card.w - inside else card.x + inside, card.y + card.edge(inside) - 2,
                if (right) out else -out, -20 * random.nextFloat(), each * (0.6f + 0.7f * random.nextFloat()), 0.9f + 0.4f * random.nextFloat(),
            )
        }
    }

    /** Hat suong moi, cang gan vien va goc cang day. */
    private fun condense(card: Card, i: Int) {
        val s = if (random.nextFloat() < 0.35f) {
            val corner = random.nextInt(4)
            val start = card.flat + (if (corner > 0) card.bend + card.side else 0f) + (if (corner > 1) card.bend + card.flat else 0f) +
                (if (corner > 2) card.bend + card.side else 0f)
            start + card.bend * (random.nextFloat() * 1.6f - 0.3f)
        } else random.nextFloat() * card.around
        place(card, s)
        val inward = minOf(1.2f - 5.5f * ln(1 - 0.97f * random.nextFloat()), 19f)
        card.dewX[i] = (atX - alongY * inward).coerceIn(0.5f, maxOf(0.5f, card.w - 0.5f))
        card.dewY[i] = (atY + alongX * inward).coerceIn(0.5f, maxOf(0.5f, card.h - 0.5f))
        card.dewR[i] = 0.25f
    }

    private fun sweat(card: Card, sky: Sky, dt: Float) {
        for (i in 0 until card.dews) {
            if (card.dewR[i] < DEW_FULL) {
                card.dewR[i] += (0.02f + 0.05f * sky.damp) * (0.3f + 1.2f * random.nextFloat()) * dt
            } else if (random.nextFloat() < 0.25f * dt) {
                val slot = (0 until RUNS).firstSlot { card.runFade[it] <= 0 }
                if (slot >= 0) {
                    card.runR[slot] = card.dewR[i]
                    card.runX[slot] = card.dewX[i]
                    card.runY[slot] = card.dewY[i]
                    card.runSpeed[slot] = 0f
                    card.runTurn[slot] = 0f
                    card.runFade[slot] = 1f
                    card.trails[slot] = 0
                    condense(card, i)
                }
            }
        }
        for (k in 0 until RUNS) {
            if (card.runFade[k] <= 0) continue
            if (card.runR[k] > 0) run(card, k, dt) else card.runFade[k] -= dt / 2.5f
        }
    }

    private inline fun IntRange.firstSlot(free: (Int) -> Boolean): Int {
        for (i in first..last) if (free(i)) return i
        return -1
    }

    /** Giot nom chay giat cuc, uon eo, nuot cac hat tren duong di va de lai vet. */
    private fun run(card: Card, k: Int, dt: Float) {
        val r = card.runR[k]
        val pace = Sky.noise(card.seed + k, (card.runY[k] / 7).toInt())
        val speed = (6 + 64 * pace * pace) * (r / DEW_FULL).pow(2) * gravityY
        card.runSpeed[k] += (speed - card.runSpeed[k]) * 6 * dt
        card.runTurn[k] += ((random.nextFloat() - 0.5f) * 420 - card.runTurn[k] * 3) * dt
        val dy = card.runSpeed[k] * dt
        // Di ngang theo quang duong da roi, dung lai thi khong truot ngang
        card.runX[k] = (card.runX[k] + dy * (card.runTurn[k] * 0.06f + gravityX * 1.1f).coerceIn(-1.3f, 1.3f)).coerceIn(1.5f, maxOf(1.5f, card.w - 1.5f))
        card.runY[k] += dy
        var mass = r * r * r - dy * 0.05f
        for (i in 0 until card.dews) {
            val dx = card.dewX[i] - card.runX[k]
            val gap = card.dewY[i] - card.runY[k]
            val reach = r + card.dewR[i]
            if (dx * dx + gap * gap < reach * reach) {
                mass += card.dewR[i].pow(3)
                condense(card, i)
            }
        }
        card.runR[k] = cbrt(mass.coerceIn(0.01f, RUN_FULL))
        mark(card, k)
        if (card.runY[k] >= card.h - card.edge(card.runX[k]) - 1) {
            pour(card, card.bottomAt(card.runX[k]), mass.coerceAtLeast(0.1f))
            card.runR[k] = 0f
        } else if (card.runR[k] < 0.9f) card.runR[k] = 0f
    }

    private fun mark(card: Card, k: Int) {
        val start = k * TRAIL
        val n = card.trails[k]
        if (n > 0 && card.runY[k] - card.trailY[start + n - 1] < 3) return
        if (n == TRAIL) {
            System.arraycopy(card.trailX, start + 1, card.trailX, start, TRAIL - 1)
            System.arraycopy(card.trailY, start + 1, card.trailY, start, TRAIL - 1)
        } else card.trails[k]++
        card.trailX[start + card.trails[k] - 1] = card.runX[k]
        card.trailY[start + card.trails[k] - 1] = card.runY[k]
    }

    companion object {
        const val STEP = 1 / 60f
        const val MAX_GAP = 0.1f
        const val RADIUS = Glass.CORNER
        const val PARTICLES = 320
        const val BEADS = 44
        const val DEWS = 90
        const val RUNS = 3
        const val TRAIL = 22
        const val COLUMN = 3f
        /** Khoi luong giot ma suc cang mat ngoai con giu duoc, ung voi ban kinh 3.4dp. */
        const val HOLD = 38f
        const val GRAVITY = 620f
        const val BOUNCE = 0.5f
        const val FASTEST = 900f
        private const val STICK = 2.8f
        /** Do doc lon nhat cua tuyet; hon 45 do vi tuyet moi con dinh. */
        private const val REPOSE = 1.2f
        private const val ABOVE = 34f
        private const val DEW_FULL = 2.1f
        private const val RUN_FULL = 30f
        private val NONE = FloatArray(0)
    }
}
