package com.example.thoitiet

/**
 * Bo mau mac dinh di kem tung hinh nen ngay le, chi dung khi mau chu de "Tu dong".
 * [text] chu chinh, [weekend] thu 7 va chu nhat, [today] vong hom nay,
 * [holiday] so ngay le duoc nghi, [festival] so ngay le thuong.
 */
class Palette(val text: Int, val weekend: Int, val today: Int, val holiday: Int, val festival: Int) {
    companion object {
        private fun of(text: Long, weekend: Long, today: Long, holiday: Long, festival: Long) = Palette(
            argb(text), argb(weekend), argb(today), argb(holiday), argb(festival)
        )

        private fun argb(rgb: Long) = (0xFF000000L or rgb).toInt()

        val holidays: Map<String, Palette> = mapOf(
            // Do tham, long den va hoa mai: kem vang, vang mai
            "tet" to of(0xFFF1C1, 0xFFD54F, 0xFFC93C, 0xFFAB91, 0xB2EBF2),
            // Trong dong nau: vang dong
            "hungking" to of(0xFBE3B0, 0xF0BC5A, 0xE9B44C, 0xFFAB91, 0xC5E1A5),
            // Co do sao vang
            "national" to of(0xFFF3C4, 0xFFD83D, 0xFFD83D, 0xFFC1CC, 0xB3E5FC),
            // Dem trang: vang trang, cam long den
            "midautumn" to of(0xFFF0C2, 0xFFB74D, 0xFFE08A, 0xFF9E80, 0x9FE8FF),
            // Phao hoa tren nen dem
            "newyear" to of(0xE3F2FF, 0xFFD166, 0x7FD8FF, 0xFF8FA3, 0xB9F6CA),
            "valentine" to of(0xFFE4EC, 0xFF9EBB, 0xFF5C8A, 0xFFD1DC, 0xFFE082),
            "women" to of(0xFFF0F6, 0xFFE08A, 0xFF8FB8, 0xFFD0A8, 0xC9F0FF),
            // Troi xanh va bong bay
            "children" to of(0xFFFFFF, 0xFFF176, 0xFF7043, 0xFFCDD2, 0xE8F5E9),
            // Sen va hoa dang
            "vulan" to of(0xFFE9E0, 0xF8A5C2, 0xF48FB1, 0xFFB199, 0x9FE3D6),
            // Bang xanh, trang giay
            "teacher" to of(0xF4F8E8, 0xFFD98A, 0xFFC857, 0xFF9E8A, 0xA7F0E4),
            // Tuyet, cay thong, qua chau do
            "christmas" to of(0xF1F8FF, 0xFF8A80, 0xE53935, 0xFFD54F, 0xA5D6A7),
        )
    }
}
