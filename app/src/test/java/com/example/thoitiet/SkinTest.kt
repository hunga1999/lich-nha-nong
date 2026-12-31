package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class SkinTest {
    private fun luminance(color: Int): Double {
        fun part(shift: Int): Double {
            val value = (color shr shift and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }

    private fun contrast(a: Int, b: Int): Double {
        val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun chuLuonDocDuoc() {
        UiStyle.entries.forEach { style ->
            val skin = style.skin ?: return@forEach
            fun check(name: String, ink: Int, back: Int, least: Double) {
                val value = contrast(ink, back)
                assertTrue("${style.label}, $name: %.2f".format(value), value >= least)
            }
            listOf(skin.background, skin.surface, skin.selected).forEach { check("chu chinh", skin.ink, it, 7.0) }
            listOf(skin.background, skin.surface).forEach { back ->
                check("chu phu", skin.dim, back, 4.5)
                check("nhan vang", skin.gold, back, 4.5)
                check("cuoi tuan", skin.weekend, back, 4.5)
                check("ngay le", skin.holiday, back, 4.5)
                check("ngay ky niem", skin.festival, back, 4.5)
                check("ngay can nho", skin.event, back, 4.5)
                check("mua", skin.rain, back, 4.3)
            }
            // So ngay le nam tren o to mau nhe, chu to va dam
            check("so ngay le", skin.holiday, skin.selected, 4.0)
            check("nut chinh", skin.onAccent, skin.accent, 4.5)
            check("loi nhac", skin.onTip, skin.tip, 7.0)
        }
    }

    /** Vi tri cua kieu duoc luu trong may nguoi dung nen khong duoc xao tron. */
    @Test
    fun thuTuKieuKhongDoi() {
        assertEquals(listOf("NORMAL", "CLEAR", "FROST", "PAPER", "SCENE", "LACQUER"), UiStyle.entries.map { it.name })
        assertEquals(UiStyle.entries.toSet(), UiStyle.SHOWN.toSet())
    }

    @Test
    fun tranhTheoTroi() {
        val keys = Wallpaper.presets.map { it.first }.toSet()
        for (code in listOf(0, 1, 2, 3, 45, 61, 82, 95)) for (hour in 0..23) for (day in 1..366 step 5) {
            assertTrue(SkyArt.pick(code, hour in 6..17, hour, day) in keys)
        }
        assertEquals("night", SkyArt.pick(0, false, 22, 1))
        assertTrue(SkyArt.ANCHOR.keys.all { it in keys || it == Wallpaper.PHOTO })
    }

    @Test
    fun anhSangVaHieuUng() {
        assertEquals(Sky(Sky.Effect.STARS, false, Sky.Light.NIGHT), Sky.of(1, false, 21))
        assertEquals(Sky(Sky.Effect.SUN, false, Sky.Light.WARM), Sky.of(0, true, 17))
        assertEquals(Sky(Sky.Effect.RAIN, true, Sky.Light.GREY), Sky.of(65, true, 10))
        assertEquals(Sky.Effect.STORM, Sky.of(95, true, 10).effect)
    }
}
