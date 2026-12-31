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
) {
    /** Thu tu nay cung la so hieu ung trong [SkyShader]. */
    enum class Effect { NONE, SUN, STARS, RAIN, STORM, FOG, SNOW, CLOUDS, RAINBOW }
    enum class Light { DAY, WARM, GREY, NIGHT }

    /** [phase] 0 la trang non, 0.5 la ram; [path] 0 la luc moc, 1 la luc lan. */
    data class Moon(val phase: Float, val path: Float)

    /** Suc gio bao 0..1: bat dau tu cap 6 (39 km/h), manh nhat tu cap 10 (89 km/h). Ma thoi tiet khong co loai bao. */
    val gale: Float get() = ((wind - 39) / 50f).coerceIn(0f, 1f)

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
            if (code in 0..2 && !isDay && lunarDay > 0) moon(lunarDay, hour) else null
        )

        /** Troi luc nay theo thoi tiet [weather]; du bao da het han thi khong co hieu ung. */
        fun now(weather: Weather, lunarDay: Int = 0, at: Calendar = Calendar.getInstance()): Sky {
            val hour = at.get(Calendar.HOUR_OF_DAY)
            val today = weather.days.firstOrNull()
            val low = today != null && lowSun("$hour:${at.get(Calendar.MINUTE)}", today.sunrise, today.sunset)
            val sky = of(weather.code, weather.isDay, hour, wind(weather.wind, weather.gust), weather.justRained, low, lunarDay)
            return if (weather.expired) Sky(Effect.NONE, false, sky.light) else sky
        }

        /** Gio giat thuong gap ruoi gio trung binh; mo hinh hay doan thap gio trung binh trong bao nen lay so lon hon. */
        fun wind(mean: Int, gust: Int) = maxOf(mean, gust * 2 / 3)

        fun isWet(code: Int) = code in 51..67 || code in 80..82 || code in 95..99

        private fun rain(code: Int) = when (code) {
            51, 56 -> 0.2f
            53 -> 0.3f
            55, 57 -> 0.45f
            61, 66, 80 -> 0.5f
            63, 81 -> 0.75f
            95 -> 0.85f
            65, 67, 82, 96, 97, 98, 99 -> 1f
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

        private fun minutes(time: String): Int? {
            val parts = time.split(':').map { it.toIntOrNull() ?: return null }
            return if (parts.size == 2) parts[0] * 60 + parts[1] else null
        }

        /** Trang moi len dinh luc 12 gio trua, moi ngay am tre them chung 49 phut; o tren troi khoang 12 tieng. */
        fun moon(lunarDay: Int, hour: Int): Moon? {
            val phase = (lunarDay - 1) / 29.53f
            val since = (((hour + 0.5f) - (6 + phase * 24)) % 24 + 24) % 24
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
