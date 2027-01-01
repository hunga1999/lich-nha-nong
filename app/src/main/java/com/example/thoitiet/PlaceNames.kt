package com.example.thoitiet

import java.text.Normalizer
import java.util.Locale

/** Ten dia diem: may khong co dich vu dia chi tieng Viet thi tra ve ten khong dau hoac lap. */
object PlaceNames {
    private val provinces = listOf(
        "An Giang", "Bà Rịa - Vũng Tàu", "Bạc Liêu", "Bắc Giang", "Bắc Kạn", "Bắc Ninh", "Bến Tre", "Bình Dương",
        "Bình Định", "Bình Phước", "Bình Thuận", "Cà Mau", "Cao Bằng", "Cần Thơ", "Đà Nẵng", "Đắk Lắk", "Đắk Nông",
        "Điện Biên", "Đồng Nai", "Đồng Tháp", "Gia Lai", "Hà Giang", "Hà Nam", "Hà Nội", "Hà Tĩnh", "Hải Dương",
        "Hải Phòng", "Hậu Giang", "Hòa Bình", "Hồ Chí Minh", "Hưng Yên", "Khánh Hòa", "Kiên Giang", "Kon Tum",
        "Lai Châu", "Lạng Sơn", "Lào Cai", "Lâm Đồng", "Long An", "Nam Định", "Nghệ An", "Ninh Bình", "Ninh Thuận",
        "Phú Thọ", "Phú Yên", "Quảng Bình", "Quảng Nam", "Quảng Ngãi", "Quảng Ninh", "Quảng Trị", "Sóc Trăng",
        "Sơn La", "Tây Ninh", "Thái Bình", "Thái Nguyên", "Thanh Hóa", "Thừa Thiên Huế", "Tiền Giang", "Trà Vinh",
        "Tuyên Quang", "Vĩnh Long", "Vĩnh Phúc", "Yên Bái",
    ).associateBy { key(it) }

    /** Bo dau, khoang trang va chu "tinh", "thanh pho" de so hai cach viet cua cung mot ten. */
    private fun key(name: String) = Normalizer.normalize(name.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
        .replace(Regex("^(tinh|thanh pho|tp\\.?) | (province|city)$"), "")
        .filter { it.isLetterOrDigit() }

    fun accented(name: String) = provinces[key(name)] ?: name

    /** Mot ket qua cua dich vu dia chi; [line] la ca dong dia chi, [road] la ten duong. */
    class Spot(
        val subLocality: String?, val locality: String?, val district: String?, val province: String?,
        val road: String? = null, val line: String? = null,
    )

    private val commune = Regex("^(xã|phường|thị trấn|đặc khu) .+|.+ (ward|commune|township)$", RegexOption.IGNORE_CASE)

    /**
     * Ten ngan nhat co ca xa, phuong. Moi hang may dat ten xa vao mot o khac nhau, co may chi ghi trong dong dia chi
     * hoac o ket qua thu hai, nen phai tim het roi moi lui ve huyen va tinh.
     */
    fun of(spots: List<Spot>): List<String> {
        val province = spots.firstNotNullOfOrNull { it.province?.takeIf(String::isNotBlank) }
        fun tidy(name: String) = Normalizer.normalize(name.trim(), Normalizer.Form.NFC)
        val small = spots.asSequence().flatMap { sequenceOf(it.subLocality, it.locality, it.district) }
            .filterNotNull().map(::tidy).firstOrNull(commune::matches)
            // Pho Xa Dan o Ha Noi cung bat dau bang chu "Xa"
            ?: spots.asSequence().flatMap { spot -> spot.line.orEmpty().split(',').map(::tidy).filter { it != spot.road?.let(::tidy) && it != "Xã Đàn" } }
                .firstOrNull(commune::matches)
        val near = small ?: spots.firstNotNullOfOrNull { spot ->
            listOf(spot.district, spot.locality, spot.subLocality)
                .firstOrNull { !it.isNullOrBlank() && (province == null || key(it) != key(province)) }
        }
        return listOfNotNull(near, province).map { accented(it) }.distinct()
    }

    /** Ghep cac phan cua ten, them dau cho tinh va bo phan lap lai. */
    fun join(parts: List<String?>) =
        parts.filterNotNull().filter { it.isNotBlank() }.distinctBy { key(it) }.joinToString(", ") { accented(it) }
}
