package com.example.thoitiet

import com.example.thoitiet.RimPhysics.Kind
import com.example.thoitiet.RimPhysics.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RimPhysicsTest {
    private fun sky(rain: Float = 0f, snow: Float = 0f, damp: Float = 0f, wet: Boolean = false, hail: Boolean = false, wind: Int = 0) =
        Sky(Sky.Effect.NONE, false, Sky.Light.GREY, rain = rain, snow = snow, damp = damp, wet = wet, hail = hail, wind = wind)

    private fun world(sky: Sky, cards: Int = 1) = RimPhysics(7).also { world ->
        world.sky = sky
        repeat(cards) {
            val card = RimPhysics.Card(it * 100 + 1)
            world.cards += card
            world.move(card, 20f, 60f + it * 112, 320f, 100f)
            card.seen = true
            card.topSeen = true
        }
    }

    private fun RimPhysics.run(seconds: Float, each: () -> Unit = {}) = repeat((seconds * 30).toInt()) {
        advance(1 / 30f)
        each()
    }

    private val RimPhysics.card get() = cards[0]

    @Test
    fun tuyetCoTranVaPhanBietDuocMucDo() {
        val volumes = listOf(0.25f, 0.6f, 1f).map { snow ->
            val world = world(sky(snow = snow))
            world.advance(0.02f)
            val atOnce = world.card.snow.sum()
            world.run(60f) { assertTrue(world.card.snow.all { it >= 0 && it <= Level.depth(snow) + 1e-3f }) }
            assertTrue("mo ra da co san tuyet", atOnce > 0.6f * 320 / RimPhysics.COLUMN * Level.depth(snow) * 0.6f)
            // Goc bo tron khong giu duoc tuyet
            assertEquals(0f, world.card.snow.first(), 1e-3f)
            atOnce
        }
        assertTrue("$volumes", volumes[1] > 1.7f * volumes[0] && volumes[2] > 1.4f * volumes[1])
    }

    @Test
    fun tuyetDayLaiSauKhiMat() {
        val world = world(sky(snow = 1f))
        world.advance(0.02f)
        world.card.snow.fill(0f)
        world.run(20f)
        assertTrue(world.card.snow.sum() > 50)
    }

    @Test
    fun giotChiDutKhiQuaNang() {
        val world = world(sky())
        world.advance(0.02f)
        world.pour(world.card, world.card.bottomAt(160f), RimPhysics.HOLD * 0.5f)
        world.run(1f)
        assertEquals(0, world.count)
        assertEquals(1, world.card.beads)
        world.pour(world.card, world.card.bottomAt(160f), RimPhysics.HOLD)
        world.advance(0.02f)
        assertTrue((0 until world.count).any { world.kind[it] == Kind.DROP })
        assertTrue("con it nuoc bam lai", world.card.beadMass[0] < RimPhysics.HOLD * 0.5f)
    }

    @Test
    fun giotRoiNhanhDanVaToeOTheDuoi() {
        val world = world(sky(), cards = 2)
        world.cards[1].y += 60
        world.spawn(Kind.DROP, 150f, 165f, 0f, 0f, 3f, 2f)
        world.advance(0.05f)
        val first = world.vy[0]
        world.advance(0.05f)
        assertTrue(world.vy[0] > first && first > 0)
        world.run(0.4f)
        assertTrue((0 until world.count).none { world.kind[it] == Kind.DROP })
        assertTrue(world.cards[1].beads > 0)
    }

    @Test
    fun muaToNhoGiotNhieuHonMuaPhun() {
        fun drops(rain: Float): Int {
            val world = world(sky(rain = rain))
            var drops = 0
            world.run(20f) { drops += (0 until world.count).count { world.kind[it] == Kind.DROP && world.age[it] <= 1 / 30f } }
            return drops
        }
        val (light, middle, heavy) = listOf(0.12f, 0.5f, 1f).map(::drops)
        assertTrue("$light $middle $heavy", middle > 2 * light && heavy > 1.8f * middle)
    }

    @Test
    fun vuaTanhThiNhoThuaDan() {
        assertTrue(Level.leftover(0f) > 4 * Level.leftover(150f))
        val world = world(sky(wet = true))
        world.run(5f)
        assertTrue(world.card.beads > 0)
        assertTrue((0 until world.count).none { world.kind[it] == Kind.RAIN })
    }

    @Test
    fun muaDaNayThapDan() {
        val world = world(sky())
        val top = world.card.y
        world.spawn(Kind.HAIL, 180f, top - 34, 0f, 400f, 2f, 5f)
        val peaks = mutableListOf<Float>()
        var before = -1f
        repeat(180) {
            world.advance(RimPhysics.STEP * 1.001f)
            val hail = (0 until world.count).firstOrNull { world.kind[it] == Kind.HAIL } ?: return@repeat
            if (before < 0 && world.vy[hail] >= 0) peaks += top - world.y[hail]
            before = world.vy[hail]
        }
        assertTrue("$peaks", peaks.size >= 2 && peaks[0] > 5)
        peaks.zipWithNext { a, b -> assertTrue("$peaks", b <= a + 0.01f) }
    }

    @Test
    fun nghiengMayThiNuocVaDaLechTheo() {
        fun lean(tilt: Float): Pair<Float, Float> {
            val world = world(sky())
            world.tilt = tilt
            world.advance(0.02f) // buoc dau dat lai the, nuoc do truoc do se mat
            world.pour(world.card, world.card.bottomAt(160f), RimPhysics.HOLD * 0.5f)
            val hail = world.spawn(Kind.HAIL, 180f, world.card.y - 1, 0f, 0f, 2f, 5f)
            world.run(0.3f)
            world.place(world.card, world.card.beadAt[0])
            return world.atX to world.x[hail]
        }
        val left = lean(-0.5f)
        val right = lean(0.5f)
        assertTrue("$left $right", left.first < 155 && right.first > 165)
        assertTrue("$left $right", left.second < 178 && right.second > 182)
    }

    @Test
    fun nomDongHatRoiChayXuong() {
        val world = world(sky(damp = 1f))
        var ran = false
        world.run(40f) {
            ran = ran || world.card.runR.any { it > 0 }
            for (i in 0 until world.card.dews) {
                assertTrue(world.card.dewX[i] in 0f..320f && world.card.dewY[i] in 0f..100f)
            }
        }
        assertTrue(ran)
        assertTrue(world.card.dews in 1..RimPhysics.DEWS)
    }

    @Test
    fun soHatCoTranVaKhoangNghiDaiKhongNo() {
        val world = world(sky(rain = 1f, snow = 1f, damp = 1f, hail = true, wind = 110), cards = 12)
        assertEquals(0, world.advance(Float.NaN))
        assertEquals(0, world.advance(-1f))
        repeat(400) {
            val steps = world.advance(if (it % 3 == 0) 1e6f else 0.05f)
            assertTrue(steps <= 7)
            world.tilt = if (it % 50 < 25) 1f else -1f
            assertTrue(world.count <= RimPhysics.PARTICLES)
            for (i in 0 until world.count) assertTrue(world.x[i].isFinite() && world.y[i].isFinite() && world.vy[i] in -RimPhysics.FASTEST..RimPhysics.FASTEST)
            world.cards.forEach { card ->
                assertTrue(card.beads <= RimPhysics.BEADS)
                for (i in 0 until card.beads) assertTrue(card.beadAt[i] in 0f..card.around && card.beadMass[i].isFinite())
            }
        }
        assertTrue(world.sway.isFinite())
    }

    @Test
    fun doiCoTheThiGiotVanOMepCuaMinh() {
        val world = world(sky())
        world.advance(0.02f)
        world.pour(world.card, world.card.bottomAt(300f), 10f)
        world.pour(world.card, world.card.topAt(40f), 1f)
        world.move(world.card, 20f, 60f, 300f, 240f)
        world.place(world.card, world.card.beadAt[0])
        assertEquals(280f, world.atX, 1.5f)
        assertTrue(world.atY > 230)
        world.place(world.card, world.card.beadAt[1])
        assertEquals(40f, world.atX, 0.5f)
        assertEquals(0f, world.atY, 0.01f)
    }

    @Test
    fun theKhuatThiDungYen() {
        val world = world(sky(rain = 1f))
        world.card.seen = false
        world.run(2f)
        assertEquals(0, world.card.beads)
        assertEquals(0, world.count)
    }
}
