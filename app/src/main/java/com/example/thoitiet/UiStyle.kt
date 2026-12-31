package com.example.thoitiet

/** Kieu giao dien nguoi dung chon, ap dung cho ca app va widget. Thu tu duoc luu lai nen chi them vao cuoi. */
enum class UiStyle(
    val label: String, val card: Int, val pill: Int, val switchTrack: Int, val theme: Int, val skin: Skin? = null
) {
    NORMAL("Bình thường", R.drawable.card_normal, R.drawable.pill_normal, R.drawable.switch_track_normal, R.style.AppTheme),
    CLEAR("Kính trong", R.drawable.card_clear, R.drawable.pill_clear, R.drawable.switch_track_clear, R.style.AppTheme),
    FROST("Kính mờ", R.drawable.card_frost, R.drawable.pill_frost, R.drawable.switch_track_frost, R.style.AppTheme),
    PAPER("Giấy dó", R.drawable.card_normal, R.drawable.pill_normal, R.drawable.switch_track_normal, R.style.AppTheme_Paper, Skin.PAPER),
    SCENE("Toàn cảnh", R.drawable.card_normal, R.drawable.pill_normal, R.drawable.switch_track_normal, R.style.AppTheme_Scene, Skin.SCENE),
    LACQUER("Sơn mài", R.drawable.card_normal, R.drawable.pill_normal, R.drawable.switch_track_normal, R.style.AppTheme_Lacquer, Skin.LACQUER);

    companion object {
        /** Thu tu bay trong Cai dat: ba kieu moi len truoc. */
        val SHOWN = listOf(PAPER, SCENE, LACQUER, NORMAL, CLEAR, FROST)
    }
}
