package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelightTest {
    private val w = 240
    private val h = 400
    private fun rgb(r: Int, g: Int, b: Int) = 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
    private fun light(p: Int) = ((p shr 16 and 255) * 30 + (p shr 8 and 255) * 59 + (p and 255) * 11) / 100

    /** Troi xanh nhat dan xuong, mat troi o (170, 60), nua duoi la dong lua. */
    private fun field() = IntArray(w * h) {
        val x = it % w
        val y = it / w
        val dx = x - 170
        val dy = y - 60
        when {
            dx * dx + dy * dy < 15 * 15 -> rgb(255, 250, 225)
            y < 220 -> rgb(110 + y / 3, 170 + y / 5, 225)
            else -> rgb(90, 130, 40)
        }
    }

    @Test
    fun sunIsPaintedOverWithTheSkyAroundIt() {
        val pixels = field()
        Relight(pixels, w, h).erase(170f, 60f, 16f)
        assertTrue(kotlin.math.abs(light(pixels[60 * w + 170]) - light(pixels[60 * w + 100])) < 12)
        assertEquals(field()[300 * w + 50], pixels[300 * w + 50])
    }

    @Test
    fun dayTurnsToNightAndBack() {
        val day = field()
        val pixels = day.copyOf()
        val relight = Relight(pixels, w, h)
        assertTrue(relight.hasSky(false))
        relight.turn(true)
        val sky = pixels[20 * w + 40]
        assertTrue(light(sky) < 50)
        assertTrue((sky and 255) > (sky shr 16 and 255)) // troi dem nga xanh
        assertTrue(light(pixels[300 * w + 40]) < light(day[300 * w + 40]) * 0.7)
        assertTrue(relight.hasSky(true))
        relight.turn(false)
        assertTrue(light(pixels[20 * w + 40]) > 110)
    }

    @Test
    fun forestHasNoSky() {
        assertFalse(Relight(IntArray(w * h) { rgb(40, 90 + it % 7, 35) }, w, h).hasSky(false))
    }

    @Test
    fun lightsStayInsideTheirPictures() {
        PictureLights.ALL.values.forEach { (x, y, r) -> assertTrue(x in 0..1000 && y in 0..1500 && r in 5..200) }
    }
}
