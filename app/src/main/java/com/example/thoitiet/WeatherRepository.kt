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
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

data class Hour(
    val time: String, val temp: Int, val code: Int, val isDay: Boolean, val rain: Int,
    /** Nhiet do chua lam tron, de ve duong bieu do khong bi gay bac. */
    val exact: Float = temp.toFloat(),
)
data class Day(
    val date: String, val min: Int, val max: Int, val code: Int, val rain: Int,
    val feelsMax: Int, val wind: Int, val uv: Int, val sunrise: String, val sunset: String,
    val hours: List<Hour>,
)
/** Gio trang moc, lan trong ngay "HH:mm" (co ngay khong moc hoac khong lan) va pha luc giua trua, 0.5 la ram. */
data class MoonDay(val rise: String?, val set: String?, val phase: Float)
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
    /** So do da cu: nhiet do, troi mua nang... lay theo du bao da luu cho gio hien tai. */
    val isForecast: Boolean = false,
    /** Troi dang tanh nhung mot hai gio vua roi co mua. */
    val justRained: Boolean = false,
    /** Gio giat km/h luc do; 0 neu du lieu cu khong co hoac so do da cu. */
    val gust: Int = 0,
    /** Trang tu hom nay tro di; rong neu du lieu do ban cu luu. */
    val moons: List<MoonDay> = emptyList(),
) {
    /** Du bao da luu khong con ngay gio nao tu hien tai tro di. */
    val expired: Boolean get() = days.isEmpty() || hours.isEmpty()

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

    /** Nguoi moi cai thi bat dau bang kieu Giay do; ai dang dung ban cu thi giu nguyen kieu dang thay. */
    fun settleStyle() {
        if (!prefs.contains("style")) style = if (prefs.all.isEmpty()) UiStyle.PAPER else UiStyle.CLEAR
    }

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

    /**
     * Mau nen cua ngay can nho, le lon (duoc nghi) va le thuong tren lich; 0 la mac dinh:
     * ngay can nho to mau [Wallpaper.eventColor], ngay le khong to nen.
     */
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

    /** Thoi tiet vi tri hien tai; null khi chua co hoac du bao da het han. */
    fun cached(): Weather? = latest()?.takeUnless { it.expired }

    /** Nhu [cached] nhung van tra ve khi du bao da het, de man hinh noi ro cho nguoi dung. */
    fun latest(): Weather? {
        val json = prefs.getString("json", null) ?: return null
        return memoized(
            "current", json, PlaceNames.join(prefs.getString("place", "")!!.split(", ")), prefs.getLong("updatedAt", 0),
            prefs.getString("air", null)
        )
    }

    /** Lan tai gan nhat cua dia diem da luu, dung khi mat mang. */
    fun cachedPreview(place: SavedPlace): Weather? {
        val json = previews.getString("${place.name}.json", null) ?: return null
        return memoized(
            "place:${place.name}", json, place.name, previews.getLong("${place.name}.at", 0),
            previews.getString("${place.name}.air", null)
        )
    }

    fun forgetPreview(place: SavedPlace) = previews.edit {
        listOf("json", "air", "at").forEach { remove("${place.name}.$it") }
    }

    /** Giai ma JSON ton thoi gian nen giu lai ket qua; khoa doi theo lan tai va moi 15 phut (qua gio moi). */
    private fun memoized(source: String, json: String, place: String, updatedAt: Long, air: String?): Weather? {
        val now = System.currentTimeMillis()
        val key = "$updatedAt/${now / QUARTER}/${now - updatedAt > STALE}/${TimeZone.getDefault().id}/$place"
        memo[source]?.let { if (it.first == key) return it.second }
        return runCatching {
            val weather = parse(json, place, updatedAt, now)
            // Chat luong khong khi khong co du bao, so cu thi bo
            if (weather.isForecast) weather else weather.copy(air = air?.let(::parseAir))
        }.getOrNull()?.also { memo[source] = key to it }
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
    fun preview(place: SavedPlace): Weather {
        val body = download(forecastUrl(place.lat, place.lon))
        val now = System.currentTimeMillis()
        val weather = parse(body, place.name, now) // du lieu loi thi nem ra, giu nguyen ban luu cu
        val air = downloadAir(place.lat, place.lon)
        previews.edit {
            putString("${place.name}.json", body)
            putString("${place.name}.air", air)
            putLong("${place.name}.at", now)
        }
        return weather.copy(air = air?.let(::parseAir))
    }

    /**
     * Tim dia danh: dung dich vu cua may, khong ra thi hoi Open-Meteo. Goi tren luong nen.
     * Danh sach rong la khong co noi nao ten nhu vay; mat mang thi nem loi.
     */
    @Suppress("DEPRECATION")
    fun search(query: String): List<SavedPlace> {
        // Bo tim dia chi cua mot so may (may noi dia Trung Quoc) tra ve dia danh nuoc khac: uu tien Viet Nam
        val online = runCatching { searchOnline(query, "&countryCode=VN") }
        online.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        val local = runCatching {
            Geocoder(context, Locale("vi", "VN")).getFromLocationName(query, 5)
        }.getOrNull().orEmpty()
            .filter { it.hasLatitude() && it.hasLongitude() && it.countryCode == "VN" }
            .map {
                val name = PlaceNames.join(listOf(it.featureName, it.subAdminArea, it.adminArea))
                SavedPlace(name, it.latitude, it.longitude)
            }
        if (local.isNotEmpty()) return local
        online.getOrThrow() // mat mang thi bao mat mang, khong bao "khong tim thay"
        return searchOnline(query, "")
    }

    private fun searchOnline(query: String, filter: String): List<SavedPlace> {
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=5&language=vi$filter&name=" +
            URLEncoder.encode(query, "UTF-8")
        val results = JSONObject(download(url)).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map {
            val item = results.getJSONObject(it)
            val country = item.optString("country").takeIf { item.optString("country_code") != "VN" }
            val name = PlaceNames.join(listOf(item.optString("name"), item.optString("admin1"), country))
            SavedPlace(name, item.getDouble("latitude"), item.getDouble("longitude"))
        }
    }

    private fun forecastUrl(lat: Double, lon: Double) = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_gusts_10m" +
            "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
            ",relative_humidity_2m,apparent_temperature,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            ",apparent_temperature_max,wind_speed_10m_max,uv_index_max,sunrise,sunset,moonrise,moonset,moon_phase" +
            "&timezone=auto&forecast_days=10" // 10 ngay: mat mang vai hom van du 7 ngay toi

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
        Testing.api?.invoke(url)?.let { return it }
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
        var found: List<Address>? = null
        for (attempt in 1..2) {
            found = runCatching {
                Geocoder(context, Locale("vi", "VN")).getFromLocation(lat, lon, 5)?.takeIf { it.isNotEmpty() }
            }.onFailure { Log.w("ThoiTiet", "Khong tra duoc ten dia diem", it) }.getOrNull()
            if (found != null || attempt == 2) break
            Thread.sleep(1500)
        }
        val parts = PlaceNames.of(found.orEmpty().map {
            PlaceNames.Spot(it.subLocality, it.locality, it.subAdminArea, it.adminArea, it.thoroughfare, it.getAddressLine(0))
        })
        if (parts.isNotEmpty()) return parts.joinToString(", ")

        // Khong tra duoc: neu van o gan cho cu (khoang 1 km) thi giu ten cu
        val old = savedLocation()
        // Ban cu luu toa do lam ten khi khong tra duoc, khong dung lai
        val oldName = prefs.getString("place", null)?.takeUnless { Regex("[-\\d., ]+").matches(it) }
        val near = old != null && abs(old.first - lat) < 0.01 && abs(old.second - lon) < 0.01
        return if (near && oldName != null) oldName else "Vị trí của tôi"
    }

    private fun parse(json: String, place: String, updatedAt: Long, now: Long = System.currentTimeMillis()): Weather {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val daily = root.getJSONObject("daily")

        // Gio dang "yyyy-MM-ddTHH:mm" theo mui gio noi xem, so sanh chuoi la du.
        // Gio hien tai tinh tu dong ho may (khong lay trong du lieu) de du lieu cu tu bo ngay gio da qua.
        val offset = if (root.has("utc_offset_seconds")) root.getInt("utc_offset_seconds") * 1000L
            else TimeZone.getDefault().getOffset(now).toLong()
        val thisHour = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(now + offset))
        val today = thisHour.substring(0, 10)
        val times = hourly.getJSONArray("time")
        val allHours = (0 until times.length())
            .map {
                times.getString(it) to Hour(
                    time = times.getString(it).substring(11, 16),
                    temp = hourly.getJSONArray("temperature_2m").getDouble(it).roundToInt(),
                    code = hourly.getJSONArray("weather_code").getInt(it),
                    isDay = hourly.getJSONArray("is_day").getInt(it) == 1,
                    rain = hourly.getJSONArray("precipitation_probability").optInt(it),
                    exact = hourly.getJSONArray("temperature_2m").getDouble(it).toFloat(),
                )
            }
        val first = allHours.indexOfFirst { it.first.substring(0, 13) >= thisHour }
        val hours = if (first < 0) emptyList() else allHours.drop(first).take(24).map { it.second }
        val dates = daily.getJSONArray("time")
        val days = (0 until dates.length()).filter { dates.getString(it) >= today }.map {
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

        val phases = daily.optJSONArray("moon_phase")
        fun moonTime(name: String, index: Int) = daily.optJSONArray(name)?.takeUnless { it.isNull(index) }?.optString(index)?.takeLast(5)
        val moons = if (phases == null) emptyList() else (0 until dates.length())
            .filter { dates.getString(it) >= today && !phases.isNull(it) }
            .map { MoonDay(moonTime("moonrise", it), moonTime("moonset", it), phases.getDouble(it).toFloat()) }

        // So do cu qua thi thay bang du bao cua gio nay
        val forecast = now - updatedAt > STALE
        val hourNow = if (forecast) hours.firstOrNull() else null
        fun reading(name: String): Double {
            val value = if (hourNow == null) Double.NaN else hourly.optJSONArray(name)?.optDouble(first) ?: Double.NaN
            // Cache ban cu chua co do am, gio theo gio: dung so do luc tai
            return if (value.isNaN()) current.getDouble(name) else value
        }
        val code = hourNow?.code ?: current.getInt("weather_code")
        val before = if (first < 0) emptyList() else allHours.subList(maxOf(0, first - 2), first + 1)
        return Weather(
            place = place,
            updatedAt = updatedAt,
            temp = hourNow?.temp ?: current.getDouble("temperature_2m").roundToInt(),
            feels = reading("apparent_temperature").roundToInt(),
            humidity = reading("relative_humidity_2m").roundToInt(),
            wind = reading("wind_speed_10m").roundToInt(),
            code = code,
            isDay = hourNow?.isDay ?: (current.getInt("is_day") == 1),
            hours = hours,
            days = days,
            moons = moons,
            isForecast = forecast,
            gust = if (forecast) 0 else current.optDouble("wind_gusts_10m", 0.0).let { if (it.isNaN()) 0 else it.roundToInt() },
            justRained = !Sky.isWet(code) && before.any { Sky.isWet(it.second.code) },
        )
    }

    private val previews by lazy { context.getSharedPreferences("previews", Context.MODE_PRIVATE) }

    companion object {
        /** Qua 3 tieng thi khong coi la so do truc tiep nua. */
        private const val STALE = 3 * 60 * 60 * 1000L
        private const val QUARTER = 15 * 60 * 1000L
        private val memo = ConcurrentHashMap<String, Pair<String, Weather>>()
    }
}
