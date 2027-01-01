package com.example.thoitiet

import java.util.Calendar

/** Cho app thu (src/thu) thay du lieu mang va gio; app chinh khong bao gio dat cac gia tri nay. */
internal object Testing {
    /** Nhan dia chi API, tra ve JSON gia; null la goi mang that. */
    @Volatile var api: ((String) -> String?)? = null
    /** Gio dung de chon anh sang, trang va cau vong. */
    @Volatile var hour: Int? = null
    @Volatile var month: Int? = null
    /** Moc bat dau tua nhanh, mot ngay troi het trong 72 giay; null la gio that. */
    @Volatile var fast: Long? = null
    /** Moc bat dau tua ca thang am, moi dem 2 giay; null la khong tua. */
    @Volatile var monthly: Long? = null
    /** Nhat thuc, nguyet thuc gia. */
    @Volatile var shade: (() -> Eclipse.Shade?)? = null
    @Volatile private var day: Int? = null

    var lunarDay: Int?
        get() = night() ?: day?.let { if (fast != null && clock().get(Calendar.HOUR_OF_DAY) < 12) it + 1 else it }
        set(value) { day = value }

    private fun night() = monthly?.let { ((System.currentTimeMillis() - it) / 2000 % 30).toInt() + 1 }

    val active get() = hour != null || fast != null || monthly != null

    /** Cach may mili giay thi tinh lai cho dung cua mat troi, mat trang. */
    val tick get() = if (fast != null || shade != null) 50L else if (monthly != null) 250L else 60_000L

    fun clock(): Calendar = Calendar.getInstance().apply {
        month?.let { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.MONTH, it - 1) }
        hour?.let { set(Calendar.HOUR_OF_DAY, it); set(Calendar.MINUTE, 0) }
        // Nua dau thang trang co luc chap toi, nua sau co luc gan sang
        night()?.let { set(Calendar.HOUR_OF_DAY, if (it <= 15) 19 else 4); set(Calendar.MINUTE, 0) }
        fast?.let {
            val minutes = (5 * 60 + (System.currentTimeMillis() - it) / 50) % (24 * 60)
            set(Calendar.HOUR_OF_DAY, (minutes / 60).toInt())
            set(Calendar.MINUTE, (minutes % 60).toInt())
        }
    }
}
