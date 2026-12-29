package com.example.thoitiet

import java.util.Calendar

/** Ngay le va ngay ky niem cua Viet Nam. [dayOff] la ngay duoc nghi theo luat. */
data class Holiday(val name: String, val dayOff: Boolean = false)

object Holidays {
    // Khoa la thang * 100 + ngay
    private val solar = mapOf(
        101 to Holiday("Tết Dương lịch", true),
        203 to Holiday("Thành lập Đảng"),
        214 to Holiday("Lễ Tình nhân"),
        227 to Holiday("Thầy thuốc Việt Nam"),
        308 to Holiday("Quốc tế Phụ nữ"),
        326 to Holiday("Thành lập Đoàn"),
        430 to Holiday("Giải phóng miền Nam", true),
        501 to Holiday("Quốc tế Lao động", true),
        507 to Holiday("Chiến thắng Điện Biên Phủ"),
        519 to Holiday("Sinh nhật Bác Hồ"),
        601 to Holiday("Quốc tế Thiếu nhi"),
        621 to Holiday("Báo chí Cách mạng"),
        628 to Holiday("Gia đình Việt Nam"),
        727 to Holiday("Thương binh Liệt sĩ"),
        819 to Holiday("Cách mạng tháng Tám"),
        902 to Holiday("Quốc khánh", true),
        1010 to Holiday("Giải phóng Thủ đô"),
        1013 to Holiday("Doanh nhân Việt Nam"),
        1020 to Holiday("Phụ nữ Việt Nam"),
        1120 to Holiday("Nhà giáo Việt Nam"),
        1124 to Holiday("Ngày Văn hóa Việt Nam"),
        1222 to Holiday("Quân đội Nhân dân"),
        1224 to Holiday("Lễ Giáng sinh")
    )
    private val lunar = mapOf(
        101 to Holiday("Mùng 1 Tết", true),
        102 to Holiday("Mùng 2 Tết", true),
        103 to Holiday("Mùng 3 Tết", true),
        115 to Holiday("Tết Nguyên tiêu"),
        303 to Holiday("Tết Hàn thực"),
        310 to Holiday("Giỗ Tổ Hùng Vương", true),
        415 to Holiday("Lễ Phật đản"),
        505 to Holiday("Tết Đoan ngọ"),
        715 to Holiday("Lễ Vu lan"),
        815 to Holiday("Tết Trung thu"),
        909 to Holiday("Tết Trùng cửu"),
        1223 to Holiday("Ông Công Ông Táo")
    )

    // Ngay moi duoc nghi, tinh tu nam co hieu luc: 24/11 theo Nghi quyet 28/2026/QH16, 27/7 theo Luat 52/2026/QH16
    private val dayOffSince = mapOf(1124 to 2026, 727 to 2027)

    /** Cac le roi vao ngay duong [date], ngay nghi xep truoc. */
    fun of(date: Calendar): List<Holiday> {
        val found = mutableListOf<Holiday>()
        val key = (date.get(Calendar.MONTH) + 1) * 100 + date.get(Calendar.DAY_OF_MONTH)
        solar[key]?.let { holiday ->
            val since = dayOffSince[key]
            found += if (since != null && date.get(Calendar.YEAR) >= since) holiday.copy(dayOff = true) else holiday
        }
        val today = LunarCalendar.of(date)
        if (!today.leap) {
            lunar[today.month * 100 + today.day]?.let { found += it }
            // Thang Chap co the chi co 29 ngay nen xet ngay mai co phai mung 1 thang Gieng
            val tomorrow = LunarCalendar.of((date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) })
            if (today.month == 12 && tomorrow.day == 1 && tomorrow.month == 1) found += Holiday("Giao thừa", true)
        }
        return found.sortedByDescending { it.dayOff }
    }

    /** Hinh nen theo dip le cua ngay [date] (gom vai ngay truoc va sau), null la ngay thuong. */
    fun wallpaper(date: Calendar): String? {
        val solarKey = (date.get(Calendar.MONTH) + 1) * 100 + date.get(Calendar.DAY_OF_MONTH)
        if (solarKey in 429..501 || solarKey in 901..903) return "national"
        val today = LunarCalendar.of(date)
        // Le am lich lon duoc uu tien hon cac ngay ky niem duong lich
        val lunarKey = if (today.leap) 0 else today.month * 100 + today.day
        when (lunarKey) {
            in 1223..1230, in 101..105 -> return "tet" // tu Ong Cong Ong Tao den mung 5
            in 308..310 -> return "hungking"
            in 714..715 -> return "vulan"
            in 813..815 -> return "midautumn"
        }
        return when (solarKey) {
            1231, 101 -> "newyear"
            213, 214 -> "valentine"
            307, 308, 1019, 1020 -> "women"
            601 -> "children"
            1119, 1120 -> "teacher"
            in 1223..1225 -> "christmas"
            else -> null
        }
    }

    fun names(date: Calendar): String? = of(date).joinToString(", ") { it.name }.ifEmpty { null }
}
