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
        fun check(effect: Sky.Effect, heavy: Boolean, light: Sky.Light, sky: Sky) {
            assertEquals(effect, sky.effect)
            assertEquals(heavy, sky.heavy)
            assertEquals(light, sky.light)
        }
        check(Sky.Effect.STARS, false, Sky.Light.NIGHT, Sky.of(1, false, 21))
        check(Sky.Effect.SUN, false, Sky.Light.WARM, Sky.of(0, true, 17))
        check(Sky.Effect.RAIN, true, Sky.Light.GREY, Sky.of(65, true, 10))
        check(Sky.Effect.CLOUDS, false, Sky.Light.GREY, Sky.of(3, true, 10))
        assertEquals(Sky.Effect.STORM, Sky.of(95, true, 10).effect)
        // Mua cang to thi suc mua cang lon, troi khong mua thi bang 0
        val rain = listOf(51, 53, 61, 63, 65).map { Sky.of(it, true, 10).rain }
        assertEquals(rain.sorted().distinct(), rain)
        for (code in listOf(0, 1, 2, 3, 45, 48, 71, 75, 86)) assertEquals(0f, Sky.of(code, true, 10).rain)
        for (code in listOf(51, 56, 61, 67, 80, 82, 95, 99)) assertTrue(Sky.isWet(code) && Sky.of(code, true, 10).rain > 0)
    }

    @Test
    fun cauVong() {
        fun effect(code: Int, isDay: Boolean, wet: Boolean, low: Boolean) = Sky.of(code, isDay, 16, 0, wet, low).effect
        assertEquals(Sky.Effect.RAINBOW, effect(1, true, true, true))
        // Phai vua tanh mua, troi co nang va mat troi con thap
        assertEquals(Sky.Effect.SUN, effect(1, true, false, true))
        assertEquals(Sky.Effect.SUN, effect(1, true, true, false))
        assertEquals(Sky.Effect.CLOUDS, effect(3, true, true, true))
        assertEquals(Sky.Effect.STARS, effect(1, false, true, true))
        assertEquals(Sky.Effect.RAIN, effect(61, true, true, true))
        assertTrue(Sky.lowSun("6:5", "05:40", "18:20") && Sky.lowSun("16:30", "05:40", "18:20"))
        assertTrue(!Sky.lowSun("12:00", "05:40", "18:20") && !Sky.lowSun("19:00", "05:40", "18:20"))
        assertTrue(!Sky.lowSun("7:00", "--:--", "--:--"))
    }

    @Test
    fun trangTheoNgayAm() {
        // Ram: moc luc chap toi, len dinh nua dem, lan luc sang
        assertTrue(Sky.moon(15, 19)!!.path < 0.2f)
        assertEquals(0.5f, Sky.moon(15, 23)!!.path, 0.06f)
        assertTrue(Sky.moon(15, 12) == null)
        // Dau thang chi thay luc chap toi, cuoi thang chi thay luc gan sang
        assertTrue(Sky.moon(4, 19) != null && Sky.moon(4, 23) == null)
        assertTrue(Sky.moon(26, 20) == null && Sky.moon(26, 4) != null)
        assertEquals(1f, Sky.lit(Sky.moon(15, 21)!!.phase), 0.02f)
        assertTrue(Sky.lit(0.02f) < 0.02f)
        assertEquals(0.5f, Sky.lit(0.25f), 0.01f)
    }

    @Test
    fun gioBao() {
        assertEquals(0f, Sky.of(65, true, 10, wind = 38).gale)
        assertEquals(1f, Sky.of(65, true, 10, wind = 110).gale)
        assertTrue(Sky.of(65, true, 10, wind = 62).gale in 0.3f..0.6f)
        assertEquals(30, Sky.wind(30, 0))
        assertEquals(80, Sky.wind(50, 120))
    }

    @Test
    fun setKhongNhapNhayLienTuc() {
        val flashes = (0 until 36000).map { Sky.lightning(it / 10f)?.flash ?: 0f }
        assertTrue(flashes.all { it in 0f..1f })
        val bright = flashes.count { it > 0.25f } / 36000f
        assertTrue("$bright", bright in 0.01f..0.08f)
    }

    @Test
    fun snowFrostAndDampHaveLevels() {
        val snow = listOf(71, 73, 75).map { Sky.of(it, true, 10).snow }
        assertTrue(snow[0] < snow[1] && snow[1] < snow[2])
        assertTrue(Sky.of(99, true, 10).hail && !Sky.of(95, true, 10).hail)
        assertEquals(0f, Sky.frost(20), 0f)
        assertTrue(Sky.frost(10) < Sky.frost(3) && Sky.frost(-5) == 1f)
        // Nom: dau nam, am gan bao hoa; mua he cung am nhung khong phai nom
        assertTrue(Sky.damp(21, 97, 3) > 0.8f)
        assertEquals(0f, Sky.damp(21, 97, 7), 0f)
        assertEquals(0f, Sky.damp(21, 70, 3), 0f)
    }

    @Test
    fun sunMovesAcrossAndReddensNearTheHorizon() {
        fun sun(now: String) = Sky.Sun(Sky.sunPath(now, "05:40", "17:50"), 0f, true)
        val (dawn, noon, dusk) = listOf(sun("6:10"), sun("11:45"), sun("17:20"))
        assertTrue(dawn.x < noon.x && noon.x < dusk.x)
        assertTrue(noon.y < dawn.y && noon.y < dusk.y)
        assertTrue(noon.low == 0f && dawn.low > 0.9f && dusk.low > 0.9f)
        assertEquals(0.5f, Sky.sunPath("12:00", null, null), 0.01f)
        assertEquals(1f, Sky.sunPath("23:00", "--:--", "--:--"), 0f)
    }

    @Test
    fun moonKeepsMovingThroughMidnight() {
        val before = Sky.moon(15, 23.98f)!!
        val after = Sky.moon(16, 0.02f)!!
        assertTrue(after.path > before.path && after.path - before.path < 0.02f)
        assertTrue(Sky.moon(15, 20f)!!.x < before.x)
    }

    @Test
    fun dayTurnsIntoNightAtSunset() {
        val day = Day("2027-01-01", 15, 25, 0, 0, 25, 5, 3, "06:30", "17:25", emptyList())
        val weather = Weather("x", 0, 20, 20, 60, 5, 0, true, listOf(Hour("17:00", 20, 0, true, 0)), listOf(day))
        fun at(hour: Int, minute: Int) = java.util.GregorianCalendar(2027, 0, 1, hour, minute)
        assertTrue(Sky.isDay(weather, at(17, 24)) && !Sky.isDay(weather, at(17, 25)) && !Sky.isDay(weather, at(6, 0)))
        // Ban luu cu khong co gio moc, lan thi giu theo du lieu
        assertTrue(Sky.isDay(weather.copy(days = listOf(day.copy(sunset = "--:--"))), at(23, 0)))
    }

    @Test
    fun hourCurveIsSmoothAndStaysCloseToTheForecast() {
        // Duong thang giu nguyen do doc, va diem dau cuoi khong bi lech
        HourCurve.slopes(floatArrayOf(1f, 3f, 5f, 7f)).forEach { assertEquals(2f, it, 0.001f) }
        val real = listOf(20f, 20.4f, 21.9f, 22.1f, 24f, 23.8f)
        val smooth = HourCurve.smooth(real)
        assertEquals(20f, smooth.first(), 0f)
        assertEquals(23.8f, smooth.last(), 0f)
        real.indices.forEach { assertEquals(real[it], smooth[it], 0.6f) }
        // Do cong hai ben moi diem bang nhau thi moi khong thay cho noi
        val m = HourCurve.slopes(smooth)
        for (i in 1 until smooth.lastIndex) {
            val before = -6 * (smooth[i] - smooth[i - 1]) + 2 * m[i - 1] + 4 * m[i]
            val after = 6 * (smooth[i + 1] - smooth[i]) - 4 * m[i] - 2 * m[i + 1]
            assertEquals(before, after, 0.001f)
        }
    }

    @Test
    fun moonFollowsTheRiseAndSetOfTheForecast() {
        // So that cua Ha Noi: ram 24/12/2026, va 30/12 den 1/1 co ngay trang khong moc
        val full = listOf(MoonDay("17:36", "06:36", 0.506f), MoonDay("18:47", "07:39", 0.545f))
        assertTrue(Sky.moon(full, 12 * 60) == null)
        assertTrue(Sky.moon(full, 17 * 60 + 40)!!.path < 0.02f)
        assertEquals(0.5f, Sky.moon(full, 24 * 60)!!.path, 0.05f)
        // Rang sang: trang moc tu hom qua van con tren troi, gan lan
        assertTrue(Sky.moon(full, 5 * 60)!!.path > 0.8f)
        assertEquals(1f, Sky.lit(Sky.moon(full, 20 * 60)!!.phase), 0.02f)
        val waning = listOf(MoonDay("23:54", "11:15", 0.73f), MoonDay(null, "11:49", 0.764f), MoonDay("00:48", "12:24", 0.796f))
        assertTrue(Sky.moon(waning, 23 * 60) == null)
        assertTrue(Sky.moon(waning, 23 * 60 + 58) != null)
        assertTrue(Sky.moon(waning, 24 * 60 + 23 * 60) == null)
        assertTrue(Sky.moon(waning, 48 * 60 + 60)!!.path < 0.05f)
        // Hom nay khong moc, khong lan som: dau danh sach la ngay trang chua moc
        assertTrue(Sky.moon(listOf(MoonDay("00:48", "12:24", 0.796f)), 30) == null)
        // Qua trang moi thi pha quay ve 0, khong am
        assertTrue(Sky.moon(listOf(MoonDay("06:07", "16:59", 0.999f), MoonDay("06:53", "17:53", 0.011f)), 16 * 60)!!.phase < 0.01f)
    }
}
