package com.example.thoitiet

import java.util.Calendar

/** Cac muc cua lich van nien in tren to lich bloc. Theo lich xua, chi de tham khao. */
data class Almanac(
    val dayName: String,
    val monthName: String,
    val element: String,
    /** Mot trong muoi hai truc, vi du "Kiến". */
    val officer: String,
    val lucky: Boolean,
    /** Than truc ngay, vi du "Thanh Long". */
    val god: String,
    /** Ba tuoi hop voi ngay: hai tuoi tam hop va mot tuoi luc hop. */
    val friends: String,
    val clash: String,
    val joyGod: String,
    val wealthGod: String,
    val good: String,
    val bad: String,
) {
    companion object {
        private val OFFICERS = arrayOf("Kiến", "Trừ", "Mãn", "Bình", "Định", "Chấp", "Phá", "Nguy", "Thành", "Thu", "Khai", "Bế")

        // Viec nen lam va nen tranh, theo thu tu cua OFFICERS
        private val GOOD = arrayOf(
            "xuất hành, khai trương", "dọn dẹp, chữa bệnh", "cầu tài, cúng lễ", "sửa nhà, làm đường",
            "cưới hỏi, mua gia súc", "trồng trọt, xây dựng", "phá dỡ, chữa bệnh", "cúng lễ, kê giường",
            "khai trương, cưới hỏi", "thu hoạch, cất lúa", "gieo trồng, động thổ", "đắp bờ, làm chuồng",
        )
        private val BAD = arrayOf(
            "động thổ, đào giếng", "cưới hỏi, đi xa", "chôn cất, kiện tụng", "đào ao, khơi mương",
            "kiện tụng, đi xa", "chuyển nhà, xuất kho", "cưới hỏi, khai trương", "đi thuyền, trèo cao",
            "kiện tụng, tranh cãi", "chôn cất, xuất hành", "chôn cất", "khai trương, đi xa",
        )

        // Nap am cua sau muoi hoa giap, hai ngay lien nhau chung mot ten
        private val ELEMENTS = arrayOf(
            "Hải Trung Kim", "Lư Trung Hỏa", "Đại Lâm Mộc", "Lộ Bàng Thổ", "Kiếm Phong Kim", "Sơn Đầu Hỏa",
            "Giản Hạ Thủy", "Thành Đầu Thổ", "Bạch Lạp Kim", "Dương Liễu Mộc", "Tuyền Trung Thủy", "Ốc Thượng Thổ",
            "Tích Lịch Hỏa", "Tùng Bách Mộc", "Trường Lưu Thủy", "Sa Trung Kim", "Sơn Hạ Hỏa", "Bình Địa Mộc",
            "Bích Thượng Thổ", "Kim Bạch Kim", "Phú Đăng Hỏa", "Thiên Hà Thủy", "Đại Trạch Thổ", "Thoa Xuyến Kim",
            "Tang Đố Mộc", "Đại Khê Thủy", "Sa Trung Thổ", "Thiên Thượng Hỏa", "Thạch Lựu Mộc", "Đại Hải Thủy",
        )

        // Huong xuat hanh theo can cua ngay, thu tu Giap..Quy
        private val JOY = arrayOf(
            "Đông Bắc", "Tây Bắc", "Tây Nam", "Nam", "Đông Nam", "Đông Bắc", "Tây Bắc", "Tây Nam", "Nam", "Đông Nam",
        )
        private val WEALTH = arrayOf(
            "Đông Nam", "Đông Nam", "Đông", "Đông", "Bắc", "Nam", "Tây Nam", "Tây Nam", "Tây", "Tây Bắc",
        )

        /** Sau vi tri hoang dao trong vong muoi hai than, tinh tu Thanh Long. */
        private val LUCKY_GODS = setOf(0, 1, 4, 5, 7, 10)

        private val GODS = arrayOf(
            "Thanh Long", "Minh Đường", "Thiên Hình", "Chu Tước", "Kim Quỹ", "Bảo Quang",
            "Bạch Hổ", "Ngọc Đường", "Thiên Lao", "Nguyên Vũ", "Tư Mệnh", "Câu Trận",
        )

        /** Can chi cua gio Ty, gio dau ngay: ngay Giap, Ky mo bang Giap Ty; At, Canh bang Binh Ty... */
        fun firstHour(dayName: String): String =
            "${LunarDate.CAN[LunarDate.CAN.indexOf(dayName.substringBefore(' ')) % 5 * 2]} Tý"

        fun of(date: Calendar): Almanac {
            val day = date.get(Calendar.DAY_OF_MONTH)
            val month = date.get(Calendar.MONTH) + 1
            val year = date.get(Calendar.YEAR)
            val dayName = LunarCalendar.dayName(day, month, year)
            val (canName, chiName) = dayName.split(' ')
            val can = LunarDate.CAN.indexOf(canName)
            val chi = LunarDate.CHI.indexOf(chiName)
            // Cap can chi trong vong 60: so duy nhat chia 10 du can, chia 12 du chi
            val cycle = (0 until 60).first { it % 10 == can && it % 12 == chi }
            val officer = (chi - LunarCalendar.termMonth(date) + 12) % 12
            val lunar = LunarCalendar.of(date)
            // Thanh Long khoi o Ty (thang 1, 7), Dan (2, 8), Thin (3, 9)...
            val dragon = (lunar.month - 1) % 6 * 2
            return Almanac(
                dayName = dayName,
                monthName = "${LunarDate.CAN[(lunar.year * 12 + lunar.month + 3) % 10]} ${LunarDate.CHI[(lunar.month + 1) % 12]}",
                element = ELEMENTS[cycle / 2],
                officer = OFFICERS[officer],
                lucky = (chi - dragon + 12) % 12 in LUCKY_GODS,
                god = GODS[(chi - dragon + 12) % 12],
                friends = listOf((chi + 4) % 12, (chi + 8) % 12, (13 - chi) % 12).joinToString(", ") { LunarDate.CHI[it] },
                clash = LunarDate.CHI[(chi + 6) % 12],
                joyGod = JOY[can],
                wealthGod = WEALTH[can],
                good = GOOD[officer],
                bad = BAD[officer],
            )
        }
    }
}

/** Vai dieu tinh thang tu ngay thang: trang, thang du thieu. */
object DayFacts {
    /** So ngay cua thang am chua ngay nay: 30 la thang du, 29 la thang thieu. */
    fun lunarMonthDays(date: Calendar): Int {
        val end = date.clone() as Calendar
        end.add(Calendar.DAY_OF_YEAR, 30 - LunarCalendar.of(date).day)
        return if (LunarCalendar.of(end).day == 30) 30 else 29
    }

    fun moon(lunarDay: Int) = when (lunarDay) {
        1 -> "Trăng non"
        in 2..6 -> "Trăng lưỡi liềm"
        in 7..9 -> "Trăng thượng huyền"
        in 10..13 -> "Trăng gần tròn"
        in 14..16 -> "Trăng tròn"
        in 17..20 -> "Trăng khuyết dần"
        in 21..23 -> "Trăng hạ huyền"
        else -> "Trăng tàn"
    }
}

/** Ngay nay nam xua: chi ghi cac moc lon, ngay khong co moc thi bo trong. */
object History {
    // Khoa la thang * 100 + ngay
    private val EVENTS = mapOf(
        106 to "1946: Tổng tuyển cử bầu Quốc hội đầu tiên",
        127 to "1973: Ký Hiệp định Paris",
        203 to "1930: Thành lập Đảng Cộng sản Việt Nam",
        430 to "1975: Giải phóng miền Nam, thống nhất đất nước",
        507 to "1954: Chiến thắng Điện Biên Phủ",
        519 to "1890: Ngày sinh Chủ tịch Hồ Chí Minh",
        605 to "1911: Bác Hồ ra đi tìm đường cứu nước",
        819 to "1945: Cách mạng tháng Tám thành công ở Hà Nội",
        902 to "1945: Bác Hồ đọc Tuyên ngôn Độc lập",
        1010 to "1954: Giải phóng Thủ đô",
        1219 to "1946: Toàn quốc kháng chiến",
        1222 to "1944: Thành lập Quân đội Nhân dân Việt Nam",
    )

    fun of(date: Calendar): String? = EVENTS[(date.get(Calendar.MONTH) + 1) * 100 + date.get(Calendar.DAY_OF_MONTH)]
}
