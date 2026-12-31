package com.example.thoitiet

import java.util.Calendar

/** Cho app thu (src/thu) thay du lieu mang va gio; app chinh khong bao gio dat cac gia tri nay. */
internal object Testing {
    /** Nhan dia chi API, tra ve JSON gia; null la goi mang that. */
    @Volatile var api: ((String) -> String?)? = null
    /** Gio dung de chon anh sang, trang va cau vong. */
    @Volatile var hour: Int? = null
    @Volatile var lunarDay: Int? = null

    fun clock(): Calendar = Calendar.getInstance().apply {
        hour?.let { set(Calendar.HOUR_OF_DAY, it); set(Calendar.MINUTE, 0) }
    }
}
