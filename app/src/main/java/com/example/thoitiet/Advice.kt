package com.example.thoitiet

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Loi nhac ngan cho ca ngay, suy tu du bao; viec dang lo nhat xep truoc. */
object Advice {
    private val RAIN_CODES = setOf(61, 63, 65, 66, 67, 80, 81, 82)
    private val HEAVY_CODES = setOf(65, 67, 82)
    private val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)

    // Kich ban loi nhac; {t} la buoi trong ngay. Nhom co bon mang con thi xep theo buoi: sang, trua, chieu, toi
    private val THUNDER = arrayOf(
        "{t} có dông sét, bạn ở trong nhà cho an toàn nhé",
        "{t} trời dông, đừng ra chỗ trống bạn nhé",
        "{t} có sấm sét, hạn chế dùng điện thoại ngoài trời",
        "{t} dông đấy, rút phích đồ điện cho yên tâm",
        "{t} trời nổi dông, tránh đứng dưới gốc cây nha",
        "{t} có sét, về nhà sớm được thì về nhé",
        "{t} dông gió, nhớ đóng kín cửa sổ",
        "{t} trời xấu, hoãn việc ngoài trời lại nhé",
    )
    private val HEAVY = arrayOf(
        "{t} mưa to đấy, nhớ mang áo mưa nhé",
        "{t} mưa lớn, đừng để bị ướt bạn nhé",
        "{t} mưa nặng hạt, đi chậm thôi cho an toàn",
        "{t} mưa to, tránh đoạn đường hay ngập nha",
        "{t} mưa như trút, mang thêm đôi dép đi mưa nhé",
        "{t} mưa lớn, cất quần áo đang phơi kẻo ướt",
        "{t} mưa to, đi sớm một chút cho khỏi vội",
        "{t} mưa xối xả, bọc kỹ đồ điện tử bạn nhé",
        "{t} mưa dữ lắm, chờ ngớt rồi hãy đi nha",
    )
    private val RAIN = arrayOf(
        "{t} có mưa, nhớ cầm theo ô nhé",
        "{t} trời mưa, mang theo áo mưa cho chắc nha",
        "{t} có mưa, đường trơn đấy, đi cẩn thận nhé",
        "{t} lất phất mưa, đội mũ kẻo cảm lạnh",
        "{t} mưa rồi, nhớ thu quần áo vào nhé",
        "{t} có mưa, bỏ sẵn cái ô vào túi đi",
        "{t} trời sụt sùi, ra ngoài đừng quên áo mưa",
        "{t} mưa nhẹ, pha cốc trà nóng cho ấm nhé",
        "{t} có mưa, đón con nhớ mang thêm áo mưa nhỏ",
        "{t} mưa, giữ chân khô ráo bạn nhé",
    )
    // Mua vao buoi toi: khong nhac di lam, don con hay phoi do nua
    private val RAIN_NIGHT = arrayOf(
        "{t} có mưa, ra ngoài nhớ cầm theo ô nhé",
        "{t} mưa, đường tối lại trơn, đi chậm thôi nha",
        "{t} có mưa, thu quần áo vào kẻo ướt nhé",
        "{t} mưa rả rích, pha cốc trà nóng cho ấm nhé",
        "{t} có mưa, đóng cửa sổ trước khi ngủ bạn nhé",
    )
    private val SNOW = arrayOf(
        "{t} có tuyết, mặc thật ấm và đi giày chống trơn nhé",
        "{t} tuyết rơi, đường trơn lắm, đi chậm thôi bạn nhé",
        "{t} có tuyết, nhớ quàng khăn và đeo găng tay nha",
        "{t} tuyết rơi, che chắn cho cây và vật nuôi nhé",
        "{t} có tuyết, đi đèo dốc nhớ xem đường trước nha",
    )
    private val HEAT = arrayOf(
        arrayOf(
            "Hôm nay nóng tới {max}°, việc ngoài trời làm sớm cho mát nhé",
            "Nay nắng nóng {max}°, nhớ mang theo bình nước nha",
            "Sáng còn dịu, tranh thủ đi chợ trước khi nắng gắt nhé",
            "Hôm nay oi bức, mặc đồ thoáng cho dễ chịu bạn nhé",
        ),
        arrayOf(
            "Trưa nóng lắm, hạn chế ra ngoài đến 15h nhé",
            "Nắng như đổ lửa, nghỉ trưa chỗ mát bạn nhé",
            "Trưa nay nóng, để ý ông bà và trẻ nhỏ trong nhà nhé",
            "Nóng quá, làm cốc nước mát rồi hãy làm tiếp nhé",
        ),
        arrayOf(
            "Chiều còn nóng, uống thêm nước bạn nhé",
            "Nắng chiều vẫn gắt, đợi dịu bớt rồi hãy ra đồng nhé",
            "Chiều oi, ăn thêm trái cây cho mát người nha",
            "Đừng để điều hoà quá lạnh kẻo sốc nhiệt bạn nhé",
        ),
        arrayOf(
            "Tối còn oi, mở cửa cho thoáng nhà nhé",
            "Tối nóng, đừng tắm đêm kẻo cảm bạn nhé",
            "Tối oi bức, uống đủ nước trước khi ngủ nha",
            "Đêm nóng, đừng để quạt thổi thẳng vào người nhé",
        ),
    )
    private val SUN = arrayOf(
        arrayOf(
            "Lát nữa nắng to, đội mũ và mặc áo chống nắng nhé",
            "Tia UV hôm nay cao, thoa kem chống nắng rồi hãy đi",
            "Sáng ra đường nhớ mang theo kính râm nhé",
            "Hôm nay nắng gắt, chọn đường có bóng cây mà đi",
        ),
        arrayOf(
            "Trưa nắng gắt, tránh ra ngoài lúc này nhé",
            "Nắng trưa rát lắm, nhớ che kín tay và mặt nha",
            "Tia UV đang cao nhất, ở chỗ râm bạn nhé",
        ),
        arrayOf(
            "Nắng chiều còn gắt, ra ngoài nhớ đội mũ nhé",
            "Chiều vẫn nắng rát, che nắng cẩn thận nha",
            "Nắng xiên chói mắt, chạy xe nhớ đeo kính nhé",
        ),
    )
    private val COLDER = arrayOf(
        "Mai trời trở lạnh, lấy sẵn áo ấm từ tối nay nhé",
        "Mai lạnh hơn hẳn đấy, nhớ mặc ấm khi ra ngoài",
        "Mai gió lạnh về, chuẩn bị khăn và áo khoác nha",
        "Mai nhiệt độ giảm sâu, đắp thêm chăn đêm nay nhé",
        "Mai se sắt hơn, nhắc cả nhà mặc ấm với nhé",
        "Mai trời chuyển rét, giữ cổ cho ấm bạn nhé",
        "Mai lạnh đấy, dậy nhớ uống cốc nước ấm",
    )
    private val COLD = arrayOf(
        arrayOf(
            "Sáng nay lạnh, mặc ấm rồi hãy ra đường nhé",
            "Sáng rét, uống cốc nước ấm cho tỉnh người nha",
            "Gió lạnh, chạy xe sớm nhớ đeo găng tay nha",
            "Sáng lạnh, ăn bát gì nóng cho ấm bụng nhé",
        ),
        arrayOf(
            "Trưa vẫn lạnh, ăn món nóng cho ấm bụng nhé",
            "Trưa trời rét, nghỉ trưa nhớ đắp chăn bạn nhé",
            "Trưa còn lạnh, tắm gội lúc này là ấm nhất đấy",
        ),
        arrayOf(
            "Chiều lạnh dần, khoác thêm áo khi về nhé",
            "Chiều rét, nhớ hỏi thăm ông bà giữ ấm nhé",
            "Chiều lạnh, quàng khăn giữ ấm cổ bạn nha",
            "Chiều trở lạnh, pha ấm trà gừng cho cả nhà đi",
        ),
        arrayOf(
            "Tối lạnh, đi tất và đắp chăn ấm bạn nhé",
            "Đêm nay rét, đừng tắm khuya nha",
            "Tối trời lạnh, ngâm chân nước ấm rồi ngủ nhé",
            "Đêm lạnh, đừng đốt than sưởi trong phòng kín nhé",
        ),
    )
    private val GAP = arrayOf(
        arrayOf(
            "Sáng mát trưa ấm, mặc nhiều lớp cho tiện nha",
            "Sáng se lạnh, mang theo áo khoác mỏng nhé",
            "Sáng lạnh nhưng trưa ấm lên, đừng mặc dày quá nhé",
        ),
        arrayOf(
            "Trưa ấm nhưng tối lạnh, đừng cất áo khoác vội nhé",
            "Trưa ấm rồi, cởi bớt áo kẻo ra mồ hôi nha",
            "Ngày đêm chênh nhiệt, để ý cổ họng bạn nhé",
        ),
        arrayOf(
            "Chiều về trời se lại, nhớ cầm áo khoác nha",
            "Về muộn thì nhớ khoác áo, tối trời lạnh đấy",
            "Chiều tối nhiệt độ xuống nhanh, giữ ấm bạn nhé",
        ),
        arrayOf(
            "Đêm lạnh hơn ban ngày nhiều, đắp thêm chăn nhé",
            "Tối se lạnh, ra ngoài khoác thêm áo nha",
            "Gần sáng trời lạnh, đóng bớt cửa sổ bạn nhé",
        ),
    )
    private val FOG = arrayOf(
        "{t} sương mù dày, đi chậm thôi bạn nhé",
        "{t} mù sương, nhớ bật đèn xe nha",
        "{t} sương nhiều, giữ khoảng cách khi chạy xe",
        "{t} tầm nhìn kém, đừng vội vàng nhé",
        "{t} sương giăng, đeo khẩu trang cho ấm mũi",
        "{t} mờ sương, qua đường nhớ nhìn kỹ hai bên",
    )
    private val DUST = arrayOf(
        arrayOf(
            "Sáng nay bụi nhiều, đeo khẩu trang rồi hãy đi nhé",
            "Sáng không khí kém, tập thể dục trong nhà thôi nha",
            "Trời nhiều bụi, khoan mở cửa sổ buổi sáng bạn nhé",
        ),
        arrayOf(
            "Trưa không khí vẫn bụi, ra ngoài nhớ khẩu trang nha",
            "Bụi mịn nhiều, ăn trưa trong nhà cho lành nhé",
            "Không khí không tốt, để trẻ chơi trong nhà nhé",
        ),
        arrayOf(
            "Chiều về nhớ đeo khẩu trang, không khí đang bụi đấy",
            "Bụi cao, về nhà nhớ rửa mặt và súc miệng",
            "Chiều nay không khí kém, hoãn chạy bộ một hôm nhé",
        ),
        arrayOf(
            "Tối không khí còn bụi, đóng cửa sổ khi ngủ nhé",
            "Tối bụi nhiều, rửa mũi bằng nước muối rồi ngủ nha",
            "Không khí tối nay kém, đi dạo để hôm khác bạn nhé",
        ),
    )
    private val WIND = arrayOf(
        arrayOf(
            "Hôm nay gió to, đi đường chậm một chút nhé",
            "Sáng gió mạnh, giữ chắc tay lái bạn nhé",
            "Trời lộng gió, phơi đồ nhớ kẹp cho chắc",
        ),
        arrayOf(
            "Trưa gió lớn, tránh đi dưới biển quảng cáo nhé",
            "Gió đang mạnh, cất chậu cây trên cao xuống nha",
            "Trưa lộng gió, để ý đồ đang phơi nhé",
        ),
        arrayOf(
            "Chiều gió to, chạy xe về cẩn thận nha",
            "Chiều gió mạnh, buộc lại mái bạt, giàn cây nhé",
            "Gió lớn, về nhà nhớ thu đồ đang phơi nha",
        ),
        arrayOf(
            "Tối gió mạnh, cài chặt cửa trước khi ngủ nhé",
            "Đêm nay gió lớn, cất đồ ngoài hiên vào nha",
            "Tối lộng gió, ra ngoài khoác thêm áo bạn nhé",
        ),
    )
    private val WALK = arrayOf(
        arrayOf(
            "Sáng nay không khí trong lành, đi bộ một vòng nhé",
            "Không khí sạch, mở toang cửa đón gió vào nhà nhé",
            "Sáng ít bụi, tập thể dục ngoài trời được đấy",
            "Khí trời tốt, đạp xe đi làm thử một hôm xem",
        ),
        arrayOf(
            "Không khí sạch, ăn trưa xong đi vài bước nhé",
            "Trưa trời trong, ra chỗ có bóng cây hít thở chút nha",
            "Không khí đang tốt, mở cửa cho nhà thoáng nhé",
        ),
        arrayOf(
            "Chiều nay không khí tốt, chạy bộ vài vòng thì tuyệt",
            "Chiều ít bụi, đưa các bé ra ngoài chơi nhé",
            "Không khí chiều sạch, tan làm đi dạo một chút nha",
        ),
        arrayOf(
            "Tối không khí trong lành, đi dạo cho dễ ngủ nhé",
            "Tối ít bụi, mở cửa sổ đón gió mát nha",
            "Không khí tối nay sạch, ra hiên ngồi hóng mát nhé",
        ),
    )
    private val PLAIN = arrayOf(
        arrayOf(
            "Chúc bạn một ngày bình an nhé",
            "Hôm nay cũng cố gắng vừa sức thôi nha",
            "Nhớ ăn sáng rồi hãy đi bạn nhé",
        ),
        arrayOf(
            "Trưa rồi, nhớ ăn đúng bữa đừng bỏ đói mình nhé",
            "Nghỉ trưa một chút cho chiều tỉnh táo nha",
            "Làm gì thì làm, nhớ nghỉ ngơi một chút",
        ),
        arrayOf(
            "Chiều rồi, cố nốt rồi về với gia đình nhé",
            "Chiều nay ra đường cẩn thận, về nhà bình an nhé",
            "Mong buổi chiều nhẹ nhàng với bạn",
        ),
        arrayOf(
            "Tối rồi, nghỉ ngơi cho lại sức bạn nhé",
            "Chúc bạn một buổi tối bình an",
            "Ngủ sớm giữ sức khoẻ bạn nhé",
        ),
    )

    fun today(weather: Weather, now: Calendar = Calendar.getInstance()): List<String> {
        fun key(date: Date) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        val day = weather.days.firstOrNull { it.date == key(now.time) } ?: return emptyList()
        val tomorrowKey = key((now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }.time)
        val tomorrow = weather.days.firstOrNull { it.date == tomorrowKey }
        val hour = now.get(Calendar.HOUR_OF_DAY)
        // Chi xet cac gio con lai cua hom nay
        val left = day.hours.filter { it.time.take(2).toInt() >= hour }
        val lines = mutableListOf<String>()
        val slot = NiceDays.slot(hour)
        // Moi ngay, moi buoi lay cau khac trong kich ban cho do nham chan
        val turn = now.get(Calendar.DAY_OF_YEAR) + slot * 3
        fun say(script: Array<String>) = script[turn % script.size]
        fun say(script: Array<Array<String>>) = say(script[slot]).replace("{max}", "${day.max}")
        fun say(script: Array<String>, at: Hour) = say(script).replace("{t}", period(at, hour))

        left.firstOrNull { it.code >= 95 }?.let { lines += mark("⛈️", say(THUNDER, it), "🏠") }
        // Chi la suy doan theo suc gio, khong phai ban tin bao chinh thuc
        when {
            day.wind >= 62 -> lines += mark("🌪️", "Gió giật mạnh lắm, hạn chế ra đường và để ý tin bão nhé", "⚠️")
            (tomorrow?.wind ?: 0) >= 62 -> lines += mark("🌪️", "Mai gió rất mạnh, tối nay nhớ xem tin bão nhé", "⚠️")
            day.wind >= 39 && (slot < 3 || weather.wind >= 20) -> lines += mark("💨", say(WIND), "🍃")
        }
        // Kha nang mua cua Open-Meteo tinh ca tuyet
        left.firstOrNull { (it.rain >= 50 && !isSnow(it.code)) || it.code in RAIN_CODES }?.let { first ->
            lines += if (left.any { it.code in HEAVY_CODES }) mark("🌧️", say(HEAVY, first), "☔") else mark("🌦️", say(if (first.time.take(2).toInt() >= 18) RAIN_NIGHT else RAIN, first), "☂️")
        }
        left.firstOrNull { isSnow(it.code) }?.let { lines += mark("🌨️", say(SNOW, it), "🧤") }
        // So cao nhat, thap nhat la cua ca ngay: sang thi bao truoc, buoi khac phai con nong hay lanh that moi nhac
        val hot = day.max >= 35 || day.feelsMax >= 38
        when {
            hot && (slot == 0 || weather.feels >= if (slot == 3) 32 else 34) -> lines += mark("🥵", say(HEAT), "💧")
            day.uv >= 8 && hour in 5..15 -> lines += mark("😎", say(SUN), "🧴")
        }
        if (tomorrow != null && (tomorrow.max <= day.max - 5 || tomorrow.min <= day.min - 5)) {
            lines += mark("🥶", say(COLDER), "🧣")
        } else if (day.min <= 15 && (slot == 0 || weather.temp <= 20)) {
            lines += mark("❄️", say(COLD), "🧥")
        } else if (day.max - day.min >= 10) {
            lines += mark("🌡️", say(GAP), "🧥")
        }
        left.firstOrNull { it.code == 45 || it.code == 48 }?.let { lines += mark("🌫️", say(FOG, it), "🚦") }
        if ((weather.air?.aqi ?: 0) > 150) lines += mark("😷", say(DUST), "🏡")

        // Ngay dep troi: khong co gi phai lo, khong mua gio, khong qua nong lanh
        val aqi = weather.air?.aqi
        val wet = left.any { it.rain >= 30 || it.code in RAIN_CODES || isSnow(it.code) || it.code >= 95 }
        val pleasant = !wet && day.wind < 39 && day.max in 18..33
        if (lines.isEmpty() && pleasant && (aqi ?: 0) <= 100) {
            lines += NiceDays.pick(now, day.code, day.max)
        }
        if (aqi != null && aqi <= 50 && pleasant && hour in 5..20) lines += mark("🌿", say(WALK), "🚶")

        return lines.ifEmpty { listOf(mark("🍀", say(PLAIN), "💛")) }
    }

    fun isSnow(code: Int) = code in SNOW_CODES

    private fun mark(before: String, text: String, after: String) = "$before $text $after"

    private fun period(item: Hour, now: Int): String {
        val hour = item.time.take(2).toInt()
        return when {
            hour == now -> "Lúc này"
            hour < 5 -> "Rạng sáng"
            hour < 11 -> "Sáng nay"
            hour < 13 -> "Trưa nay"
            hour < 18 -> "Chiều nay"
            else -> "Tối nay"
        }
    }
}
