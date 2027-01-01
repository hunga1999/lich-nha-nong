package com.example.thoitiet

/** Doi ma thoi tiet WMO cua Open-Meteo sang mo ta, anh va mau nen. */
object WeatherCodes {
    fun text(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Ít mây"
        2 -> "Mây rải rác"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55, 56, 57 -> "Mưa phùn"
        61, 66, 80 -> "Mưa nhỏ"
        63, 81 -> "Mưa vừa"
        65, 67, 82 -> "Mưa to"
        71, 85 -> "Tuyết nhẹ"
        73, 77 -> "Tuyết rơi"
        75, 86 -> "Tuyết dày"
        95, 96, 99 -> "Dông sét"
        else -> "Không rõ"
    }

    /** [paper]: bo bieu tuong dam mau hon, cho nen giay sang. */
    fun icon(code: Int, isDay: Boolean, paper: Boolean = false): Int = when (code) {
        0 -> if (isDay) pick(paper, R.drawable.ic_sunny, R.drawable.ic_sunny_paper) else pick(paper, R.drawable.ic_night, R.drawable.ic_night_paper)
        1, 2 -> if (isDay) pick(paper, R.drawable.ic_partly_day, R.drawable.ic_partly_day_paper)
            else pick(paper, R.drawable.ic_partly_night, R.drawable.ic_partly_night_paper)
        45, 48 -> pick(paper, R.drawable.ic_fog, R.drawable.ic_fog_paper)
        in 51..67, in 80..82 -> pick(paper, R.drawable.ic_rain, R.drawable.ic_rain_paper)
        in 71..77, 85, 86 -> pick(paper, R.drawable.ic_snow, R.drawable.ic_snow_paper)
        in 95..99 -> pick(paper, R.drawable.ic_thunder, R.drawable.ic_thunder_paper)
        else -> pick(paper, R.drawable.ic_cloudy, R.drawable.ic_cloudy_paper)
    }

    private fun pick(paper: Boolean, normal: Int, onPaper: Int) = if (paper) onPaper else normal

    private enum class Sky { DAY, NIGHT, CLOUDY, RAIN }

    private fun sky(code: Int, isDay: Boolean) = when {
        !isDay -> Sky.NIGHT
        code in 51..99 -> Sky.RAIN
        code == 3 || code == 45 || code == 48 -> Sky.CLOUDY
        else -> Sky.DAY
    }

    /** Nen man hinh app: kieu thuong la mau tron, kieu kinh co them cac khoi mau de kinh noi len. */
    fun background(code: Int, isDay: Boolean, style: UiStyle): Int {
        val plain = style == UiStyle.NORMAL
        return when (sky(code, isDay)) {
            Sky.DAY -> if (plain) R.drawable.plain_day else R.drawable.bg_day
            Sky.NIGHT -> if (plain) R.drawable.plain_night else R.drawable.bg_night
            Sky.CLOUDY -> if (plain) R.drawable.plain_cloudy else R.drawable.bg_cloudy
            Sky.RAIN -> if (plain) R.drawable.plain_rain else R.drawable.bg_rain
        }
    }

    fun widgetBackground(code: Int, isDay: Boolean, style: UiStyle): Int {
        val index = sky(code, isDay).ordinal
        return when (style) {
            UiStyle.PAPER -> return R.drawable.widget_paper
            UiStyle.SCENE -> return R.drawable.widget_scene
            UiStyle.LACQUER -> return R.drawable.widget_lacquer
            UiStyle.NORMAL -> intArrayOf(
                R.drawable.widget_normal_day, R.drawable.widget_normal_night,
                R.drawable.widget_normal_cloudy, R.drawable.widget_normal_rain
            )
            UiStyle.CLEAR -> intArrayOf(
                R.drawable.widget_clear_day, R.drawable.widget_clear_night,
                R.drawable.widget_clear_cloudy, R.drawable.widget_clear_rain
            )
            UiStyle.FROST -> intArrayOf(
                R.drawable.widget_frost_day, R.drawable.widget_frost_night,
                R.drawable.widget_frost_cloudy, R.drawable.widget_frost_rain
            )
        }[index]
    }
}
