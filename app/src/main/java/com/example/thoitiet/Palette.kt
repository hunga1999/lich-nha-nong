package com.example.thoitiet

/**
 * Bo mau mac dinh di kem tung hinh nen ve san (ngay le va phong canh), chi dung khi mau chu de "Tu dong".
 * [text] chu chinh, [weekend] thu 7 va chu nhat, [today] vong hom nay,
 * [holiday] so ngay le duoc nghi, [festival] so ngay le thuong.
 */
class Palette(val text: Int, val weekend: Int, val today: Int, val holiday: Int, val festival: Int) {
    /** Nen o ngay can nho, lay theo sac cua chinh buc anh. */
    val event: Int get() = eventFrom(festival, today)

    companion object {
        /**
         * Pha dam mau [base] thanh nen o lich: van sang de chu toi doc ro tren do.
         * Gan sac voi vong hom nay [today] thi xoay sang sac khac cho khoi nham hai ngay.
         */
        fun eventFrom(base: Int, today: Int): Int {
            val hue = hue(base)
            val gap = Math.floorMod((hue - hue(today)).toInt() + 180, 360) - 180
            val turned = if (kotlin.math.abs(gap) < 45) (hue + 200) % 360 else hue
            fun channel(shift: Int): Int {
                val k = (shift + turned / 60) % 6
                return (255 * (1 - 0.5f * minOf(k, 4 - k, 1f).coerceAtLeast(0f))).toInt()
            }
            return 0xFF shl 24 or (channel(5) shl 16) or (channel(3) shl 8) or channel(1)
        }

        private fun hue(color: Int): Float {
            val r = color shr 16 and 255
            val g = color shr 8 and 255
            val b = color and 255
            val top = maxOf(r, g, b)
            val span = (top - minOf(r, g, b)).toFloat()
            return when {
                span == 0f -> 0f
                top == r -> ((g - b) / span * 60 + 360) % 360
                top == g -> (b - r) / span * 60 + 120
                else -> (r - g) / span * 60 + 240
            }
        }

        internal fun of(text: Long, weekend: Long, today: Long, holiday: Long, festival: Long) = Palette(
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
            // Vinh Ha Long: nuoc ngoc, buom nau do
            "halong" to of(0xEFFFF9, 0xFFD98A, 0xFF9B6A, 0xFFB4A2, 0xA8F0E0),
            // Thap Rua: nga voi, hoa phuong
            "turtle" to of(0xFFF9EC, 0xFFC978, 0xFF7F5C, 0xFFB7A8, 0xC4ECC0),
            // Chua Mot Cot: go son va sen hong
            "pagoda" to of(0xFFF3E6, 0xFFD08A, 0xF48FB1, 0xFFAB91, 0xB8E6D0),
            // Hue: ngoi hoang luu ly, troi tim
            "hue" to of(0xFFF0D6, 0xFFD15C, 0xFFC233, 0xFF9E8A, 0xCDE3FF),
            // Hoi An: den long vang
            "hoian" to of(0xFFEBC2, 0xFFC857, 0xFF9F43, 0xFF8A75, 0x9FE6D8),
            // Trang An: xanh nui da
            "trangan" to of(0xF2FFEE, 0xFFE08A, 0xFFB74D, 0xFFB09C, 0xB2EBF2),
            // Sa Pa: lua ruong bac thang
            "sapa" to of(0xFFF3E2, 0xFFDA6A, 0xF5C542, 0xFFB0A0, 0xD4EDA0),
            // Fansipan: binh minh tren bien may
            "fansipan" to of(0xFFF1EA, 0xFFCC80, 0xFF8A65, 0xFFAFC0, 0xB3E5FC),
            // Cau Vang
            "bridge" to of(0xFFF8E6, 0xFFD54F, 0xFFC107, 0xFFAB91, 0xC5E1A5),
            // Mui Ne: cat vang, bien xanh
            "muine" to of(0xFFFBEA, 0xFFD180, 0xFF9800, 0xFFAB91, 0xB3F0FF),
            // Cho noi: trai cay
            "market" to of(0xFFF8E2, 0xFFCF5C, 0xFF8A3D, 0xFF9EAE, 0xC8F2A6),
            // Lua chin
            "paddy" to of(0xFFF6D5, 0xFFD740, 0xFFC400, 0xFFAB91, 0xD7F0A8),
            // Dam sen
            "lotus" to of(0xF0FFF6, 0xFFC1D6, 0xFF80AB, 0xFFB199, 0xA7F0E4),
            // Chieu que: hoang hon
            "buffalo" to of(0xFFEBD0, 0xFFC46B, 0xFF9F43, 0xFF9E9E, 0xBFE3FF),
            // Cong lang: tre xanh, ngoi do
            "gate" to of(0xFFF8E0, 0xFFD66B, 0xFF8A50, 0xFFB0A0, 0xC9F0B0),
        )
    }
}
