package com.example.thoitiet

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.util.Log
import androidx.core.content.edit
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class Hour(val time: String, val temp: Int, val code: Int, val isDay: Boolean, val rain: Int)
data class Day(
    val date: String, val min: Int, val max: Int, val code: Int, val rain: Int,
    val feelsMax: Int, val wind: Int, val uv: Int, val sunrise: String, val sunset: String,
    val hours: List<Hour>,
)
data class Weather(
    val place: String,
    val updatedAt: Long,
    val temp: Int,
    val feels: Int,
    val humidity: Int,
    val wind: Int,
    val code: Int,
    val isDay: Boolean,
    val hours: List<Hour>,
    val days: List<Day>,
    val air: AirQuality? = null,
) {
    fun tomorrow(): Day? {
        val date = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.time
        val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        return days.firstOrNull { it.date == key }
    }
}

/** Tai du lieu tu Open-Meteo va luu lai de app, widget doc khi khong co mang. */
class WeatherRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    var intervalMinutes: Int
        get() = prefs.getInt("interval", 30)
        set(value) = prefs.edit { putInt("interval", value) }

    var style: UiStyle
        get() = UiStyle.entries.getOrElse(prefs.getInt("style", UiStyle.CLEAR.ordinal)) { UiStyle.CLEAR }
        set(value) = prefs.edit { putInt("style", value.ordinal) }

    /** Co chu tren widget: 0 nho, 1 vua, 2 lon. */
    var widgetText: Int
        get() = prefs.getInt("widgetText", 1).coerceIn(0, 2)
        set(value) = prefs.edit { putInt("widgetText", value) }

    val widgetZoom: Float get() = floatArrayOf(0.85f, 1f, 1.15f)[widgetText]

    var rainAlert: Boolean
        get() = prefs.getBoolean("rainAlert", true)
        set(value) = prefs.edit { putBoolean("rainAlert", value) }

    var morningNews: Boolean
        get() = prefs.getBoolean("morningNews", true)
        set(value) = prefs.edit { putBoolean("morningNews", value) }

    /** Mau nguoi dung tu pha, dung khi textColor = 5. */
    var customColor: Int
        get() = prefs.getInt("customColor", 0xFFB39DFF.toInt())
        set(value) = prefs.edit { putInt("customColor", value) }

    /** Mau rieng cho lich; 0 la de mac dinh. */
    var calendarWeekday: Int
        get() = prefs.getInt("calWeekday", 0)
        set(value) = prefs.edit { putInt("calWeekday", value) }

    var calendarWeekend: Int
        get() = prefs.getInt("calWeekend", 0)
        set(value) = prefs.edit { putInt("calWeekend", value) }

    var calendarToday: Int
        get() = prefs.getInt("calToday", 0)
        set(value) = prefs.edit { putInt("calToday", value) }

    /** Mau nen cua ngay can nho, le lon (duoc nghi) va le thuong tren lich; 0 la khong to nen. */
    var rememberFill: Int
        get() = prefs.getInt("fillRemember", 0)
        set(value) = prefs.edit { putInt("fillRemember", value) }

    var majorFill: Int
        get() = prefs.getInt("fillMajor", 0)
        set(value) = prefs.edit { putInt("fillMajor", value) }

    var minorFill: Int
        get() = prefs.getInt("fillMinor", 0)
        set(value) = prefs.edit { putInt("fillMinor", value) }

    /** Xoa cac lua chon ve mau va co chu de dung lai mac dinh. */
    fun resetLook() = prefs.edit {
        listOf(
            "textColor", "customColor", "textEffect", "appText", "widgetText",
            "calWeekday", "calWeekend", "calToday", "fillRemember", "fillMajor", "fillMinor",
        ).forEach { remove(it) }
    }

    /** Hieu ung chu tren hinh nen: 0 khong, 1 bong, 2 phat sang, 3 chuyen sac. */
    var textEffect: Int
        get() = prefs.getInt("textEffect", 1)
        set(value) = prefs.edit { putInt("textEffect", value) }

    /** Mau chu tren hinh nen: 0 tu dong, 1 trang, 2 vang, 3 xanh, 4 hong, 5 tu chon. */
    var textColor: Int
        get() = prefs.getInt("textColor", 0)
        set(value) = prefs.edit { putInt("textColor", value) }

    /** Co chu trong app (khong tinh widget): 0 nho, 1 vua, 2 lon. */
    var appText: Int
        get() = prefs.getInt("appText", 1)
        set(value) = prefs.edit { putInt("appText", value) }

    var lunarReminder: Boolean
        get() = prefs.getBoolean("lunarReminder", true)
        set(value) = prefs.edit { putBoolean("lunarReminder", value) }

    /** Gio gui ban tin va nhac ngay am, tinh bang phut tu 0h. */
    var notifyMinutes: Int
        get() = prefs.getInt("notifyMinutes", 6 * 60 + 30)
        set(value) = prefs.edit { putInt("notifyMinutes", value) }

    /** Nhac ngay can nho truoc may ngay, 0 la chi nhac dung hom do. */
    var remindDays: Int
        get() = prefs.getInt("remindDays", 1)
        set(value) = prefs.edit { putInt("remindDays", value) }

    fun savedLocation(): Pair<Double, Double>? {
        val lat = prefs.getString("lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("lon", null)?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    fun cached(): Weather? {
        val json = prefs.getString("json", null) ?: return null
        return runCatching {
            parse(json, prefs.getString("place", "")!!, prefs.getLong("updatedAt", 0))
                .copy(air = prefs.getString("air", null)?.let(::parseAir))
        }.getOrNull()
    }

    /** Goi tren luong nen. */
    fun fetch(lat: Double, lon: Double) {
        val body = download(forecastUrl(lat, lon))
        val now = System.currentTimeMillis()
        parse(body, "", now) // du lieu loi thi nem ra truoc khi ghi de cache
        val air = downloadAir(lat, lon)
        val place = placeName(lat, lon)
        prefs.edit {
            putString("json", body)
            // Loi lay chat luong khong khi thi bo so cu, tranh hien so cua noi khac
            putString("air", air)
            putString("place", place)
            putString("lat", lat.toString())
            putString("lon", lon.toString())
            putLong("updatedAt", now)
        }
    }

    /** Thoi tiet cua dia diem da luu, khong ghi vao cache cua vi tri hien tai. Goi tren luong nen. */
    fun preview(place: SavedPlace): Weather =
        parse(download(forecastUrl(place.lat, place.lon)), place.name, System.currentTimeMillis())
            .copy(air = downloadAir(place.lat, place.lon)?.let(::parseAir))

    /** Tim dia danh: dung dich vu cua may, khong ra thi hoi Open-Meteo. Goi tren luong nen. */
    @Suppress("DEPRECATION")
    fun search(query: String): List<SavedPlace> {
        val local = runCatching {
            Geocoder(context, Locale("vi", "VN")).getFromLocationName(query, 5)
        }.getOrNull().orEmpty().filter { it.hasLatitude() && it.hasLongitude() }.map {
            val name = listOfNotNull(it.featureName, it.subAdminArea, it.adminArea, it.countryName)
                .distinct().joinToString(", ")
            SavedPlace(name, it.latitude, it.longitude)
        }
        if (local.isNotEmpty()) return local

        return runCatching {
            val url = "https://geocoding-api.open-meteo.com/v1/search?count=5&language=vi&name=" +
                URLEncoder.encode(query, "UTF-8")
            val results = JSONObject(download(url)).optJSONArray("results") ?: return emptyList()
            (0 until results.length()).map {
                val item = results.getJSONObject(it)
                val name = listOf(item.optString("name"), item.optString("admin1"), item.optString("country"))
                    .filter { part -> part.isNotEmpty() }.distinct().joinToString(", ")
                SavedPlace(name, item.getDouble("latitude"), item.getDouble("longitude"))
            }
        }.onFailure { Log.w("ThoiTiet", "Khong tim duoc dia danh", it) }.getOrDefault(emptyList())
    }

    private fun forecastUrl(lat: Double, lon: Double) = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
            "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            ",apparent_temperature_max,wind_speed_10m_max,uv_index_max,sunrise,sunset" +
            "&timezone=auto&forecast_days=7"

    private fun downloadAir(lat: Double, lon: Double): String? = runCatching {
        download(
            "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$lat&longitude=$lon&current=us_aqi,pm2_5&timezone=auto"
        )
    }.onFailure { Log.w("ThoiTiet", "Khong lay duoc chat luong khong khi", it) }.getOrNull()

    private fun parseAir(json: String): AirQuality? = runCatching {
        val current = JSONObject(json).getJSONObject("current")
        AirQuality(current.getDouble("us_aqi").roundToInt(), current.getDouble("pm2_5").roundToInt())
    }.getOrNull()

    private fun download(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        return try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun placeName(lat: Double, lon: Double): String {
        // Dich vu tra ten thinh thoang loi o lan goi dau, thu them mot lan
        var address: Address? = null
        for (attempt in 1..2) {
            address = runCatching {
                Geocoder(context, Locale("vi", "VN")).getFromLocation(lat, lon, 1)?.firstOrNull()
            }.onFailure { Log.w("ThoiTiet", "Khong tra duoc ten dia diem", it) }.getOrNull()
            if (address != null || attempt == 2) break
            Thread.sleep(1500)
        }
        val district = address?.subAdminArea ?: address?.locality ?: address?.subLocality
        val parts = listOfNotNull(district, address?.adminArea).distinct()
        if (parts.isNotEmpty()) return parts.joinToString(", ")

        // Khong tra duoc: neu van o gan cho cu (khoang 1 km) thi giu ten cu
        val old = savedLocation()
        val oldName = prefs.getString("place", null)
        val near = old != null && abs(old.first - lat) < 0.01 && abs(old.second - lon) < 0.01
        return if (near && oldName != null) oldName else "%.3f, %.3f".format(Locale.US, lat, lon)
    }

    private fun parse(json: String, place: String, updatedAt: Long): Weather {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val daily = root.getJSONObject("daily")

        // Gio dang "yyyy-MM-ddTHH:mm" theo mui gio noi xem, so sanh chuoi la du
        val thisHour = current.getString("time").substring(0, 13)
        val times = hourly.getJSONArray("time")
        val allHours = (0 until times.length())
            .map {
                times.getString(it) to Hour(
                    time = times.getString(it).substring(11, 16),
                    temp = hourly.getJSONArray("temperature_2m").getDouble(it).roundToInt(),
                    code = hourly.getJSONArray("weather_code").getInt(it),
                    isDay = hourly.getJSONArray("is_day").getInt(it) == 1,
                    rain = hourly.getJSONArray("precipitation_probability").optInt(it),
                )
            }
        val hours = allHours.filter { it.first.substring(0, 13) >= thisHour }.take(24).map { it.second }
        val dates = daily.getJSONArray("time")
        val days = (0 until dates.length()).map {
            Day(
                date = dates.getString(it),
                min = daily.getJSONArray("temperature_2m_min").getDouble(it).roundToInt(),
                max = daily.getJSONArray("temperature_2m_max").getDouble(it).roundToInt(),
                code = daily.getJSONArray("weather_code").getInt(it),
                rain = daily.getJSONArray("precipitation_probability_max").optInt(it),
                // opt...: cache luu tu ban cu chua co cac truong nay
                feelsMax = daily.optJSONArray("apparent_temperature_max")?.optDouble(it, 0.0)?.roundToInt() ?: 0,
                wind = daily.optJSONArray("wind_speed_10m_max")?.optDouble(it, 0.0)?.roundToInt() ?: 0,
                uv = daily.optJSONArray("uv_index_max")?.optDouble(it, 0.0)?.roundToInt() ?: 0,
                sunrise = daily.optJSONArray("sunrise")?.optString(it)?.takeLast(5) ?: "--:--",
                sunset = daily.optJSONArray("sunset")?.optString(it)?.takeLast(5) ?: "--:--",
                hours = allHours.filter { hour -> hour.first.startsWith(dates.getString(it)) }.map { hour -> hour.second },
            )
        }
        return Weather(
            place = place,
            updatedAt = updatedAt,
            temp = current.getDouble("temperature_2m").roundToInt(),
            feels = current.getDouble("apparent_temperature").roundToInt(),
            humidity = current.getInt("relative_humidity_2m"),
            wind = current.getDouble("wind_speed_10m").roundToInt(),
            code = current.getInt("weather_code"),
            isDay = current.getInt("is_day") == 1,
            hours = hours,
            days = days,
        )
    }
}
