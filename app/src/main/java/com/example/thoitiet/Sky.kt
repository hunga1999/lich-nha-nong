package com.example.thoitiet

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Dieu kien ngoai troi de chon hieu ung va anh sang cho tranh. */
internal data class Sky(
    val effect: Effect,
    val heavy: Boolean,
    val light: Light,
    /** Suc mua 0..1, tu mua phun den mua rat to. */
    val rain: Float = 0f,
    /** Gio km/h, lam hat mua va tuyet bay xien. */
    val wind: Int = 0,
    /** Vua tanh mua: tren kinh con dong giot nuoc. */
    val wet: Boolean = false,
    /** Trang dang o tren troi, null neu chua moc hoac da lan. */
    val moon: Moon? = null,
    /** Suc tuyet 0..1, tu lat phat den day dac. */
    val snow: Float = 0f,
    /** Dong kem mua da. */
    val hail: Boolean = false,
    /** Troi lanh 0..1: kinh dong suong gia o mep, ro nhat khi quanh 0 do. */
    val frost: Float = 0f,
    /** Troi nom 0..1: hoi nuoc dong thanh giot tren kinh du khong mua. */
    val damp: Float = 0f,
    val sun: Sun? = null,
    /** Dang co nhat thuc hoac nguyet thuc. */
    val shade: Eclipse.Shade? = null,
) {
    /** Thu tu nay cung la so hieu ung trong [SkyShader]. */
    enum class Effect { NONE, SUN, STARS, RAIN, STORM, FOG, SNOW, CLOUDS, RAINBOW }
    enum class Light { DAY, WARM, GREY, NIGHT }

    /** [phase] 0 la trang non, 0.5 la ram; [path] 0 la luc moc, 1 la luc lan. */
    data class Moon(val phase: Float, val path: Float) {
        val x get() = 0.10f + 0.80f * path
        val y get() = 0.165f - 0.085f * sin(PI * path).toFloat()
    }

    /**
     * Mat troi di tu trai (sang) sang phai (chieu). [path] 0 la luc moc, 1 la luc lan; [cloud] 0 la troi quang;
     * [disc] la co ve dia mat troi khong, tranh thuong da co san nguon sang.
     */
    data class Sun(val path: Float, val cloud: Float, val disc: Boolean) {
        private val height get() = sin(PI * path).toFloat()
        /** Vi tri theo phan be rong, be cao man hinh; dung trua thi len khoi mep tren. */
        val x get() = 0.10f + 0.80f * path
        val y get() = 0.17f - 0.20f * height
        /** Luc vua moc hay sap lan thi dia mat troi mo dan, khong hien ra hay mat di dot ngot. */
        val risen get() = (minOf(path, 1 - path) / 0.02f).coerceIn(0f, 1f)
        /** 1 khi sat chan troi: anh sang di qua nhieu khong khi nen nga cam va diu lai. */
        val low get() = ((0.72f - height) / 0.57f).coerceIn(0f, 1f)
    }

    /** Suc gio bao 0..1: bat dau tu cap 6 (39 km/h), manh nhat tu cap 10 (89 km/h). Ma thoi tiet khong co loai bao. */
    val gale: Float get() = ((wind - 39) / 50f).coerceIn(0f, 1f)

    /** Khong co gi de ve. */
    val empty: Boolean get() = effect == Effect.NONE && !wet && gale == 0f && frost == 0f && damp == 0f

    companion object {
        /** [lowSun]: mat troi con thap, xem [lowSun]; [lunarDay] = 0 la khong ve trang. */
        fun of(
            code: Int, isDay: Boolean, hour: Int, wind: Int = 0,
            wet: Boolean = false, lowSun: Boolean = false, lunarDay: Int = 0,
        ) = Sky(
            when (code) {
                in 95..99 -> Effect.STORM
                in 51..67, in 80..82 -> Effect.RAIN
                in 71..77, 85, 86 -> Effect.SNOW
                45, 48 -> Effect.FOG
                0, 1, 2 -> if (!isDay) Effect.STARS else if (wet && lowSun) Effect.RAINBOW else Effect.SUN
                3 -> Effect.CLOUDS
                else -> Effect.NONE
            },
            code == 65 || code == 67 || code == 82 || code >= 95,
            when {
                !isDay -> Light.NIGHT
                code in 0..2 -> if (hour < 7 || hour >= 16) Light.WARM else Light.DAY
                else -> Light.GREY
            },
            rain(code), wind, wet && !isWet(code),
            if (code in 0..2 && !isDay && lunarDay > 0) moon(lunarDay, hour) else null,
            snow = snow(code), hail = code == 96 || code == 99,
        )

        /** Troi luc nay theo thoi tiet [weather]; du bao da het han thi khong co hieu ung. */
        fun now(weather: Weather, lunarDay: Int = 0, at: Calendar = clock(weather), disc: Boolean = false): Sky {
            val hour = at.get(Calendar.HOUR_OF_DAY)
            val today = weather.days.firstOrNull()
            val low = today != null && lowSun("$hour:${at.get(Calendar.MINUTE)}", today.sunrise, today.sunset)
            val sky = of(weather.code, weather.isDay, hour, wind(weather.wind, weather.gust), weather.justRained, low, lunarDay)
            if (weather.expired) return Sky(Effect.NONE, false, sky.light)
            return sky.copy(
                sun = if (sky.effect == Effect.SUN || sky.effect == Effect.RAINBOW)
                    Sun(sunPath("$hour:${at.get(Calendar.MINUTE)}", today?.sunrise, today?.sunset), cloud(weather.code), disc) else null,
                moon = if (sky.effect != Effect.STARS || lunarDay == 0) null
                    else if (weather.moons.isNotEmpty()) moon(weather.moons, hour * 60 + at.get(Calendar.MINUTE))
                    else moon(lunarDay, hour + at.get(Calendar.MINUTE) / 60f),
                frost = frost(weather.temp),
                damp = if (isWet(weather.code) || sky.snow > 0) 0f else damp(weather.temp, weather.humidity, at.get(Calendar.MONTH) + 1),
            )
        }

        /** Gio o noi dang xem: gio dau cua du bao la gio hien tai theo mui gio noi do. */
        fun clock(weather: Weather): Calendar = Testing.clock().apply {
            if (!Testing.active) weather.hours.firstOrNull()?.let { set(Calendar.HOUR_OF_DAY, it.time.take(2).toInt()) }
        }

        /** Ngay hay dem ngay luc nay, khoi phai cho lan tai sau moi biet mat troi da lan. */
        fun isDay(weather: Weather, at: Calendar = clock(weather)): Boolean {
            val today = weather.days.firstOrNull() ?: return weather.isDay
            val up = minutes(today.sunrise) ?: return weather.isDay
            val down = minutes(today.sunset) ?: return weather.isDay
            return at.get(Calendar.HOUR_OF_DAY) * 60 + at.get(Calendar.MINUTE) in up until down
        }

        /** Gio giat thuong gap ruoi gio trung binh; mo hinh hay doan thap gio trung binh trong bao nen lay so lon hon. */
        fun wind(mean: Int, gust: Int) = maxOf(mean, gust * 2 / 3)

        fun isWet(code: Int) = code in 51..67 || code in 80..82 || code in 95..99

        /** Tu 12 do tro xuong la ret voi nguoi Viet; 0 do thi dong day. */
        fun frost(temp: Int) = ((13 - temp) / 13f).coerceIn(0f, 1f)

        /** Nom chi co o mien Bac tu thang 1 den thang 4: am gan bao hoa ma khong qua lanh hay nong. */
        fun damp(temp: Int, humidity: Int, month: Int) =
            if (month in 1..4 && temp in 15..26) ((humidity - 86) / 12f).coerceIn(0f, 1f) else 0f

        private fun snow(code: Int) = when (code) {
            71, 85 -> 0.25f
            77 -> 0.4f
            73 -> 0.6f
            75, 86 -> 1f
            else -> 0f
        }

        private fun rain(code: Int) = when (code) {
            51, 56 -> 0.12f
            53 -> 0.2f
            55, 57 -> 0.3f
            61, 66, 80 -> 0.33f
            63, 81 -> 0.64f
            95 -> 0.8f
            65, 67 -> 0.86f
            82, 96, 97, 98, 99 -> 1f
            else -> 0f
        }

        /**
         * Cau vong chi thay khi mat troi thap hon 42 do. O Viet Nam do la chung ba tieng ruoi sau khi mat troi
         * moc va truoc khi lan. Gio dang "HH:mm"; du lieu cu khong co gio moc thi coi nhu khong.
         */
        fun lowSun(now: String, sunrise: String, sunset: String): Boolean {
            val at = minutes(now) ?: return false
            val up = minutes(sunrise) ?: return false
            val down = minutes(sunset) ?: return false
            return at in up..up + 210 || at in down - 210..down
        }

        /** Phan ngay da troi qua tu luc mat troi moc; thieu gio moc, lan thi coi la 6 gio va 18 gio. */
        fun sunPath(now: String, sunrise: String?, sunset: String?): Float {
            val up = sunrise?.let(::minutes) ?: (6 * 60)
            val down = sunset?.let(::minutes)?.takeIf { it > up } ?: (up + 12 * 60)
            return (((minutes(now) ?: (12 * 60)) - up) / (down - up).toFloat()).coerceIn(0f, 1f)
        }

        private fun cloud(code: Int) = when (code) { 0 -> 0f; 1 -> 0.4f; else -> 0.9f }

        private fun minutes(time: String): Int? {
            val parts = time.split(':').map { it.toIntOrNull() ?: return null }
            return if (parts.size == 2) parts[0] * 60 + parts[1] else null
        }

        /** Trang moi len dinh luc 12 gio trua, moi ngay am tre them chung 49 phut; o tren troi khoang 12 tieng. */
        /**
         * Trang luc nay theo gio moc, gio lan cua API; [days] bat dau tu hom nay, [minute] la so phut tu 0 gio.
         * Trang hay moc hom truoc lan hom sau nen phai xep cac lan moc, lan thanh mot day roi moi tim.
         */
        fun moon(days: List<MoonDay>, minute: Int): Moon? {
            val rises = days.mapIndexedNotNull { i, day -> day.rise?.let(::minutes)?.plus(i * DAY) }
            val sets = days.mapIndexedNotNull { i, day -> day.set?.let(::minutes)?.plus(i * DAY) }
            val nextSet = sets.firstOrNull { it > minute }
            val rise = rises.lastOrNull { it <= minute }
                // Moc tu hom qua, khong co trong du lieu
                ?: nextSet?.takeIf { set -> sets.none { it <= minute } && rises.none { it < set } }?.let { it - MOON_UP }
                ?: return null
            if (sets.any { it in (rise + 1)..minute }) return null
            val set = nextSet ?: (rise + MOON_UP)
            val noon = ((minute - DAY / 2f) / DAY)
            val day = noon.toInt().coerceIn(0, days.lastIndex)
            val phase = ((days[day].phase + (noon - day) / 29.53f) % 1 + 1) % 1
            return Moon(phase, ((minute - rise) / (set - rise).toFloat()).coerceIn(0f, 1f))
        }

        private const val DAY = 24 * 60
        /** Trang o tren troi trung binh khoang 12 tieng 25 phut. */
        private const val MOON_UP = 745

        /** Khong co so cua API thi tinh gan dung theo ngay am. */
        fun moon(lunarDay: Int, hour: Int) = moon(lunarDay, hour + 0.5f)

        fun moon(lunarDay: Int, hour: Float): Moon? {
            // Tinh ca phan ngay da qua de luc nua dem doi ngay am trang khong nhay lui
            val phase = (lunarDay - 1 + hour / 24) / 29.53f
            val since = ((hour - (6 + phase * 24)) % 24 + 24) % 24
            return if (since > 12 || lunarDay == 1) null else Moon(phase, since / 12)
        }

        /** Mot tia set: [flash] la do sang ca bau troi, [bolt] la do sang cua tia, [x] 0..1, [seed] de moi tia mot dang. */
        class Lightning(val flash: Float, val bolt: Float, val x: Float, val seed: Float)

        private const val SLOT = 5f

        /** Set danh cach nhau thua, that thuong; loe roi tat dan, co mot nhip lap lai yeu hon nhu set that. */
        fun lightning(time: Float): Lightning? {
            val slot = (time / SLOT).toInt()
            if (noise(slot, 1) < 0.2f) return null
            val age = time - slot * SLOT - noise(slot, 2) * (SLOT - 1.5f)
            if (age < 0 || age > 1.2f) return null
            val again = 0.13f + 0.12f * noise(slot, 3)
            val flash = exp(-age * 8) + if (age > again) 0.6f * exp(-(age - again) * 6) else 0f
            // Ba phan tu so lan thay tia, con lai la chop trong may
            // Tia con luu lai trong mat lau hon anh loe cua bau troi
            val glow = exp(-age * 4) + if (age > again) 0.5f * exp(-(age - again) * 5) else 0f
            val bolt = if (noise(slot, 4) > 0.25f) glow.coerceAtMost(1f) else 0f
            return Lightning(flash.coerceAtMost(1f) * (0.55f + 0.45f * noise(slot, 5)), bolt, 0.15f + 0.7f * noise(slot, 6), slot % 97f)
        }

        /** So gia ngau nhien 0..1, cung dau vao thi luon ra cung ket qua. */
        fun noise(index: Int, salt: Int): Float {
            val value = sin(index * 12.9898 + salt * 78.233) * 43758.5453
            return (value - Math.floor(value)).toFloat()
        }

        /** Phan mat trang duoc chieu sang, 0..1. */
        fun lit(phase: Float) = (1 - abs(1 - 2 * phase).let { sin((it - 0.5) * PI).toFloat() }) / 2
    }
}
