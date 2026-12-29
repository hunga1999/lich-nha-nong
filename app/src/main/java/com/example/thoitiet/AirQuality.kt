package com.example.thoitiet

/** Chi so chat luong khong khi theo thang US AQI. */
data class AirQuality(val aqi: Int, val pm25: Int) {
    val level: String
        get() = when {
            aqi <= 50 -> "Tốt"
            aqi <= 100 -> "Trung bình"
            aqi <= 150 -> "Kém với người nhạy cảm"
            aqi <= 200 -> "Xấu"
            aqi <= 300 -> "Rất xấu"
            else -> "Nguy hại"
        }

    val color: Int
        get() = when {
            aqi <= 50 -> 0xFF8CF29A.toInt()
            aqi <= 100 -> 0xFFFFE566.toInt()
            aqi <= 150 -> 0xFFFFB866.toInt()
            aqi <= 200 -> 0xFFFF8A80.toInt()
            else -> 0xFFE1A6FF.toInt()
        }

    val advice: String
        get() = when {
            aqi <= 50 -> "Không khí sạch, thoải mái ra ngoài."
            aqi <= 100 -> "Chấp nhận được; người nhạy cảm nên để ý."
            aqi <= 150 -> "Trẻ em, người già, người bệnh hô hấp nên hạn chế ở ngoài lâu."
            aqi <= 200 -> "Nên đeo khẩu trang lọc bụi mịn khi ra ngoài."
            else -> "Hạn chế ra ngoài, đóng cửa sổ."
        }
}
