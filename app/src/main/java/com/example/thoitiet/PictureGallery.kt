package com.example.thoitiet

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bang chon hinh nen trong kho tranh cua lich bloc. */
internal class PictureGallery(private val activity: Activity, private val scope: CoroutineScope) {
    // Chi giu khoang bon man hinh anh thu nho
    private val thumbnails = LruCache<Int, Bitmap>(60)

    fun show(selected: String, pick: (String) -> Unit) {
        val grid = LayoutInflater.from(activity).inflate(R.layout.dialog_gallery, null) as GridView
        // Xep theo ten cho de tim
        val order = NAMES.indices.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale("vi"))) { NAMES[it] })
        grid.adapter = Adapter(order, selected)
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Kho ảnh Việt Nam")
            .setView(grid)
            .setNegativeButton("Đóng", null)
            .show()
            .themed()
        grid.setOnItemClickListener { _, _, position, _ ->
            dialog.dismiss()
            pick(Wallpaper.tearKey(order[position]))
        }
        order.indexOfFirst { Wallpaper.tearKey(it) == selected }.takeIf { it > 0 }?.let { grid.setSelection(it) }
    }

    private inner class Adapter(private val order: List<Int>, private val selected: String) : BaseAdapter() {
        override fun getCount() = order.size
        override fun getItem(position: Int) = order[position]
        override fun getItemId(position: Int) = order[position].toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(activity).inflate(R.layout.item_picture, parent, false)
            val index = order[position]
            val image = view.findViewById<ImageView>(R.id.picture)
            image.clipToOutline = true
            image.foreground = if (Wallpaper.tearKey(index) == selected) activity.getDrawable(R.drawable.wall_selected) else null
            view.findViewById<TextView>(R.id.pictureName).text = NAMES[index]
            load(image, TearPhotos.ALL[index])
            return view
        }
    }

    private fun load(view: ImageView, id: Int) {
        // O duoc dung lai khi cuon: bo viec nap anh cu de khong hien nham anh
        (view.tag as? Job)?.cancel()
        view.tag = null
        thumbnails[id]?.let { return view.setImageBitmap(it) }
        view.setImageDrawable(null)
        view.tag = scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(activity.resources, id, BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = 3
                    inPreferredConfig = Bitmap.Config.RGB_565
                })
            } ?: return@launch
            thumbnails.put(id, bitmap)
            view.setImageBitmap(bitmap)
        }
    }

    companion object {
        /** Ten tung tranh, cung thu tu voi [TearPhotos.ALL]. */
        val NAMES = arrayOf(
            "Cà phê Buôn Ma Thuột",
            "Mũi Né",
            "Núi đôi Quản Bạ",
            "Rừng tràm",
            "Chùa Keo",
            "Vịnh Hạ Long",
            "Mai Châu",
            "Cầu ngói Thanh Toàn",
            "Ruộng hoa cải",
            "Bằng lăng",
            "Chùa Bái Đính",
            "Làng cổ Đường Lâm",
            "Thác Dray Nur",
            "Nhà sàn hoa ban",
            "Hòn Phụ Tử",
            "Hồ Ba Bể",
            "Nhà thờ Phát Diệm",
            "Đảo Phú Quý",
            "Gành Đá Đĩa",
            "Mù Cang Chải",
            "Hồ Gươm",
            "Cột cờ Hà Nội",
            "Hồ Cốc",
            "Bắc Sơn",
            "Rừng đước Cà Mau",
            "Yên Tử",
            "Lý Sơn",
            "Hà Tiên",
            "Hồ Thác Bà",
            "Cổng làng",
            "Điện gió Bạc Liêu",
            "Ao súng",
            "Chùa Khmer",
            "Sông dừa",
            "Cổ Loa",
            "Chè Mộc Châu",
            "Đền Hùng",
            "Khuê Văn Các",
            "Hồ Tuyền Lâm",
            "Tràm Trà Sư",
            "Trăng rằm",
            "Ruộng muối",
            "Hồ Núi Cốc",
            "Thành nhà Hồ",
            "Chợ quê",
            "Rừng cao su",
            "Thuyền nan",
            "Chùa Thầy",
            "Lăng Khải Định",
            "Chư Đăng Ya",
            "Nam Du",
            "Làng hương",
            "Lăng Minh Mạng",
            "Phượng bên hồ",
            "Chợ Bến Thành",
            "Núi Mắt Thần",
            "Đầm sen",
            "Hồ Trị An",
            "Vườn Cái Mơn",
            "Guồng nước",
            "Cần Giờ",
            "Bạch Long Vĩ",
            "Ngọ Môn Huế",
            "Vịnh Lăng Cô",
            "Ruộng bậc thang",
            "Mai anh đào Đà Lạt",
            "Pác Bó",
            "Bắc Hà",
            "Hoa Lư",
            "Đảo Bình Ba",
            "Sông Nho Quế",
            "Mùa đông",
            "Côn Đảo",
            "Thác Bản Giốc",
            "Sa Pa",
            "Đồi chè",
            "Tháp Po Klong Garai",
            "Chùa Tây Phương",
            "Bàu Trắng",
            "Núi Sam",
            "Đèo Ô Quy Hồ",
            "Mũi Điện",
            "Hồ Dầu Tiếng",
            "Cúc họa mi",
            "Cầu Long Biên",
            "Đèo Pha Đin",
            "Tháp Bình Sơn",
            "Hà Giang",
            "Trà Cổ",
            "Hòn Chồng",
            "Bái Tử Long",
            "Lũy tre làng",
            "Đồi cỏ hồng",
            "Cầu ngói Phát Diệm",
            "Mũi Cà Mau",
            "Cầu Rồng",
            "Đèo Hải Vân",
            "Fansipan",
            "Vân Long",
            "Tràng An",
            "Hồ Lắk",
            "Sen Đồng Tháp",
            "Thác Bạc",
            "Vó cá hoàng hôn",
            "Cù Lao Chàm",
            "Đường đồng lúa",
            "Mùa gặt",
            "Núi Ba Vì",
            "Hang Rái",
            "Biển Hồ Pleiku",
            "Núi Bà Đen",
            "Phố cổ Hội An",
            "Làng hoa",
            "Chùa Thiên Mụ",
            "Thác nước",
            "Vịnh Vĩnh Hy",
            "Vườn thanh long",
            "Sân phơi thóc",
            "Đồ Sơn",
            "Núi Langbiang",
            "Tà Xùa",
            "Đồi cát",
            "Côn Sơn",
            "Sông Mê Kông",
            "Trâu về chiều",
            "Giàn bầu mướp",
            "Hòn Trống Mái",
            "Rừng Cúc Phương",
            "Đền Trần",
            "Thác Pongour",
            "Cầu Cần Thơ",
            "Vườn đào",
            "Cột cờ Lũng Cú",
            "Đàn vịt",
            "Chợ nổi",
            "Đầm Ô Loan",
            "Hồ Tà Đùng",
            "Chùa Bút Tháp",
            "Chùa Hương",
            "Tòa thánh Tây Ninh",
            "Hang Múa",
            "Chùa tháp",
            "Chè Tân Cương",
            "Biển trưa",
            "Đình làng",
            "Vườn cau nhà tranh",
            "Vườn mai",
            "Tháp Bà Ponagar",
            "Dinh Vương",
            "Chùa Dâu",
            "Cánh diều chiều",
            "Cát Bà",
            "Nam Cát Tiên",
            "Tam Đảo",
            "Cây đa giếng nước",
            "Đồi cọ",
            "Cầu khỉ",
            "Na Hang",
            "Nhà rông",
            "Cầu Vàng",
            "Bếp củi",
            "Điện Biên",
            "Rừng thông bên hồ",
            "Đồng Thốt Nốt",
            "Mỹ Sơn",
            "Làng nón",
            "Cây rơm",
            "Bông sen",
            "Cầu ngói",
            "Thuyền thúng",
            "Vũng Tàu",
            "Chùa Một Cột",
            "Cô Tô",
            "Hoa gạo bên sông",
            "Cà phê Buôn Ma Thuột 3D",
            "Mũi Né 3D",
            "Núi đôi Quản Bạ 3D",
            "Rừng tràm 3D",
            "Vịnh Hạ Long 3D",
            "Mai Châu 3D",
            "Ruộng hoa cải 3D",
            "Thác Dray Nur 3D",
            "Hòn Phụ Tử 3D",
            "Hồ Ba Bể 3D",
            "Đảo Phú Quý 3D",
            "Gành Đá Đĩa 3D",
            "Mù Cang Chải 3D",
            "Hồ Cốc 3D",
            "Bắc Sơn 3D",
            "Rừng đước Cà Mau 3D",
            "Lý Sơn 3D",
            "Hà Tiên 3D",
            "Hồ Thác Bà 3D",
            "Điện gió Bạc Liêu 3D",
            "Ao súng 3D",
            "Sông dừa 3D",
            "Chè Mộc Châu 3D",
            "Hồ Tuyền Lâm 3D",
            "Tràm Trà Sư 3D",
            "Ruộng muối 3D",
            "Hồ Núi Cốc 3D",
            "Rừng cao su 3D",
            "Thuyền nan 3D",
            "Chư Đăng Ya 3D",
            "Nam Du 3D",
            "Đầm sen 3D",
            "Hồ Trị An 3D",
            "Cần Giờ 3D",
            "Bạch Long Vĩ 3D",
            "Vịnh Lăng Cô 3D",
            "Ruộng bậc thang 3D",
            "Đảo Bình Ba 3D",
            "Sông Nho Quế 3D",
            "Mùa đông 3D",
            "Côn Đảo 3D",
            "Thác Bản Giốc 3D",
            "Sa Pa 3D",
            "Đồi chè 3D",
            "Bàu Trắng 3D",
            "Núi Sam 3D",
            "Đèo Ô Quy Hồ 3D",
            "Mũi Điện 3D",
            "Hồ Dầu Tiếng 3D",
            "Đèo Pha Đin 3D",
            "Hà Giang 3D",
            "Trà Cổ 3D",
            "Hòn Chồng 3D",
            "Bái Tử Long 3D",
            "Đèo Hải Vân 3D",
            "Fansipan 3D",
            "Vân Long 3D",
            "Tràng An 3D",
            "Hồ Lắk 3D",
            "Sen Đồng Tháp 3D",
            "Thác Bạc 3D",
            "Vó cá hoàng hôn 3D",
            "Cù Lao Chàm 3D",
            "Đường đồng lúa 3D",
            "Mùa gặt 3D",
            "Núi Ba Vì 3D",
            "Hang Rái 3D",
            "Biển Hồ Pleiku 3D",
            "Núi Bà Đen 3D",
            "Thác nước 3D",
            "Vịnh Vĩnh Hy 3D",
            "Đồ Sơn 3D",
            "Núi Langbiang 3D",
            "Tà Xùa 3D",
            "Đồi cát 3D",
            "Sông Mê Kông 3D",
            "Hòn Trống Mái 3D",
            "Rừng Cúc Phương 3D",
            "Thác Pongour 3D",
            "Chợ nổi 3D",
            "Đầm Ô Loan 3D",
            "Hồ Tà Đùng 3D",
            "Chùa Hương 3D",
            "Chè Tân Cương 3D",
            "Biển trưa 3D",
            "Cát Bà 3D",
            "Nam Cát Tiên 3D",
            "Tam Đảo 3D",
            "Cầu khỉ 3D",
            "Na Hang 3D",
            "Rừng thông bên hồ 3D",
            "Đồng Thốt Nốt 3D",
            "Cây rơm 3D",
            "Bông sen 3D",
            "Thuyền thúng 3D",
            "Vũng Tàu 3D",
            "Chùa Một Cột 3D",
            "Cô Tô 3D",
        )
    }
}
