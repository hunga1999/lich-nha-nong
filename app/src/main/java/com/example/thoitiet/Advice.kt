package com.example.thoitiet

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Loi nhac ngan cho ca ngay, suy tu du bao; viec dang lo nhat xep truoc. */
object Advice {
    private val RAIN_CODES = setOf(61, 63, 65, 66, 67, 80, 81, 82)
    private val HEAVY_CODES = setOf(65, 67, 82)

    // Kich ban loi nhac; {t} la buoi trong ngay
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
    private val HEAT = arrayOf(
        "Trời nóng lắm, nhớ uống nhiều nước và tránh nắng trưa",
        "Nắng gắt đấy, đừng quên bình nước mang theo nha",
        "Nóng quá, làm cốc nước mát rồi hãy làm tiếp nhé",
        "Trời oi bức, mặc đồ thoáng cho dễ chịu bạn nhé",
        "Nắng như đổ lửa, hạn chế ra ngoài từ 11h đến 15h",
        "Trời nóng, để ý ông bà và trẻ nhỏ trong nhà nhé",
        "Nóng thế này, ăn thêm trái cây cho mát người nha",
        "Đừng để điều hoà quá lạnh kẻo sốc nhiệt bạn nhé",
    )
    private val SUN = arrayOf(
        "Nắng to, đội mũ và mặc áo chống nắng nhé",
        "Ra đường nhớ che nắng kẻo rát da nha",
        "Tia UV cao, thoa kem chống nắng rồi hãy đi",
        "Nắng đẹp mà gắt, nhớ đeo kính râm nhé",
        "Nắng lên mạnh, giữ da và mắt cho kỹ bạn nhé",
        "Trời nắng rực, chọn đường có bóng cây mà đi",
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
        "Trời lạnh rồi, mặc ấm vào kẻo ốm bạn nhé",
        "Se lạnh đấy, khoác thêm áo cho ấm nha",
        "Lạnh thế này, ăn gì nóng nóng cho ấm bụng nhé",
        "Trời rét, nhớ đi tất và giữ ấm cổ",
        "Sáng nay lạnh, tắm nước ấm và đừng tắm khuya",
        "Gió lạnh, chạy xe nhớ đeo găng tay nha",
        "Trời lạnh, nhớ hỏi thăm ông bà giữ ấm nhé",
        "Lạnh rồi, pha ấm trà gừng cho cả nhà đi",
    )
    private val GAP = arrayOf(
        "Sáng tối se lạnh, mang theo áo khoác mỏng nhé",
        "Trưa ấm nhưng tối lạnh, nhớ cầm áo khoác nha",
        "Ngày đêm chênh nhiệt, để ý cổ họng bạn nhé",
        "Sáng mát trưa ấm, mặc nhiều lớp cho tiện nha",
        "Thời tiết đỏng đảnh, giữ sức khoẻ bạn nhé",
        "Về muộn thì nhớ khoác áo, tối trời lạnh đấy",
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
        "Không khí hôm nay bụi, đeo khẩu trang giữ sức khoẻ nhé",
        "Bụi mịn nhiều, ra đường nhớ khẩu trang nha",
        "Không khí kém, hôm nay tập thể dục trong nhà thôi",
        "Trời nhiều bụi, đóng bớt cửa sổ bạn nhé",
        "Bụi cao, về nhà nhớ rửa mặt và súc miệng",
        "Không khí không tốt, để trẻ chơi trong nhà nhé",
    )
    private val WIND = arrayOf(
        "Hôm nay gió to, đi đường chậm một chút nhé",
        "Gió hơi mạnh đấy, chạy xe cẩn thận nha",
        "Gió lớn, cài chặt cửa và cất chậu cây trên cao",
        "Gió thổi mạnh, tránh đi dưới biển quảng cáo nhé",
        "Trời lộng gió, phơi đồ nhớ kẹp cho chắc",
        "Gió mạnh, giữ chắc tay lái bạn nhé",
    )
    private val WALK = arrayOf(
        "Không khí trong lành, rảnh thì ra ngoài đi dạo một chút nhé",
        "Hôm nay không khí tốt, đi bộ hít thở cho khoẻ nha",
        "Không khí sạch, mở toang cửa đón gió vào nhà nhé",
        "Trời trong veo, chạy bộ vài vòng thì tuyệt",
        "Không khí đẹp, đưa người thân ra ngoài đi dạo đi",
        "Ít bụi lắm, hôm nay tập ngoài trời được đấy",
        "Không khí mát sạch, hít một hơi thật sâu nhé",
        "Khí trời tốt, đạp xe đi làm thử một hôm xem",
    )
    private val PLAIN = arrayOf(
        "Chúc bạn một ngày bình an nhé",
        "Đi đâu cũng nhớ giữ sức khoẻ bạn nhé",
        "Hôm nay cũng cố gắng vừa sức thôi nha",
        "Nhớ ăn đúng bữa đừng bỏ đói mình nhé",
        "Mong ngày hôm nay nhẹ nhàng với bạn",
        "Làm gì thì làm, nhớ nghỉ ngơi một chút",
        "Chúc bạn gặp toàn chuyện vui hôm nay",
        "Ra đường cẩn thận, về nhà bình an nhé",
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
        // Moi ngay lay cau ke tiep trong kich ban cho do nham chan
        val turn = now.get(Calendar.DAY_OF_YEAR)
        fun say(script: Array<String>) = script[turn % script.size]
        fun say(script: Array<String>, at: Hour) = say(script).replace("{t}", period(at, hour))

        left.firstOrNull { it.code >= 95 }?.let { lines += mark("⛈️", say(THUNDER, it), "🏠") }
        // Chi la suy doan theo suc gio, khong phai ban tin bao chinh thuc
        when {
            day.wind >= 62 -> lines += mark("🌪️", "Gió giật mạnh lắm, hạn chế ra đường và để ý tin bão nhé", "⚠️")
            (tomorrow?.wind ?: 0) >= 62 -> lines += mark("🌪️", "Mai gió rất mạnh, tối nay nhớ xem tin bão nhé", "⚠️")
            day.wind >= 39 -> lines += mark("💨", say(WIND), "🍃")
        }
        left.firstOrNull { it.rain >= 50 || it.code in RAIN_CODES }?.let { first ->
            lines += if (left.any { it.code in HEAVY_CODES }) mark("🌧️", say(HEAVY, first), "☔") else mark("🌦️", say(RAIN, first), "☂️")
        }
        when {
            day.max >= 35 || day.feelsMax >= 38 -> lines += mark("🥵", say(HEAT), "💧")
            day.uv >= 8 && hour < 16 -> lines += mark("😎", say(SUN), "🧴")
        }
        if (tomorrow != null && (tomorrow.max <= day.max - 5 || tomorrow.min <= day.min - 5)) {
            lines += mark("🥶", say(COLDER), "🧣")
        } else if (day.min <= 15) {
            lines += mark("❄️", say(COLD), "🧥")
        } else if (day.max - day.min >= 10) {
            lines += mark("🌡️", say(GAP), "🧥")
        }
        left.firstOrNull { it.code == 45 || it.code == 48 }?.let { lines += mark("🌫️", say(FOG, it), "🚦") }
        if ((weather.air?.aqi ?: 0) > 150) lines += mark("😷", say(DUST), "🏡")

        // Ngay dep troi: khong co gi phai lo, khong mua gio, khong qua nong lanh
        val aqi = weather.air?.aqi
        val wet = left.any { it.rain >= 30 || it.code in RAIN_CODES || it.code >= 95 }
        val pleasant = !wet && day.wind < 39 && day.max in 18..33
        if (lines.isEmpty() && pleasant && (aqi ?: 0) <= 100) {
            lines += NiceDays.pick(now, day.code, day.max)
        }
        if (aqi != null && aqi <= 50 && pleasant && hour in 5..20) lines += mark("🌿", say(WALK), "🚶")

        return lines.ifEmpty { listOf(mark("🍀", say(PLAIN), "💛")) }
    }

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
