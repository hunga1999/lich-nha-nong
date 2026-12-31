package com.example.thoitiet

import java.util.Calendar
import java.util.Random

/** Loi ru cho ngay dep troi. */
object NiceDays {
    private val MORNING = listOf(
        "Sáng đẹp trời, mở cửa đón nắng và cười một cái nhé",
        "Chào ngày mới, ăn sáng thật no rồi hãy đi bạn nha",
        "Sáng nay trời hiền, đi bộ vài phút cho tỉnh người",
        "Buổi sáng trong lành, hít thở sâu ba lần nhé",
        "Nắng sớm dịu lắm, ra ban công vươn vai đi",
        "Trời đẹp từ sớm, chắc hôm nay nhiều may mắn đấy",
        "Uống cốc nước ấm rồi bắt đầu ngày mới nhé",
        "Sáng mát, dắt xe đi sớm một chút cho thong thả",
        "Tưới mấy chậu cây đi, chúng cũng đang chờ nắng",
        "Gửi người thân một lời chào buổi sáng nhé",
        "Trời sáng sủa, lên kế hoạch cho một ngày thật gọn",
        "Đừng vội, pha ly cà phê rồi từ từ bắt đầu",
        "Sáng đẹp thế này, mặc bộ đồ mình thích đi",
        "Chim hót ngoài kia kìa, nghe một chút cho vui",
        "Ngày mới tinh khôi, bỏ chuyện cũ lại phía sau nhé",
        "Trời ủng hộ, việc khó nên làm ngay buổi sáng",
        "Sáng nay nhớ chào hàng xóm một tiếng cho ấm áp",
        "Gấp chăn gọn gàng, ngày sẽ bắt đầu thật đẹp",
    )
    private val NOON = listOf(
        "Trưa rồi, ăn đúng bữa đừng để bụng đói nhé",
        "Giữa ngày đẹp trời, chợp mắt mười lăm phút đi",
        "Nghỉ tay ăn trưa, công việc đợi được mà",
        "Trưa nay đổi quán quen lấy một món mới xem",
        "Ăn xong đi vài bước cho nhẹ bụng nhé",
        "Nhìn ra cửa sổ một lát cho mắt được nghỉ",
        "Trưa thảnh thơi, gọi về nhà hỏi cơm nước thế nào",
        "Uống thêm nước đi, cả sáng bạn quên rồi đấy",
        "Rủ đồng nghiệp ăn cùng cho bữa trưa rôm rả",
        "Trời đẹp, mang cơm ra chỗ thoáng mà ăn nhé",
        "Nửa ngày trôi qua rồi, bạn làm tốt lắm",
        "Trưa mát dịu, ngả lưng chút cho chiều tỉnh táo",
        "Đừng vừa ăn vừa làm, thưởng thức cho ngon nhé",
        "Gọt đĩa hoa quả ăn cho mát ruột đi",
        "Giờ nghỉ trưa, nghe một bài nhạc nhẹ nhé",
        "Trưa nay nhớ rời ghế đứng dậy vài lần",
        "Ăn thêm rau xanh cho khoẻ người bạn nhé",
        "Một giấc trưa ngắn đáng giá lắm đấy",
    )
    private val AFTERNOON = listOf(
        "Chiều đẹp quá, tan làm đi đường vòng ngắm phố đi",
        "Chiều nay trời dịu, đá quả bóng cho sảng khoái",
        "Cố nốt buổi chiều rồi về với gia đình nhé",
        "Đứng lên duỗi lưng một cái, ngồi lâu rồi đấy",
        "Chiều mát, ghé mua ít hoa về cắm cho vui nhà",
        "Trời chiều hiền hoà, đón con sớm được thì tuyệt",
        "Tan làm ghé công viên đi dạo một vòng nhé",
        "Chiều nay ghé chợ nấu món cả nhà thích đi",
        "Nhìn hoàng hôn một chút, đẹp mà chẳng tốn gì",
        "Chiều rảnh, đạp xe quanh khu nhà cho khoẻ",
        "Uống tách trà chiều, xong việc nốt cho nhẹ đầu",
        "Chiều đẹp, hẹn đứa bạn lâu ngày chưa gặp đi",
        "Việc còn lại để mai cũng được, về đúng giờ nhé",
        "Chiều thoáng đãng, tưới cây quét sân cho mát",
        "Đi bộ về nhà một đoạn, ngắm người qua lại",
        "Trời chiều đẹp thế, chụp một tấm làm kỷ niệm",
        "Mở nhạc lên, chiều nay mình dọn góc làm việc nhé",
        "Chiều mát rượi, rủ cả nhà ăn kem đi",
    )
    private val EVENING = listOf(
        "Tối nay trời dễ chịu, ra ngoài hóng mát cùng người thân nhé",
        "Trời êm đẹp, pha ấm trà ngồi trò chuyện với cả nhà đi",
        "Tối đẹp trời, gọi điện hỏi thăm bố mẹ một chút nhé",
        "Tối mát mẻ, dắt tay nhau đi dạo một vòng đi",
        "Đêm nay yên ả, gác điện thoại và ngủ sớm nhé",
        "Trời dịu, tối nay nấu món cả nhà thích đi",
        "Tối nay thảnh thơi, đọc vài trang sách cho nhẹ đầu",
        "Trời đẹp, ra ban công ngắm trăng một lát nhé",
        "Tối lành, nhắn một câu thương cho người bạn nhớ",
        "Cả ngày vất vả rồi, tối nay tự thưởng cho mình nhé",
        "Tối mát, rủ nhau đi ăn chè cho vui",
        "Trời êm, tập vài động tác giãn cơ rồi ngủ ngon",
        "Ngâm chân nước ấm một chút, ngủ sẽ sâu lắm",
        "Tối rồi, chuyện công việc cất lại mai tính",
        "Bữa tối đông đủ là vui nhất, về sớm nhé",
        "Kể cho nhau nghe hôm nay thế nào đi",
        "Tối yên bình, chúc bạn một giấc mơ đẹp",
        "Chuẩn bị đồ cho mai luôn để sáng đỡ vội",
        "Chơi với các bé một lúc, chúng mong bạn đấy",
        "Đi ngủ trước mười một giờ một hôm xem sao",
    )
    private val WEEKEND = listOf(
        "Cuối tuần trời đẹp, rủ cả nhà đi chơi một chuyến nhé",
        "Trời đẹp thế này, hẹn bạn bè cà phê ngoài trời đi",
        "Ngày nghỉ đẹp trời, đưa các bé ra công viên nhé",
        "Cuối tuần thảnh thơi, về thăm ông bà một hôm đi",
        "Trời này đi picnic thì hết ý, rủ hội bạn nhé",
        "Ngày đẹp, đạp xe một vòng cho khoẻ người",
        "Cuối tuần rảnh, chăm mấy chậu cây ngoài hiên nhé",
        "Dọn nhà một chút, mở cửa đón gió mới đi",
        "Ngày nghỉ, đi chợ sớm nấu bữa ngon cho cả nhà",
        "Trời đẹp, mang máy ảnh đi chụp vài tấm nhé",
        "Cuối tuần mà, ngủ thêm chút rồi ra ngoài hít thở",
        "Trời đẹp, đá trái bóng hay đánh cầu lông đi",
        "Thử một con đường chưa từng đi qua xem",
        "Cuối tuần ghé hiệu sách lựa một cuốn hay nhé",
        "Cùng nhau gói bánh làm món, nhà sẽ vui lắm",
        "Đi bảo tàng hay triển lãm một buổi cũng thú vị",
        "Ngày nghỉ, tắt thông báo công việc đi bạn nhé",
        "Ra ngoại ô đổi gió, về lại đầy năng lượng",
        "Thả diều đi, lâu lắm rồi còn gì",
        "Rửa xe rồi làm một vòng hóng gió nhé",
    )
    private val WEEKDAY = listOf(
        "Trời đẹp, chúc bạn đi làm thuận buồm xuôi gió",
        "Ngày dịu dàng, nhớ cười nhiều một chút nhé",
        "Đẹp trời thế này, việc gì khó cũng sẽ xong thôi",
        "Trời ủng hộ đấy, làm điều bạn hoãn mãi đi",
        "Thời tiết hiền hoà, chúc bạn một ngày nhẹ nhõm",
        "Hôm nay trời xinh, bạn cũng vậy, vui lên nhé",
        "Ngày thường thôi mà đẹp, đừng bỏ lỡ nhé",
        "Làm từng việc một, hôm nay rồi sẽ ổn cả",
        "Khen một người bạn gặp hôm nay đi",
        "Trời đẹp, đi họp cũng thấy đỡ mệt hơn",
        "Đường khô ráo, đi đứng thong thả bạn nhé",
        "Hết giờ thì về, người nhà đang đợi đấy",
        "Gặp chuyện khó thì hít sâu, nhìn trời một cái",
        "Một ngày đẹp để bắt đầu thói quen tốt",
        "Nhớ cảm ơn ai đó vì một việc nhỏ nhé",
        "Chúc bạn hôm nay gặp toàn người dễ thương",
        "Xếp việc quan trọng lên đầu, còn lại thong thả",
        "Ngày lành, mong mọi thứ đến với bạn thật êm",
    )
    private val CLEAR = listOf(
        "Trời quang mây tạnh, tranh thủ phơi chăn màn cho thơm",
        "Nắng đẹp, đem gối ra phơi tối nằm thích lắm",
        "Trời xanh ngắt, ngẩng lên nhìn một cái đi",
        "Nắng vàng nhẹ, ra ngoài đón chút vitamin D",
        "Trời trong, giặt mẻ quần áo là khô ngay",
        "Nắng ráo, mở tủ cho quần áo thoáng mùi nhé",
        "Trời quang, hôm nay đi đâu cũng tiện",
        "Nắng đẹp lắm, mở rèm cho nhà sáng lên",
        "Trời xanh mây trắng, lòng cũng nhẹ theo",
        "Ngày nắng đẹp, phơi ít đồ khô trong bếp nhé",
        "Nắng hanh dễ chịu, thoa chút kem dưỡng da nha",
        "Trời sáng trong, chụp ảnh lên hình đẹp lắm",
    )
    private val CLOUDY = listOf(
        "Trời râm mát, đi bộ không lo nắng nhé",
        "Mây che dịu dàng, hợp ngồi cà phê vỉa hè",
        "Trời không nắng gắt, làm vườn là vừa đẹp",
        "Râm mát thế này, ra ngoài lâu chút cũng được",
        "Trời nhiều mây mà êm, lòng cũng chậm lại",
        "Không nắng không mưa, hợp đi chợ xa một chút",
        "Trời mát bóng mây, rủ nhau đi bộ đi",
        "Mây bay lững lờ, hôm nay cứ thong thả nhé",
        "Trời dìu dịu, mở cửa sổ làm việc cho thoáng",
        "Một ngày râm, pha cốc trà ngồi nghĩ chuyện vui",
    )
    private val COOL = listOf(
        "Trời mát mẻ, khoác nhẹ chiếc áo rồi ra ngoài nhé",
        "Se se dễ chịu, ăn bát phở nóng thì tuyệt",
        "Trời mát, ngủ ngon ăn ngon, tận hưởng nhé",
        "Gió mát rượi, chạy bộ hôm nay không mệt đâu",
        "Tiết trời dễ thương, nắm tay ai đó đi dạo đi",
        "Mát thế này, nấu nồi canh nóng cho cả nhà",
        "Trời mát, leo cầu thang bộ thay thang máy xem",
        "Không khí dịu, làm cốc ca cao ấm nhé",
        "Trời mát lành, đi xa một chút cũng thấy vui",
        "Gió heo may nhẹ, nhớ món gì thì đi ăn đi",
    )
    private val WARM = listOf(
        "Trời ấm áp, nhớ mang theo bình nước nhé",
        "Nắng ấm, ly nước chanh mát lạnh là hợp nhất",
        "Trời ấm, mặc đồ nhẹ cho thoải mái bạn nha",
        "Ấm trời, ra bờ hồ hóng gió một lát đi",
        "Trời ấm dễ chịu, bơi một chút thì sảng khoái",
        "Ngày ấm, ăn món thanh mát cho nhẹ bụng",
        "Trời ấm, nhớ tưới cây kẻo chúng khát",
        "Nắng ấm chan hoà, chúc bạn nhiều năng lượng",
    )

    /** Buoi trong ngay: 0 sang, 1 trua, 2 chieu, 3 toi. */
    internal fun slot(hour: Int) = if (hour < 11) 0 else if (hour < 13) 1 else if (hour < 18) 2 else 3

    /**
     * Cau ngau nhien hop voi buoi, ngay trong tuan va kieu troi. Tron theo nam roi lay lan luot theo
     * ngay nen khong lap lai cho toi khi het ca nhom; trong cung mot buoi thi giu nguyen mot cau.
     */
    fun pick(now: Calendar, code: Int, max: Int): String {
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val slot = slot(hour)
        val weekend = now.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
        val pool = listOf(MORNING, NOON, AFTERNOON, EVENING)[slot].toMutableList()
        pool += if (weekend) WEEKEND else WEEKDAY
        // Buoi toi thi khong nhac nang hay may
        if (slot < 3) pool += if (code <= 1) CLEAR else CLOUDY
        pool += if (max <= 25) COOL else WARM
        pool.shuffle(Random(now.get(Calendar.YEAR).toLong()))
        val (before, after) = listOf("🌅" to "☕", "🌞" to "🍱", "🌇" to "🌼", "🌙" to "✨")[slot]
        return "$before ${pool[(now.get(Calendar.DAY_OF_YEAR) + slot) % pool.size]} $after"
    }
}
