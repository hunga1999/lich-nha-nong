package com.example.thoitiet

/** Kieu giao dien nguoi dung chon, ap dung cho ca app va widget. */
enum class UiStyle(val card: Int, val pill: Int, val switchTrack: Int) {
    NORMAL(R.drawable.card_normal, R.drawable.pill_normal, R.drawable.switch_track_normal),
    CLEAR(R.drawable.card_clear, R.drawable.pill_clear, R.drawable.switch_track_clear),
    FROST(R.drawable.card_frost, R.drawable.pill_frost, R.drawable.switch_track_frost),
}
