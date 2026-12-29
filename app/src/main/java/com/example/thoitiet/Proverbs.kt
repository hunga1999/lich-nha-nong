package com.example.thoitiet

import java.util.Calendar

/** Tuc ngu, ca dao in duoi so ngay tren to lich, moi ngay mot cau. */
object Proverbs {
    // Moi dong mot cau, giu duoi 90 ky tu cho vua hai dong tren widget
    internal val ALL: List<String> = """
Chuồn chuồn bay thấp thì mưa, bay cao thì nắng, bay vừa thì râm
Mau sao thì nắng, vắng sao thì mưa
Đêm tháng năm chưa nằm đã sáng, ngày tháng mười chưa cười đã tối
Trăng quầng thì hạn, trăng tán thì mưa
Ếch kêu uôm uôm, ao chuôm đầy nước
Trời nắng chóng trưa, trời mưa chóng tối
Lúa chiêm lấp ló đầu bờ, hễ nghe tiếng sấm phất cờ mà lên
Nắng tốt dưa, mưa tốt lúa
Tấc đất, tấc vàng
Nhất nước, nhì phân, tam cần, tứ giống
Cày sâu cuốc bẫm
Một nắng hai sương
Người đẹp vì lụa, lúa tốt vì phân
Được mùa chớ phụ ngô khoai
Tháng giêng là tháng ăn chơi, tháng hai trồng đậu, trồng khoai, trồng cà
Khoai đất lạ, mạ đất quen
Muốn giàu nuôi cá, muốn khá nuôi heo
Làm ruộng ăn cơm nằm, chăn tằm ăn cơm đứng
Con trâu là đầu cơ nghiệp
Ruộng không phân như thân không của
Giàu đâu đến kẻ ngủ trưa, sang đâu đến kẻ say sưa tối ngày
Ai ơi chớ bỏ ruộng hoang, bao nhiêu tấc đất tấc vàng bấy nhiêu
Trâu ơi ta bảo trâu này, trâu ra ngoài ruộng trâu cày với ta
Trên đồng cạn, dưới đồng sâu, chồng cày vợ cấy, con trâu đi bừa
Người ta đi cấy lấy công, tôi nay đi cấy còn trông nhiều bề
Trông trời, trông đất, trông mây, trông mưa, trông nắng, trông ngày, trông đêm
Ai ơi bưng bát cơm đầy, dẻo thơm một hạt, đắng cay muôn phần
Cày đồng đang buổi ban trưa, mồ hôi thánh thót như mưa ruộng cày
Có thực mới vực được đạo
Ăn quả nhớ kẻ trồng cây
Uống nước nhớ nguồn
Công cha như núi Thái Sơn, nghĩa mẹ như nước trong nguồn chảy ra
Một lòng thờ mẹ kính cha, cho tròn chữ hiếu mới là đạo con
Chim có tổ, người có tông
Ăn cây nào, rào cây ấy
Ơn ai một chút chẳng quên
Không thầy đố mày làm nên
Muốn sang thì bắc cầu kiều, muốn con hay chữ thì yêu lấy thầy
Tôn sư trọng đạo
Mồng một tết cha, mồng hai tết mẹ, mồng ba tết thầy
Cá không ăn muối cá ươn, con cãi cha mẹ trăm đường con hư
Con hơn cha là nhà có phúc
Cha mẹ sinh con, trời sinh tính
Dù ai đi ngược về xuôi, nhớ ngày giỗ Tổ mùng mười tháng ba
Con có cha như nhà có nóc
Con có mẹ như măng ấp bẹ
Mẹ dạy thì con khéo, bố dạy thì con khôn
Uốn cây từ thuở còn non, dạy con từ thuở con còn thơ ngây
Thương cho roi cho vọt, ghét cho ngọt cho bùi
Nuôi con mới biết lòng cha mẹ
Giỏ nhà ai, quai nhà nấy
Cha nào con nấy
Hổ phụ sinh hổ tử
Cây xanh thì lá cũng xanh, cha mẹ hiền lành để đức cho con
Anh em như thể tay chân
Anh thuận em hòa là nhà có phúc
Chị ngã em nâng
Một giọt máu đào hơn ao nước lã
Môi hở răng lạnh
Máu chảy ruột mềm
Khôn ngoan đối đáp người ngoài, gà cùng một mẹ chớ hoài đá nhau
Thuận vợ thuận chồng, tát biển Đông cũng cạn
Của chồng công vợ
Chồng giận thì vợ bớt lời, cơm sôi nhỏ lửa chẳng đời nào khê
Râu tôm nấu với ruột bầu, chồng chan vợ húp gật đầu khen ngon
Gái có công, chồng chẳng phụ
Vắng đàn bà quạnh bếp, vắng đàn ông quạnh nhà
Đàn ông xây nhà, đàn bà xây tổ ấm
Con dại cái mang
Kính lão đắc thọ
Kính trên nhường dưới
Đi hỏi già, về nhà hỏi trẻ
Trẻ cậy cha, già cậy con
Yêu trẻ, trẻ đến nhà; kính già, già để tuổi cho
Bán anh em xa, mua láng giềng gần
Tối lửa tắt đèn có nhau
Hàng xóm láng giềng, tắt lửa tối đèn
Bầu ơi thương lấy bí cùng, tuy rằng khác giống nhưng chung một giàn
Nhiễu điều phủ lấy giá gương, người trong một nước phải thương nhau cùng
Lá lành đùm lá rách
Lá rách ít đùm lá rách nhiều
Thương người như thể thương thân
Một con ngựa đau, cả tàu bỏ cỏ
Một miếng khi đói bằng một gói khi no
Của ít lòng nhiều
Của cho không bằng cách cho
Khó khăn hoạn nạn có nhau
Đồng cam cộng khổ
Chia ngọt sẻ bùi
Giúp lời không ai giúp của, giúp đũa không ai giúp cơm
Cứu một người phúc đẳng hà sa
Ở hiền gặp lành
Gieo gió gặt bão
Ác giả ác báo
Đời cha ăn mặn, đời con khát nước
Có đức mặc sức mà ăn
Tích tiểu thành đại
Phúc đức tại mẫu
Thương nhau củ ấu cũng tròn, ghét nhau bồ hòn cũng méo
Yêu nhau yêu cả đường đi, ghét nhau ghét cả tông ti họ hàng
Yêu nhau lắm cắn nhau đau
Một cây làm chẳng nên non, ba cây chụm lại nên hòn núi cao
Đoàn kết thì sống, chia rẽ thì chết
Góp gió thành bão
Kiến tha lâu cũng đầy tổ
Đông tay vỗ nên kêu
Một mình chẳng làm nên chuyện
Thuận buồm xuôi gió
Giàu vì bạn, sang vì vợ
Học thầy không tày học bạn
Chọn bạn mà chơi, chọn nơi mà ở
Gần mực thì đen, gần đèn thì rạng
Ở bầu thì tròn, ở ống thì dài
Thêm bạn bớt thù
Bạn bè là nghĩa tương tri, sao cho sau trước một bề mới nên
Lời nói chẳng mất tiền mua, lựa lời mà nói cho vừa lòng nhau
Lời chào cao hơn mâm cỗ
Ăn có nhai, nói có nghĩ
Học ăn, học nói, học gói, học mở
Uốn lưỡi bảy lần trước khi nói
Một điều nhịn, chín điều lành
Nói ngọt lọt đến xương
Lời nói gói vàng
Nói có sách, mách có chứng
Ăn ngay nói thẳng
Nói gần nói xa chẳng qua nói thật
Im lặng là vàng
Người thanh tiếng nói cũng thanh, chuông kêu khẽ đánh bên thành cũng kêu
Chim khôn kêu tiếng rảnh rang, người khôn nói tiếng dịu dàng dễ nghe
Vàng thì thử lửa thử than, chuông kêu thử tiếng, người ngoan thử lời
Đất tốt trồng cây rườm rà, những người thanh lịch nói ra dịu dàng
Lưỡi không xương nhiều đường lắt léo
Một lời đã trót nói ra, dẫu rằng bốn ngựa khó mà đuổi theo
Nói lời phải giữ lấy lời, đừng như con bướm đậu rồi lại bay
Một lần bất tín, vạn lần bất tin
Cây ngay không sợ chết đứng
Đói cho sạch, rách cho thơm
Giấy rách phải giữ lấy lề
Tốt gỗ hơn tốt nước sơn
Cái nết đánh chết cái đẹp
Đẹp người không bằng đẹp nết
Tốt danh hơn lành áo
Trâu chết để da, người ta chết để tiếng
Chết vinh còn hơn sống nhục
Ăn trông nồi, ngồi trông hướng
Ăn chậm nhai kỹ, no lâu
Ăn có chừng, chơi có độ
Đói ăn rau, đau uống thuốc
Cơm không rau như đau không thuốc
Ăn được ngủ được là tiên, không ăn không ngủ mất tiền thêm lo
Sức khỏe là vàng
Một nụ cười bằng mười thang thuốc bổ
Phòng bệnh hơn chữa bệnh
Thuốc đắng dã tật, sự thật mất lòng
Nhà sạch thì mát, bát sạch ngon cơm
Miếng trầu là đầu câu chuyện
Cơm lành canh ngọt
Học đi đôi với hành
Đi một ngày đàng, học một sàng khôn
Học một biết mười
Muốn biết phải hỏi, muốn giỏi phải học
Dốt đến đâu học lâu cũng biết
Người không học như ngọc không mài
Một kho vàng không bằng một nang chữ
Ruộng bề bề không bằng nghề trong tay
Nhất nghệ tinh, nhất thân vinh
Một nghề cho chín còn hơn chín nghề
Nghề dạy nghề
Trăm hay không bằng tay quen
Văn ôn võ luyện
Có chí thì nên
Có công mài sắt, có ngày nên kim
Có chí làm quan, có gan làm giàu
Chớ thấy sóng cả mà ngã tay chèo
Thua keo này, bày keo khác
Thất bại là mẹ thành công
Ai ơi giữ chí cho bền, dù ai xoay hướng đổi nền mặc ai
Kiên trì nhẫn nại
Nước chảy đá mòn
Lửa thử vàng, gian nan thử sức
Sông có khúc, người có lúc
Khổ tận cam lai
Hết cơn bĩ cực đến hồi thái lai
Sau cơn mưa trời lại sáng
Còn nước còn tát
Còn người còn của
Người là vàng, của là ngãi
Chớ thấy người sang bắt quàng làm họ
Đứng núi này trông núi nọ
Ăn chắc mặc bền
Ăn no mặc ấm
Năng nhặt chặt bị
Buôn tàu bán bè không bằng ăn dè hà tiện
Làm khi lành để dành khi đau
Khi vui nên nghĩ đến khi buồn, được mùa phải tính đến khi mất mùa
Tiền nào của nấy
Của bền tại người
Của làm ra là của trong nhà, của cờ bạc là của ngoài sân
Buôn có bạn, bán có phường
Một vốn bốn lời
Thuận mua vừa bán
Tham thì thâm
Tham bát bỏ mâm
Bắt cá hai tay
Được voi đòi tiên
Tay làm hàm nhai, tay quai miệng trễ
Có làm thì mới có ăn, không dưng ai dễ đem phần đến cho
Muốn ăn thì lăn vào bếp
Há miệng chờ sung
Siêng làm thì có, siêng học thì hay
Cần cù bù thông minh
Việc hôm nay chớ để ngày mai
Chậm mà chắc
Dục tốc bất đạt
Cẩn tắc vô áy náy
Cẩn thận không bao giờ thừa
Trăm nghe không bằng một thấy
Đi đêm lắm có ngày gặp ma
Chớ để nước đến chân mới nhảy
Biết thì thưa thốt, không biết thì dựa cột mà nghe
Khôn đâu đến trẻ, khỏe đâu đến già
Cái khó ló cái khôn
Đi cho biết đó biết đây, ở nhà với mẹ biết ngày nào khôn
Ếch ngồi đáy giếng
Thùng rỗng kêu to
Lúa càng chín càng cúi đầu
Núi cao còn có núi cao hơn
Biết người biết ta, trăm trận trăm thắng
Người khôn ăn nói nửa chừng, để cho kẻ dại nửa mừng nửa lo
Suy bụng ta ra bụng người
Dò sông dò bể dễ dò, mấy ai lấy thước mà đo lòng người
Sông sâu còn có kẻ dò, lòng người nham hiểm ai đo cho cùng
Biết người biết mặt, khó biết lòng
Chim khôn chọn cành mà đậu
Trèo cao ngã đau
Gậy ông đập lưng ông
Đừng xanh như lá, bạc như vôi
Ăn cháo đá bát
Qua cầu rút ván
Được chim bẻ ná, được cá quên nơm
Đồng tiền liền khúc ruột
Con sâu làm rầu nồi canh
Tre già măng mọc
Lá rụng về cội
Trâu buộc ghét trâu ăn
Có mới nới cũ
Vạn sự khởi đầu nan
Đầu xuôi đuôi lọt
Góp công góp sức
Đất lành chim đậu
Xa mặt cách lòng
Lửa gần rơm lâu ngày cũng bén
Ta về ta tắm ao ta, dù trong dù đục ao nhà vẫn hơn
Anh đi anh nhớ quê nhà, nhớ canh rau muống nhớ cà dầm tương
Quê hương là chùm khế ngọt
Đường vô xứ Huế quanh quanh, non xanh nước biếc như tranh họa đồ
Đồng Đăng có phố Kỳ Lừa, có nàng Tô Thị, có chùa Tam Thanh
Gió đưa cành trúc la đà, tiếng chuông Trấn Vũ, canh gà Thọ Xương
Nhà Bè nước chảy chia hai, ai về Gia Định, Đồng Nai thì về
Cần Thơ gạo trắng nước trong, ai đi đến đó lòng không muốn về
Đồng Tháp Mười cò bay thẳng cánh, nước Tháp Mười lóng lánh cá tôm
Muối ba năm muối đang còn mặn, gừng chín tháng gừng hãy còn cay
Trong đầm gì đẹp bằng sen, lá xanh bông trắng lại chen nhị vàng
Đứng bên ni đồng ngó bên tê đồng, mênh mông bát ngát
Hải Vân bát ngát nghìn trùng, Hòn Hành ở đấy là trong vịnh Hàn
Ai về Bình Định mà coi, con gái Bình Định múa roi đi quyền
Rủ nhau xem cảnh Kiếm Hồ, xem cầu Thê Húc, xem chùa Ngọc Sơn
Chẳng thơm cũng thể hoa nhài, dẫu không thanh lịch cũng người Tràng An
Một lòng yêu nước thương nòi
Giặc đến nhà, đàn bà cũng đánh
Nước lên thì thuyền lên
Nhập gia tùy tục
Đất có lề, quê có thói
Tiên học lễ, hậu học văn
Ăn vóc học hay
Đói đầu gối phải bò
Giận quá mất khôn
Nhịn miệng đãi khách
Khách đến nhà chẳng gà thì gỏi
Ăn đều chia sòng
Cha chung không ai khóc
Liệu cơm gắp mắm
Liệu gió phất cờ
Tùy cơ ứng biến
Một công đôi việc
Nhất cử lưỡng tiện
Chín bỏ làm mười
Dĩ hòa vi quý
Đánh kẻ chạy đi, không ai đánh người chạy lại
Ngọc còn có vết
Nhân vô thập toàn
Voi bốn chân còn ngã, huống chi người
Người ta là hoa đất
Cái răng, cái tóc là góc con người
Con có khóc mẹ mới cho bú
Cơm cha áo mẹ chữ thầy, gắng công mà học có ngày thành danh
Ơn cha nặng lắm ai ơi, nghĩa mẹ bằng trời chín tháng cưu mang
Ngó lên nuộc lạt mái nhà, bao nhiêu nuộc lạt nhớ ông bà bấy nhiêu
Qua đình ngả nón trông đình, đình bao nhiêu ngói thương mình bấy nhiêu
Chiều chiều ra đứng ngõ sau, trông về quê mẹ ruột đau chín chiều
Thân em như tấm lụa đào, phất phơ giữa chợ biết vào tay ai
Bao giờ cạn nước Đồng Nai, nát chùa Thiên Mụ mới phai lời nguyền
Gieo mạ thì chọn giống, lấy vợ thì chọn tông
Trồng cây chua ăn quả chua, trồng cây ngọt ăn quả ngọt
Cây muốn lặng mà gió chẳng dừng
Gió chiều nào che chiều ấy
Nước xa không cứu được lửa gần
Xấu che, tốt khoe
Ăn ít ngon nhiều
Của ngon vật lạ
Mùa nào thức nấy
Đói trong ruột không ai biết, rách ngoài cật nhiều kẻ hay
Khéo ăn thì no, khéo co thì ấm
Một người lo bằng kho người làm
Người tính không bằng trời tính
Mưu sự tại nhân, thành sự tại thiên
Cầu được ước thấy
Vạn sự tùy duyên
Sương mù buổi sớm, trời nắng chang chang
Gió bấc hiu hiu, sếu kêu thì rét
Ăn kỹ no lâu, cày sâu tốt lúa
Ai lên xứ Lạng cùng anh, bõ công bác mẹ sinh thành ra em
Mình về ta chẳng cho về, ta nắm vạt áo ta đề câu thơ
Hỡi cô tát nước bên đàng, sao cô múc ánh trăng vàng đổ đi
Trên trời mây trắng như bông, ở dưới cánh đồng bông trắng như mây
Con cò bay lả bay la, bay từ cửa phủ bay ra cánh đồng
Ai về đến huyện Đông Anh, ghé xem phong cảnh Loa Thành Thục Vương
Rủ nhau đi cấy đi cày, bây giờ khó nhọc có ngày phong lưu
Cái cò lặn lội bờ sông, gánh gạo đưa chồng tiếng khóc nỉ non
Cái cò lặn lội bờ ao, hỡi cô yếm đào lấy chú tôi chăng
Anh hùng đâu cứ mày râu
Ăn bát cơm dẻo, nhớ nẻo đường đi
Một người làm quan, cả họ được nhờ
Nước mắt chảy xuôi
Cá chuối đắm đuối vì con
Ruộng sâu, trâu nái, không bằng con gái đầu lòng
Trai mà chi, gái mà chi, sinh ra có nghĩa có nghì là hơn
Vợ chồng là nghĩa tào khang
Đắng cay cũng thể ruột rà, ngọt ngào cho lắm cũng là người dưng
Xảy đàn tan nghé
Họ xa còn hơn người dưng
Thương người người lại thương ta
Có vay có trả
Mất lòng trước, được lòng sau
Đắt xắt ra miếng
Của rẻ là của ôi
Lấy công làm lãi
Khôn nhà dại chợ
Già néo đứt dây
Lạt mềm buộc chặt
Mềm nắn rắn buông
Tức nước vỡ bờ
Con giun xéo lắm cũng quằn
Chó cậy gần nhà, gà cậy gần chuồng
Vỏ quýt dày có móng tay nhọn
Cờ đến tay ai người ấy phất
Dốt hay nói chữ
Biết một mà chẳng biết mười
Đi một buổi chợ, học được mớ khôn
Sai một ly, đi một dặm
Bút sa gà chết
Ngựa quen đường cũ
Giang sơn dễ đổi, bản tính khó dời
Đâm lao phải theo lao
Ngồi mát ăn bát vàng
Nhàn cư vi bất thiện
Chơi dao có ngày đứt tay
Cờ bạc là bác thằng bần
Rượu vào lời ra
Của phi nghĩa có giàu đâu, ở cho ngay thật giàu sau mới bền
Người trồng cây hạnh người chơi, ta trồng cây đức để đời về sau
Trăm năm bia đá thì mòn, nghìn năm bia miệng vẫn còn trơ trơ
Hữu xạ tự nhiên hương
Ai ơi đã quyết thì hành, đã đan thì lận tròn vành mới thôi
Trăm năm đành lỗi hẹn hò, cây đa bến cũ con đò khác đưa
Thuyền về có nhớ bến chăng, bến thì một dạ khăng khăng đợi thuyền
Hôm qua tát nước đầu đình, bỏ quên chiếc áo trên cành hoa sen
Bây giờ mận mới hỏi đào, vườn hồng đã có ai vào hay chưa
Trèo lên cây bưởi hái hoa, bước xuống vườn cà hái nụ tầm xuân
Yêu nhau cởi áo cho nhau, về nhà mẹ hỏi qua cầu gió bay
Gió đưa cây cải về trời, rau răm ở lại chịu lời đắng cay
Chiều chiều ra đứng bờ sông, muốn về quê mẹ mà không có đò
Công cha đức mẹ cao dày, cưu mang trứng nước những ngày ngây thơ
Ơn cha nghĩa mẹ nặng sâu, mười phần con trả được đâu một phần
Mẹ già ở tấm lều tranh, sớm thăm tối viếng mới đành dạ con
Đố ai đếm được lá rừng, đố ai đếm được mấy tầng trời cao
Ru con con ngủ cho lành, để mẹ gánh nước rửa bành con voi
Quê em có dải sông Hàn, có hòn Non Nước có hang Sơn Trà
Đồng quê bát ngát mênh mông, lúa vàng trĩu hạt nặng bông được mùa
Anh em nào phải người xa, cùng chung bác mẹ một nhà cùng thân
Công anh bắt tép nuôi cò, cò ăn cò lớn cò dò lên cây
Cái cò mà đi ăn đêm, đậu phải cành mềm lộn cổ xuống ao
Con cò mà đi ăn xa, chẳng may mưa gió biết là làm sao
Ai làm cho bướm lìa hoa, cho chim xanh nỡ bay qua vườn hồng
Ra về nhớ bạn khóc thầm, năm thân áo ướt tay cầm không khô
Lênh đênh qua cửa Thần Phù, khéo tu thì nổi vụng tu thì chìm
Tu đâu cho bằng tu nhà, thờ cha kính mẹ mới là chân tu
Người khôn đón trước rào sau, để cho người dại biết đâu mà dò
Chẳng ai giàu ba họ, chẳng ai khó ba đời
Đã sinh ra kiếp làm người, sang hèn cũng một kiếp đời mà thôi
Thương nhau chín bỏ làm mười, yêu nhau chớ để tiếng cười người ta
Ở sao cho vừa lòng người, ở rộng người cười ở hẹp người chê
Khôn ngoan chẳng lọ thật thà, lường thưng tráo đấu chẳng qua đong đầy
Đi đâu mà vội mà vàng, mà vấp phải đá mà quàng phải dây
Người đâu gặp gỡ làm chi, trăm năm biết có duyên gì hay không
Bao giờ cho đến mùa xuân, hoa đào nở thắm vẹn phần thủy chung
Sông dài cá lội biệt tăm, phải duyên chồng vợ ngàn năm cũng chờ
Rừng xanh núi đỏ bao la, có công khai phá mới là nên nương
Trăng bao nhiêu tuổi trăng già, núi bao nhiêu tuổi gọi là núi non
Đói lòng ăn đọt chà là, để cơm nuôi mẹ mẹ già yếu răng
Lên non mới biết non cao, nuôi con mới biết công lao mẫu từ
Anh về cuốc đất trồng cau, cho em trồng ké dây trầu một bên
Chim bay về núi tối rồi, không cây chim đậu không mồi chim ăn
Một thương tóc bỏ đuôi gà, hai thương ăn nói mặn mà có duyên
Hỡi cô gánh nước quang mây, cho xin một gáo tưới cây ngô đồng
Ai đưa em đến chốn này, bên kia là núi bên này là sông
Sen xa hồ sen khô hồ cạn, liễu xa đào liễu ngả liễu nghiêng
Khi đi trúc chửa mọc măng, khi về trúc đã cao bằng ngọn tre
Đã rằng là nghĩa vợ chồng, dầu cho nghiêng núi, cạn sông chẳng rời
Đốn cây ai nỡ dứt chồi, đạo chồng nghĩa vợ, giận rồi lại thương
Biển Đông còn lúc đầy vơi, chớ lòng cha mẹ suốt đời tràn dâng
Anh em bốn bể là nhà, người dưng khác họ vẫn là anh em
Ai về tôi gửi buồng cau, buồng trước kính mẹ, buồng sau kính thầy
Mẹ già như chuối ba hương, như xôi nếp mật, như đường mía lau
Ai rằng công mẹ như non, thật ra công mẹ lại còn lớn hơn
Đố ai đếm được vì sao, đố ai đếm được công lao mẹ già
Mẹ già đầu tóc bạc phơ, lưng đau con đỡ, mắt mờ con nuôi
Đói lòng ăn trái ổi non, nhịn cơm nuôi mẹ cho tròn nghĩa xưa
Nuôi con chẳng quản chi thân, bên ướt mẹ nằm, bên ráo con lăn
Ai ơi về miệt Tháp Mười, cá tôm sẵn bắt, lúa trời sẵn ăn
Ruộng đồng mặc sức chim bay, biển hồ lai láng, cá bầy đua bơi
Thân em như chẽn lúa đồng, phất phơ dưới ngọn nắng hồng ban mai
Đôi ta như lửa mới nhen, như trăng mới mọc, như đèn mới khêu
Ước gì sông rộng một gang, bắc cầu dải yếm, để chàng sang chơi
Mười năm rèn luyện sách đèn, công danh gặp bước, chớ quên ơn thầy
Dốt kia thì phải cậy thầy, vụng kia cậy thợ thì mày làm nên
Đi xa mà gặp bạn hiền, cũng bằng ăn quả đào tiên trên trời
Sông sâu sào vắn khó dò, muốn qua thăm bạn sợ đò không đưa
Bạn bè là nghĩa tương thân, khó khăn, thuận lợi ân cần có nhau
Bạn bè là nghĩa trước sau, tuổi thơ cho đến bạc đầu không phai
Quen nhau từ thuở hàn vi, bây giờ sang trọng sá chi thân hèn
Một hòn chẳng đắp nên non, ba hòn đắp lại nên cồn Thái Sơn
Thiếu cơm thiếu áo chẳng màng, thiếu tình đoàn kết, xóm làng không vui
Dây bầu bám chặt lấy giàn, dân làng giữ chặt lấy làng mới hay
Yêu nhau như thể tay chân, anh em hòa thuận hai thân vui vầy
Chị em một ruột cắt ra, chị có em có mới là thân nhau
Dầu không mỹ vị cao lương, trên thờ cha mẹ, dưới nhường anh em
Làm trai đứng ở trên đời, sao cho xứng đáng giống nòi nhà ta
Ghé vai gánh vác sơn hà, sao cho tỏ mặt mới là trượng phu
Ơn trời mưa nắng phải thì, nơi thì bừa cạn, nơi thì cày sâu
Công lênh chẳng quản bao lâu, ngày nay nước bạc ngày sau cơm vàng
Muốn no thì phải chăm làm, một hạt lúa vàng, chín giọt mồ hôi
Tháng Năm gặt hái đã xong, nhờ trời một mẫu năm nong thóc đầy
Gặp đây ăn một miếng trầu, không ăn cầm lấy cho nhau vừa lòng
Yêu nhau đứng ở đằng xa, con mắt liếc lại bằng ba đứng gần
Ai về Phú Thọ cùng ta, vui ngày giỗ tổ tháng ba mùng mười
Lên cao chẳng khác đất bằng, đua nhau lũ lượt lên lăng vua Hùng
Thương nhau mấy núi cũng trèo, mấy sông cũng lội, mấy đèo cũng qua
Yêu nhau vạn sự chẳng nề, dẫu trăm chỗ lệch cũng kê cho bằng
Yêu nhau xa cũng nên gần, ghét nhau cách một bàn chân cũng lìa
Yêu nhau chẳng quản lầm than, mấy sông cũng lội, mấy ngàn cũng qua
Phải duyên phải kiếp thì theo, giàu ăn khó chịu lo gì mà lo
Dẫu cho đá nát vàng phai, trăm năm duyên nợ chẳng phai chút nào
Thương nhau tạc một chữ tình, trăm năm thề quyết bạn mình có nhau
Tay nâng chén muối đĩa gừng, gừng cay muối mặn, xin đừng quên nhau
Yêu nhau cau sáu bổ ba, ghét nhau cau sáu bổ ra làm mười
Trăm năm duyên nghĩa vẹn toàn, dầu thương áo rách vá quàng cũng thương
Ước gì anh lấy được nàng, để anh mua gạch Bát Tràng về xây
Xây dọc rồi lại xây ngang, xây hồ bán nguyệt cho nàng rửa chân
Nhớ ai bổi hổi bồi hồi, như đứng đống lửa, như ngồi đống than
Chẳng tham vựa lúa anh đầy, tham năm ba chữ cho tầy thế gian
Đêm qua ra đứng bờ ao, trông cá, cá lặn, trông sao, sao mờ
Hôm nay sum họp trúc mai, tình chung một khắc, nghĩa dài trăm năm
Mình về tôi cũng về theo, sum vầy phu phụ, giàu nghèo có nhau
Bạn nghèo thuở trước chớ quên, vợ cùng kham khổ, chẳng nên phụ tình
Nhớ ai dãi nắng dầm sương, nhớ ai tát nước bên đường hôm nao
Đôi ta cùng bạn chăn trâu, cùng mặc áo vá nhuộm nâu một hàng
Nuôi con khó nhọc đến giờ, trưởng thành con phải biết thờ song thân
Chim trời ai dễ đếm lông, nuôi con ai dễ kể công tháng ngày
Công cha nghĩa mẹ ơn thầy, ngày sau khôn lớn ơn dày biển sâu
Công cha nghĩa mẹ khôn đền, vào thưa, ra gửi mới nên con người
Người ta nguồn gốc từ đâu, có tổ tiên trước rồi sau có mình
Non cao cũng có đường trèo, đường dù hiểm nghèo cũng có lối đi
Dương trần phải ráng làm hiền, đừng trọng bạc tiền bỏ nghĩa bỏ nhân
Làm trai nết đủ năm đường, trước tiên điều hiếu đạo thường xưa nay
Trâu ta ăn cỏ đồng ta, đừng ham cỏ tốt ăn qua đồng người
Thức khuya dậy sớm chuyên cần, quạt nồng ấp lạnh giữ phần đạo con
Ngọc kia chuốt mãi cũng tròn, sắt kia mài mãi cũng còn nên kim
Học là học để làm người, biết điều hơn thiệt biết lời thị phi
Học trò học hiếu học trung, học cho đến mực anh hùng mới thôi
Sông sâu sào ngắn khôn dò, người khôn ít nói, khôn đo tấc lòng
Ở cho có nghĩa có nhân, cây đức lắm chồi, người đức lắm con
Làm người chẳng biết lo xa, trẻ trung đã vậy tuổi già làm sao
Nhị vàng bông trắng lá xanh, gần bùn mà chẳng hôi tanh mùi bùn
Đã sinh ra kiếp ở đời, trai thời trung hiếu đôi vai cho tròn
Dù cho cay đắng trăm điều, cũng không lay được nghĩa tình keo sơn
Nói phải củ cải cũng nghe, khôn chẳng qua lẽ, khỏe chẳng qua lời
Làm người phải đắn phải đo, phải cân nặng nhẹ, phải dò nông sâu
Dù cho đất đổi trời thay, trăm năm vẫn giữ lòng ngay với đời
Khó mà biết lẽ biết trời, biết ăn biết ở hơn người giàu sang
Dù ai nói ngả nói nghiêng, lòng ta vẫn vững như kiềng ba chân
Nói chín thì phải làm mười, nói mười làm chín, kẻ cười người chê
Người sao một hẹn thì nên, người sao chín hẹn thì quên cả mười
Những người tính nết thật thà, đi đâu cũng được người ta tin dùng
Tu thân rồi mới tề gia, lòng ngay nói thật gian tà mặc ai
Cười người chớ vội cười lâu, cười người hôm trước hôm sau người cười
Khôn ngoan tính trọn mọi bề, chẳng cho ai lận, chẳng hề lận ai
Chữ tín thay đức con người, của mượn gìn giữ xong rồi trả ngay
Ai ơi đừng tham của người, lấy một phải trả gấp mười về sau
Của người nhọc đổ mồ hôi, chớ vì tham đắm cướp về tay ta
Vay chín thì trả cả mười, phòng khi túng lỡ có người cho vay
Nói người phải nghĩ đến ta, thử sờ lên gáy xem xa hay gần
Thức lâu mới biết đêm dài, ở lâu mới biết con người có nhân
Phước đức quý hơn bạc vàng, mấy người gian ác giàu sang ích gì?
Con ơi ghi nhớ lời này, công cha, nghĩa mẹ, công thầy chớ quên
Thói thường gần mực thì đen, anh em bạn hữu phải nên chọn người
Người đời ai khỏi gian nan, gian nan có thuở thanh nhàn có khi
Có bột mới gột nên hồ, tay không mà dựng cơ đồ mới ngoan
Con ơi con ngủ đi con, con khóc làm mẹ héo hon tấc lòng
Cơm cha áo mẹ ai ơi, chẳng ăn thua thiệt, chẳng chơi cũng hoài
Anh em ăn ở thuận hoà, chớ điều chếch lệch người ta chê cười
Anh em trên thuận dưới hòa, họ hàng đẹp mặt, mẹ cha vui vầy
Anh em khúc ruột chia hai, mạch còn máu chảy đứt ngoài liền trong
Có anh có chị mới hay, không anh không chị như cây một mình
Chị em trên kính dưới nhường, là nhà có phúc mới đường yên vui
Chồng khôn vợ được đi hài, vợ khôn chồng được nhiều bài cậy trông
Chồng em áo rách em thương, chồng người áo gấm xông hương mặc người
Ví dầu cầu ván đóng đinh, cầu tre lắc lẻo gập ghềnh khó đi
Khó đi mẹ dắt con đi, con đi trường học mẹ đi trường đời
Cây khô chưa dễ mọc chồi, mẹ già chưa dễ ở đời với con
Về thăm đô cũ Đinh Lê, non xanh nước biếc bốn bề như tranh
Tháng Ba nô nức hội Đền, là ngày giỗ Tổ bốn nghìn năm nay
Đem về phụng dưỡng mẹ cha, muôn đời tiếng hiếu người ta còn truyền
Đi đâu cho thiếp đi cùng, đói no thiếp chịu, lạnh lùng thiếp cam
Vợ chồng là nghĩa phu thê, tay ấp, má kề, sinh tử có nhau
Học là học để mà hành, vừa hành vừa học mới thành người khôn
Ngọc kia chẳng giũa chẳng mài, cũng thành vô dụng cũng hoài ngọc đi
Làm người mà được khôn ngoan, cũng nhờ học tập mọi đường mọi hay
Nghề gì đã có trong tay, mai sau rồi cũng có ngày ích to
Trời cao, biển rộng, đất dày, ơn cha nghĩa mẹ, ơn thầy chớ quên
Tằm có lứa, ruộng có mùa, chăm làm trời cũng đền bù có khi
Dạy con, con nhớ lấy lời, trọng cha, kính mẹ, suốt đời chớ quên
Con chẳng chê cha mẹ khó, chó chẳng chê nhà chủ nghèo
Đời cha trồng cây, đời con ăn quả
Bảo vâng, gọi dạ, con ơi, vâng lời sau trước, con thời chớ quên
Giận thì mắng, lặng thì thương
Cây có gốc mới nở ngành xanh ngọn, nước có nguồn mới bể rộng sông sâu
Con ơi, mẹ dặn câu này, chăm lo đèn sách cho tày áo cơm
Đôi ta thương mãi nhớ lâu, như sông nhớ nước, như cành dâu nhớ tằm
Mấy khi khách đến chơi nhà, đốt than, quạt nước, pha trà mời người xơi
Khi đói cùng chung một dạ, khi rét cùng chung một lòng
Đi việc làng giữ lấy họ, đi việc họ giữ lấy anh em
Chị em như chuối nhiều tàu, tấm lành che tấm rách, đừng nói nhau nặng lời
Thờ cha mẹ, ở hết lòng, ấy là chữ hiếu, dạy trong luân thường
Ở cho có đức, có nhân, mới mong thờ tự, được ăn lộc trời
Dao có mài mới sắc, người có học mới khôn
Luyện mãi thành tài, miệt mài tất giỏi
Có cày có thóc, có học có chữ
Dốt đặc còn hơn hay chữ lỏng
Anh em trong nhà đóng cửa bảo nhau
Ăn mặn nói ngay còn hơn ăn chay nói dối
Thật vàng, không sợ lửa
Ăn ngay ở thẳng, chẳng sợ mất lòng
Có đi có lại mới toại lòng nhau
Ăn ngay nói thật mọi tật mọi lành
Chữ tín còn quý hơn vàng
Nhất ngôn ký xuất, tứ mã nan truy
Phải trái phân minh, nghĩa tình trọn vẹn
Một chữ cũng là thầy, nửa chữ cũng là thầy
Một câu nói ngay bằng ăn chay cả tháng
Trách mình trước, trách người sau
Ông bảy mươi học ông bảy mốt
Trọng thầy mới được làm thầy
Tuy rằng xứ bắc, xứ đông, khắp trong bờ cõi cũng dòng anh em
Vợ chồng như đũa có đôi
Vợ có chồng như rồng có mây, chồng có vợ như cây có rừng
Áo năng may năng mới, người năng tới năng thường
Bà con xa không bằng láng giềng gần
Cây có cội, nước có nguồn
Con giàu một bó, con khó một nén
Con khôn nở mặt mẹ cha
Hơi đâu mà giận người dưng
Làm ruộng thì ra, làm nhà thì tốn
Miếng ngon nhớ lâu, lời đau nhớ đời
Người làm nên của, của không làm nên người
Quen tay hay làm
Thắng không kiêu, bại không nản
Trẻ lên ba cả nhà học nói
Trời không đóng cửa ai
Tháng Tám lúa trổ đã đành, tháng Mười cắt hái cho nhanh kịp người
Ai ơi nhớ lấy lời này, nuôi tằm ba lứa, ruộng cày ba năm
Nhờ trời hòa cốc phong đăng, cấy lúa lúa tốt, nuôi tằm tằm tươi
Nhờ trời mưa gió thuận hòa, nào cày nào cấy, trẻ già đua nhau
Chăm làm là đống vàng mười, ai chăm gánh nặng, ai lười trắng tay
Đời người có một gang tay, ai hay ngủ ngày còn được nửa gang
Thế gian giàu bởi chữ cần, có mà lười biếng thì thân chẳng còn
Trách ai đặng cá quên nơm, đặng chim bẻ ná, quên ơn sinh thành
Cháu ơi cháu ngủ cho lâu, mẹ cháu đi cấy đồng sâu chưa về
Yêu nhau từ thuở trong nôi, em nằm em khóc, anh ngồi anh ru
Muốn cho trên thuận dưới hòa, chẳng thà chịu nhục hơn là rẽ nhau
Anh em như tre cùng khóm
Có tình thì đãi người dưng, anh em bất nghĩa thì đừng anh em
Khôn ngoan nhớ đức cha ông, làm nên phải đoái tổ tông phụng thờ
Cho em hái đọt rau dền, nấu tô canh ngọt dâng lên mẹ già
Ra về dặn bạn một hai, đừng có khi thắm khi phai tủi lòng
Anh em tứ hải giao tình, tuy rằng bốn bể như sinh một nhà
Ai ơi chớ vội cười nhau, ngẫm mình cho kỹ trước sau hãy cười
Thương nhau bất luận giàu nghèo, dù cho lên ải xuống đèo cũng cam
Vợ ta dù có quê mùa, thì ta vẫn cứ sớm trưa vui cùng
Học khôn đến chết, học nết đến già
Phồn hoa thứ nhất Long Thành, phố giăng mắc cửi, đường quanh bàn cờ
Mịt mù khói tỏa ngàn sương, nhịp chày Yên Thái, mặt gương Tây Hồ
Rủ nhau đi khắp Long Thành, ba mươi sáu phố rành rành chẳng sai
Gươm vàng rớt xuống Hồ Tây, ơn cha nghĩa trọng công thầy cũng sâu
Dạy con từ thuở tiểu sinh, gần thầy gần bạn tập tành lễ nghi
Tháng Ba cày vỡ ruộng ra, tháng Tư làm mạ mưa sa đầy đồng
Ai ai cùng vợ cùng chồng, chồng cày vợ cấy, trong lòng vui thay
Vác cày ra ruộng hừng đông, tay cầm mồi lửa, tay dòng thừng trâu
Bao giờ cho đến tháng mười, ta đem liềm hái ra ngoài ruộng ta
Gặt hái ta đem về nhà, phơi khô quạt sạch ấy là xong công
Ai lên Phú Thọ thì lên, lên non Cổ Tích, lên đền Hùng Vương
Đức Thọ gạo trắng nước trong, ai về Đức Thọ thong dong con người
Thương nhau múc bát chè xanh, làm tô mì Quảng mời anh xơi cùng
Quê em hai dải cù lao, có dừa ăn trái, có cau ăn trầu
Gặp đây anh nắm cổ tay, anh hỏi câu này, nàng nói làm sao
Tìm em như thể tìm chim, chim bay miền Bắc, đi tìm biển Đông
Em về cắt rạ đánh tranh, chặt tre chẻ lạt cho anh lợp nhà
Chiều chiều ngó ngược ngó xuôi, ngó không thấy mẹ, bùi ngùi nhớ thương
Nhớ con tựa cửa chờ mong, mắt mờ khô lệ mẹ trông con về
Lặng nhìn sợi tóc như sương, vướng trên đầu lược mà thương mẹ già
Lòng mẹ như bát nước đầy, mai này khôn lớn, ơn này tính sao
Ru con giữa buổi chiều đông, để mẹ tát nước giữa đồng đêm nay
Nhác trông con mắt đáng trăm, miệng cười đáng chục, hàm răng đáng nghìn
Dù ai buôn đâu bán đâu, nhớ ngày mở hội rủ nhau mà về
Dù ai buôn bán đâu đâu, hễ trông thấy tháp chùa Dâu thì về
Ai về thăm đất Ninh Bình, mà xem phong cảnh hữu tình nên thơ
Ai là con cháu Rồng Tiên, tháng hai mở hội Trường Yên thì về
Cây đa lá rụng đầu đình, bao nhiêu lá rụng thương mình bấy nhiêu
Qua đồng ghé nón thăm chồng, đồng bao nhiêu lúa, thương chồng bấy nhiêu
Ăn cần ở kiệm
Giàu không hà tiện khó liền tay, khó không hà tiện khó ăn mày
Ít chắt chiu hơn nhiều phung phí
Phí của trời, mười đời chẳng có
Có kiêng có lành, có dành có lúa
Đi đâu mà chẳng ăn dè, đến khi ăn hết lại ghè chẳng ra
Tiết kiệm sẵn có đồng tiền, phòng khi túng lỡ không phiền lụy ai
Một lời nói dối, sám hối bảy ngày
Con chim khôn cả đàn cùng khôn, con chim dại cả đàn cùng dại
Hợp quần gây sức mạnh
Cả bè hơn cây nứa
Bẻ đũa không bẻ được cả nắm
Dẫu xây chín bậc phù đồ, chẳng bằng làm phúc cứu cho một người
Sao cho trong ấm ngoài êm, như thuyền có bến như chim có bầy
Ai về Đồng Tháp mà xem, bông sen, bông súng nở chen lúa vàng
Đố ai mà được như sen, chung quanh cánh đỏ, giữa chen nhị vàng
Hoa sen sao khéo giữ màu, nắng nồng không nhạt, mưa dầu không phai
Ai chơi ta cũng chơi cùng, chơi sen quân tử, chơi tùng trượng phu
Bao giờ cho được thành đôi, như sen Tịnh Đế một chồi hai bông
Có cha mới sinh ra ta, làm nên thời bởi mẹ cha vun trồng
Thờ cha kính mẹ trước sau, anh em hòa thuận mới hầu làm nên
Cha mẹ để của bằng non, không bằng để đức cho con ở đời
Chồng cần, vợ kiệm là tiên, ngông nghênh nhăng nhít là tiền bỏ đi
Cây kia ăn quả ai trồng, sông kia uống nước hỏi dòng từ đâu
Cầm vàng mà lội qua sông, vàng rơi không tiếc, tiếc công cầm vàng
Ai làm cái nón quai thao, để cho anh thấy cô nào cũng xinh
Ba cô cùng ở một nhà, cùng đội nón thắm cùng ra thăm đồng
Chờ chờ, đợi đợi, trông trông, bao nhiêu chờ đợi mặn nồng bấy nhiêu
Chớ chê em xấu em đen, em như nước đục, đánh phèn lại trong
Em là con gái đồng chiêm, gieo mạ cấy lúa, lại thêm trồng màu
Nuôi tằm cần phải có dâu, muốn cho dâu tốt phải mau vun trồng
Lúa khô nước cạn ai ơi, rủ nhau tát nước, chờ trời còn lâu
Muốn cho lúa nảy bông to, cày sâu bừa kĩ phân tro cho nhiều
Em là con gái nhà nông, thấy anh gánh lúa vừa mừng vừa thương
Mất của dễ tìm, mất lòng khó kiếm
Muốn lành nghề chớ nề học hỏi
Làm người ăn tối lo mai, việc mình hồ dễ để ai đo lường
Dao năng liếc thì sắc, người năng chào thì quen
Ta đây như cây giữa rừng, ai lay chẳng chuyển, ai rung chẳng rời
Tham vàng bỏ đống gạch đầy, vàng thì ăn hết, gạch xây nên nhà
Ai ơi cứ ở cho lành, tu thân tích đức để dành về sau
Ai ơi, gương bể khó hàn, chỉ đứt khó nối, người ngoan khó tìm
    """.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }

    /** Cau theo the tho thi xuong dong: luc bat (6 va 8 chu), hai cap luc bat, hoac hai ve dai bang nhau. */
    internal fun verse(text: String): String {
        val words = text.split(' ')
        val breaks = listOf(6, 14, 20).filter { it < words.size && words[it - 1].endsWith(',') }
        val halves = words.size % 2 == 0 && words.size >= 12 && words[words.size / 2 - 1].endsWith(',')
        val at = when {
            words.size in 14..16 && 6 in breaks -> setOf(6)
            words.size == 28 && breaks.size == 3 -> breaks.toSet()
            halves -> setOf(words.size / 2)
            else -> return text
        }
        return words.indices.joinToString("") { i ->
            words[i] + if (i == words.lastIndex) "" else if (i + 1 in at) "\n" else " "
        }
    }

    // Nhay buoc lon qua danh sach de hai ngay lien nhau khong trung chu de
    fun of(date: Calendar): String =
        verse(ALL[((date.get(Calendar.YEAR) * 366 + date.get(Calendar.DAY_OF_YEAR)) * 7919L % ALL.size).toInt()])
}
