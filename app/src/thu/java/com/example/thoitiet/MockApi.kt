package com.example.thoitiet

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Mot canh thoi tiet de thu. [hour] la gio ban ngay cua canh; [wet] la vua tanh mua. */
internal class Scene(
    val name: String, val code: Int, val temp: Int, val wind: Int = 8, val gust: Int = wind * 3 / 2,
    val rain: Int = 0, val hour: Int = 10, val wet: Boolean = false, val lunarDay: Int? = null,
    val humidity: Int = if (rain > 0) 92 else 65, val month: Int? = null, val error: String? = null, val real: Boolean = false,
    val fast: Boolean = false, val monthly: Boolean = false,
    /** Do lech va ban kinh cua dia che; chay qua het trong 40 giay. */
    val shade: Eclipse.Shade? = null,
)

/** Tra ve JSON dung dang Open-Meteo, de app doc va ve nhu du lieu that. */
internal object MockApi {
    val SCENES = listOf(
        Scene("Một ngày trôi nhanh", 0, 26, lunarDay = 15, fast = true),
        Scene("Trăng cả tháng trôi nhanh", 0, 22, monthly = true),
        Scene("Nhật thực toàn phần", 0, 27, hour = 10, shade = Eclipse.Shade(true, 2.3f, 0f, 1.04f)),
        Scene("Nhật thực một phần", 0, 27, hour = 15, shade = Eclipse.Shade(true, 2.3f, 0.7f, 0.96f)),
        Scene("Nguyệt thực toàn phần (bấm Ban đêm)", 0, 22, lunarDay = 15, shade = Eclipse.Shade(false, 4.4f, 0.5f, 2.69f)),
        Scene("Nắng đẹp", 0, 28),
        Scene("Nắng gắt 39°", 0, 39),
        Scene("Nắng sớm", 0, 25, hour = 7),
        Scene("Nắng chiều", 0, 30, hour = 17),
        Scene("Nắng xuyên mây", 2, 29, hour = 15),
        Scene("Ít mây", 2, 27),
        Scene("Nhiều mây", 3, 24),
        Scene("Vừa tạnh mưa, có cầu vồng", 1, 26, hour = 16, wet = true),
        Scene("Mưa phùn", 51, 19, rain = 60),
        Scene("Mưa nhỏ", 61, 23, rain = 70),
        Scene("Mưa vừa", 63, 23, wind = 14, rain = 85),
        Scene("Mưa to", 65, 22, wind = 20, rain = 95),
        Scene("Mưa rào rất to", 82, 24, wind = 28, rain = 100),
        Scene("Dông, sấm sét", 95, 25, wind = 26, gust = 50, rain = 95),
        Scene("Dông kèm mưa đá", 99, 22, wind = 32, gust = 60, rain = 100),
        Scene("Bão cấp 8", 65, 24, wind = 68, gust = 95, rain = 100),
        Scene("Bão cấp 12", 82, 24, wind = 125, gust = 165, rain = 100),
        Scene("Sương mù", 45, 17, wind = 3),
        Scene("Tuyết nhẹ", 71, 0, rain = 60),
        Scene("Tuyết vừa", 73, -1, wind = 10, rain = 75),
        Scene("Tuyết dày", 75, -3, wind = 18, rain = 90),
        Scene("Rét đậm 8°", 3, 8, wind = 16),
        Scene("Băng giá -4°", 0, -4, wind = 6),
        Scene("Trời nồm", 3, 21, wind = 3, humidity = 98, month = 3),
        Scene("Trăng khuyết (bấm Ban đêm)", 0, 22, lunarDay = 5),
        Scene("Trăng bán nguyệt (bấm Ban đêm)", 0, 22, lunarDay = 8),
        Scene("Trăng rằm (bấm Ban đêm)", 0, 22, lunarDay = 15),
        Scene("Mất mạng", 0, 0, error = "Mat mang (gia lap)"),
        Scene("Máy chủ lỗi 500", 0, 0, error = "HTTP 500"),
        Scene("Thời tiết thật", 0, 0, real = true),
    )
    /** Ma troi cua cac ngay sau, de xem du loai bieu tuong. */
    private val LATER = intArrayOf(0, 61, 95, 3, 45, 2, 80, 65, 1)
    const val NIGHT_HOUR = 20

    fun use(scene: Scene, night: Boolean) {
        val fake = !scene.real && scene.error == null
        Testing.hour = if (!fake || scene.fast || scene.monthly) null else if (night) NIGHT_HOUR else scene.hour
        Testing.fast = if (scene.fast) System.currentTimeMillis() else null
        Testing.monthly = if (scene.monthly) System.currentTimeMillis() else null
        val began = System.currentTimeMillis()
        Testing.shade = scene.shade?.let { s ->
            { s.copy(x = s.x * (1 - 2 * ((System.currentTimeMillis() - began) % 40_000) / 40_000f)) }
        }
        Testing.lunarDay = scene.lunarDay
        Testing.month = scene.month
        Testing.api = if (scene.real) null else { url -> answer(url, scene, night) }
    }

    private fun answer(url: String, scene: Scene, night: Boolean): String? {
        scene.error?.let { throw IOException(it) }
        return when {
            "/v1/forecast" in url -> forecast(scene, night)
            "/v1/air-quality" in url -> """{"current":{"us_aqi":66,"pm2_5":21}}"""
            else -> null // tim dia danh thi goi that
        }
    }

    private fun warmth(hour: Int) = if (hour in 5..14) -Math.cos(Math.PI * (hour - 5) / 9) else Math.cos(Math.PI * ((hour + 10) % 24) / 15)

    fun forecast(scene: Scene, night: Boolean): String {
        val now = Calendar.getInstance()
        val thisHour = now.get(Calendar.HOUR_OF_DAY)
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dates = List(10) { day -> date.format((now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, day) }.time) }
        fun <T> hourly(value: (Int) -> T) = JSONArray(List(240) { value(it) })
        fun <T> daily(value: (Int) -> T) = JSONArray(List(10) { value(it) })
        // Canh dang chon keo dai 6 tieng toi; truoc do la mua neu la canh vua tanh
        fun code(hour: Int) = when {
            hour < thisHour -> if (scene.wet) 61 else scene.code
            hour < thisHour + 6 -> scene.code
            hour < 24 -> 2
            else -> LATER[hour / 24 - 1]
        }
        val hours = JSONObject()
            .put("time", hourly { "%sT%02d:00".format(Locale.US, dates[it / 24], it % 24) })
            // Lanh nhat luc 5 gio, nong nhat luc 14 gio; gio nay dung bang nhiet do cua canh
            .put("temperature_2m", hourly { scene.temp + Math.round(40 * (warmth(it % 24) - warmth(thisHour))) / 10.0 })
            .put("weather_code", hourly { code(it) })
            .put("is_day", hourly { if (if (it == thisHour) !night else it % 24 in 6..17) 1 else 0 })
            .put("precipitation_probability", hourly {
                val base = if (it < thisHour + 9) scene.rain else if (Sky.isWet(code(it))) 70 else 10
                (base - (it * 7 % 5) * base / 20 - maxOf(0, minOf(it - thisHour, thisHour + 9 - it)) * base / 30).coerceIn(0, 100)
            })
            .put("relative_humidity_2m", hourly { 75 })
            .put("apparent_temperature", hourly { scene.temp + 1 })
            .put("wind_speed_10m", hourly { scene.wind })
        val days = JSONObject()
            .put("time", daily { dates[it] })
            .put("weather_code", daily { if (it == 0) scene.code else LATER[it - 1] })
            .put("temperature_2m_max", daily { scene.temp + 2 + it % 3 })
            .put("temperature_2m_min", daily { scene.temp - 5 - it % 2 })
            .put("precipitation_probability_max", daily { if (it == 0) scene.rain else if (Sky.isWet(LATER[it - 1])) 80 else 10 })
            .put("apparent_temperature_max", daily { scene.temp + 4 })
            .put("wind_speed_10m_max", daily { if (it == 0) scene.wind else 12 })
            .put("uv_index_max", daily { if (it == 0 && scene.code <= 2) 9 else 4 })
            .put("sunrise", daily { "${dates[it]}T05:40" })
            .put("sunset", daily { "${dates[it]}T17:50" })
        val current = JSONObject()
            .put("temperature_2m", scene.temp).put("apparent_temperature", scene.temp + 1)
            .put("relative_humidity_2m", scene.humidity)
            .put("is_day", if (night) 0 else 1).put("weather_code", scene.code)
            .put("wind_speed_10m", scene.wind).put("wind_gusts_10m", scene.gust)
        return JSONObject()
            .put("utc_offset_seconds", TimeZone.getDefault().getOffset(now.timeInMillis) / 1000)
            .put("current", current).put("hourly", hours).put("daily", days).toString()
    }
}
