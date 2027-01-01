# CLAUDE.md

Hướng dẫn cho Claude Code (claude.ai/code) khi làm việc với mã nguồn trong repo này.

"Lịch Nhà Nông" là app lịch âm dương và thời tiết cho Android: viết bằng Kotlin, dùng View truyền thống (không Compose), một module `:app`, package `com.example.thoitiet`, minSdk 26. Thư viện lúc chạy chỉ có androidx core, activity và work; đọc JSON bằng `org.json`, gọi mạng bằng `HttpURLConnection`.

## Lệnh

Cần JDK 17 trở lên và Android SDK 35 (`local.properties` trỏ tới SDK).

**Đường dẫn có dấu:** khi thư mục chứa repo có chữ tiếng Việt, `gradlew` và `gradlew.bat` trên Windows lỗi `ClassNotFoundException: GradleWrapperMain`. Khi đó gọi thẳng Gradle 8.11.1 (trong Git Bash):

```bash
G=$(echo ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)   # phải đặt JAVA_HOME trước
"$G" assembleRelease   # -> app/build/outputs/apk/release/app-release-unsigned.apk
```

Test và lint còn phải chạy trên một bản sao đặt ở đường dẫn không dấu. Chép `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `local.properties`, `app/build.gradle.kts` và `app/src` sang đó rồi chạy:

```bash
"$G" --parallel :app:testDebugUnitTest :app:lintDebug --continue
"$G" :app:testDebugUnitTest --tests "com.example.thoitiet.LunarCalendarTest.tetNguyenDan"   # chạy một test
```

Ở đường dẫn không dấu thì `./gradlew` chạy bình thường. Bản release được rút gọn mã và chưa có cấu hình ký: phải ký APK bằng `apksigner` rồi mới cài được.

Test là JUnit 4 chạy trên JVM, không có Robolectric, nên chỉ thử được phần không đụng tới lớp của Android. Giữ phần logic đó trong các object thuần (`LunarCalendar`, `LunarRules`, `Almanac`, `Holidays`, `Advice`, `RandomOrder`...) và truyền ngày vào qua tham số.

## Quy ước

- Ghi chú trong code viết tiếng Việt **không dấu**. Chữ hiện cho người dùng viết tiếng Việt có dấu, phần lớn ghi thẳng trong Kotlin và layout chứ không nằm trong `strings.xml`.
- `versionName` trong `app/build.gradle.kts` cố ý kèm tên tác giả (hiện ở trang thông tin ứng dụng của Android).

## Kiến trúc

**Trạng thái nằm trong SharedPreferences.** Không có cơ sở dữ liệu hay ViewModel. `WeatherRepository` vừa tải và lưu thời tiết, vừa giữ cài đặt (prefs `weather`); tạo ra rất nhẹ nên cần ở đâu thì tạo ở đó. Các tệp prefs khác: `previews` (dự báo của các nơi đã lưu), `places`, `events`, `notify` (những gì đã gửi), `wallpaper`, `calendar_widget`, `tear_widget`.

**Luồng thời tiết.** `fetch()` lưu nguyên JSON của Open-Meteo; `cached()`/`latest()` mỗi lần đọc lại phân tích theo giờ hiện tại. Nhờ vậy các giờ đã qua tự rơi ra, và sau 3 tiếng thì số đo "hiện tại" được thay bằng dự báo của giờ này (`isForecast`). Trường mới thêm phải đọc kiểu có thể thiếu, vì dữ liệu do bản cũ lưu không có. `cached()` trả về null khi dự báo đã hết hạn; `latest()` vẫn trả về để giao diện báo cho người dùng. `fetch()` chỉ dành cho nơi đang xem; các nơi đã lưu đi qua `preview()`, không được ghi đè lên dữ liệu kia.

**Chạy nền.** `WeatherWorker` (định kỳ, cộng thêm lần chạy ngay `NOW`) tải dữ liệu, vẽ lại widget và gọi `Notifier.run`. `NotifyAlarm` reo đúng giờ người dùng chọn để lời nhắc ngày vẫn chạy khi mất mạng, rồi gọi cập nhật. `BootReceiver` đặt lại lịch cho cả hai. Mỗi ý là một thông báo ngắn riêng (`Notifier.morningNotes`, `reminderNotes`), chỉ tin đầu có chuông. `Notifier.run` có thể được gọi từ bất kỳ chỗ nào trong số đó: hàm này có khóa đồng bộ và tránh gửi trùng nhờ prefs `notify`.

**Widget.** Gồm `WeatherWidget`, `CalendarWidget`, `TearWidget` (lịch bloc xé từng tờ) và ba kiểu nhỏ trong `TearMiniWidget.kt`.
- Đổi dữ liệu hoặc giao diện xong thì gọi `WeatherWidget.updateAll` và `CalendarWidget.updateAll`; hàm sau vẽ lại luôn mọi widget lịch bloc.
- `WeatherWidget`, `CalendarWidget` và `TearWidget` làm việc trên một luồng chung `WidgetThread` (trong `WeatherWidget.kt`), dùng `goAsync()` trong `onReceive`.
- Không bao giờ xếp việc WorkManager từ `onUpdate`: WorkManager lại gọi `onUpdate`, thành vòng lặp vô tận.
- Xem ngày hay tháng khác chỉ là tạm: sau 30 giây có hẹn giờ đưa `CalendarWidget` và `TearWidget` về hôm nay, và một hẹn giờ khác vẽ lại lúc nửa đêm.
- `TearWidget` lật tờ bằng `partiallyUpdateAppWidget` để tờ cũ trượt ra, khoảng 900 ms sau thì vẽ lại toàn bộ.

**Giao diện app.** `MainActivity` chứa ba tab (lịch, thời tiết, cài đặt) trong cùng layout `activity_main.xml`. `CalendarTab` lo tab lịch; tab thời tiết và cài đặt nằm ngay trong `MainActivity`.

**Hình thức** do ba thứ ghép lại:
- `UiStyle` gồm 6 kiểu: PAPER, SCENE, LACQUER có bộ `Skin` riêng; NORMAL, CLEAR, FROST áp dụng qua `Glass`. Hiệu ứng kính động cần Android 13 trở lên và hơn 3 GB RAM; còn lại dùng hình tĩnh thay thế. Sửa phần này phải xem cả hai đường, vì máy ảo nhỏ chỉ hiện bản thay thế.
- `Wallpaper`: `selected` là lựa chọn của người dùng, `chosen` cho ngày lễ được ghi đè, `effective` xử lý thêm chế độ ngẫu nhiên để ra ảnh của hôm nay. Muốn biết hình đang hiện thật thì dùng `effective`.
- Màu chữ và màu lịch: theo người dùng chọn; không chọn thì theo bộ màu kèm ảnh (`Palette.holidays`, rồi `PicturePalettes`); không có nữa thì tính từ ảnh.

- Ngày cần nhớ mặc định có ô nền đặc, màu lấy từ `Palette.eventFrom` theo ảnh đang hiện; người dùng chọn màu khác thì theo `rememberFill`.

**Hiệu ứng trời** (tab thời tiết). `Sky` là phần tính toán thuần: chọn hiệu ứng theo mã trời, sức mưa, sức gió, pha trăng, lúc sét đánh.
- `ArtView` có hai đường vẽ: `SkyShader` (AGSL, Android 13+ và máy hơn 3 GB RAM) và nét vẽ Canvas đơn giản cho máy còn lại. GPU không theo kịp thì `ArtView` tự đổi sang đường đơn giản. Sửa hiệu ứng phải xem cả hai đường.
- Thứ tự `Sky.Effect` là số hiệu ứng (`kind`) trong shader, không được đảo.
- Hiệu ứng chạy ở cả ba tab: kiểu không có `Skin` dùng một `skyArt` nằm sau cả ba trang; kiểu có `Skin` dùng tranh đầu trang của từng tab, riêng tab cài đặt dùng `skyArt`.
- Kính trong và kính mờ để lọt hiệu ứng phía sau khi `Glass.open` bật: giữa tấm kính vẽ bán trong suốt, mép vẫn đặc để bẻ cong cảnh.
- `RimView` vẽ nước, tuyết đọng, sương giá, hơi nồm và ánh phản chiếu trên các khung của ba kiểu không có `Skin`; nó không tự hẹn giờ mà vẽ theo nhịp của `ArtView`. Chuyển động do `RimPhysics` (Kotlin thuần, có test) tính; mức nhẹ hay mạnh chỉnh ở `RimPhysics.Level`.
- `Tilt` đọc cảm biến gia tốc khi app đang mở để nước chảy và ánh sáng theo độ nghiêng của máy.
- Nồm suy từ nhiệt độ, độ ẩm và tháng (`Sky.damp`), vì Open-Meteo không có.
- `SkyWidget` vẽ một khung hình đứng yên của cùng hiệu ứng lên nền `WeatherWidget`, cũng có hai đường vẽ; dông thì chọn đúng lúc có tia sét.
- Bản máy tính và bản web lấy shader từ `SkyShader.kt` bằng script `tools/sinh-du-lieu.mjs` của bản máy tính. Sửa shader xong phải chạy lại script đó; script thay theo chuỗi trong `main` nên đổi tên hàm hay điều kiện ở đó thì sửa cả script.
- Open-Meteo không có mã bão nên bão suy từ sức gió (`Sky.gale`). Cầu vồng chỉ hiện khi vừa tạnh mưa (`Weather.justRained`), có nắng và mặt trời còn thấp.
- Mặt trời (`Sky.Sun`) và trăng (`Sky.Moon`) đi từ trái sang phải theo giờ mọc, lặn và pha trăng của Open-Meteo (dữ liệu cũ chưa có trăng thì tính theo ngày âm); `MainActivity.skyTick` tính lại mỗi phút khi app đang mở. Ngày hay đêm trong app lấy theo `Sky.isDay`. Chùm tia nắng chỉ có khi trời có mây.
- Mặt trời và trăng thật chỉ vẽ khi nền là màu trơn hoặc tranh có bầu trời (`Wallpaper.Picture.sky`); hình ngày lễ và kiểu có `Skin` thì không.
- Nền tranh tự hợp với buổi (`Wallpaper.suit`, `Relight`): xóa mặt trời, mặt trăng vẽ sẵn theo bảng `PictureLights.ALL`, tranh ngày đổi thành cảnh đêm khi trời tối và ngược lại với `PictureLights.DARK`. Thêm tranh có mặt trời, trăng hoặc tranh cảnh đêm thì thêm vào hai bảng đó. Ảnh của người dùng giữ nguyên.
- Nhật thực, nguyệt thực tính trong máy (`Eclipse`, không cần mạng), cùng mưa sao băng hiện trong lịch và thông báo qua `SkyEvents`.
- Thử các loại trời: `assembleThu` ra app riêng "Thử thời tiết" (`com.example.thoitiet.thu`, mã ở `app/src/thu`), có nút "Thử trời" để chọn cảnh. `MockApi` trả JSON dạng Open-Meteo qua móc `Testing` trong `WeatherRepository.download`; app chính không bao giờ đặt `Testing`. Lời nhắc và giờ trên màn hình vẫn theo giờ thật.

**Lời nhắc.** `Advice.today` chọn câu theo dự báo và theo buổi (`NiceDays.slot`: sáng, trưa, chiều, tối). Số cao nhất, thấp nhất là của cả ngày, nên câu nóng, lạnh sau buổi sáng còn phải xét nhiệt độ hiện tại.

**Âm lịch.** `LunarCalendar` dùng thuật toán của Hồ Ngọc Đức ở múi giờ UTC+7, nên có năm cố ý khác lịch Trung Quốc. `LunarRules` giữ các trường hợp đặc biệt của ngày cần nhớ: tháng nhuận không bao giờ khớp, ngày 30 lùi về 29 ở tháng thiếu, và 29/2 lùi về 28/2.

## Thêm một bức tranh

Các ảnh `lich_*` trong `drawable-nodpi` dùng chung cho lịch bloc và kho hình nền ngẫu nhiên. Ảnh mới cần:
1. Một dòng trong `TearPhotos.ALL`. Thứ tự có ý nghĩa: hai ngày liền nhau không được cùng một nơi. Khóa hình nền chính là vị trí trong mảng này.
2. Tên ở đúng vị trí đó trong `PictureGallery.NAMES`.
3. Bộ màu trong `PicturePalettes.kt`, tệp này do `tranh-ve/art/g/bang_mau.py` sinh ra (script để ngoài repo).

Hình nền `wall_*` mới không thuộc ngày lễ trong `Wallpaper.presets` cũng cần bộ màu, đặt trong `Palette.holidays` hoặc `PicturePalettes`. `FeatureTest` kiểm tra có đủ bộ màu và đủ số tên (trong đó ghi cứng số phần tử của `Palette.holidays`), nhưng không kiểm tra tên có đặt đúng vị trí hay không. README có ghi số ảnh trong kho (348), nhớ sửa theo.

Hình nền dựng 3D (`wall3_<khóa>`, khóa `<khóa>3d`, tên "… 3D") cũng là ô thêm bên cạnh hình vẽ. Riêng ngày lễ mỗi dịp chỉ có một hình `wall_<khóa>`. `tranh-ve/art/h/dua_nen.py` lo việc chép ảnh và thêm ô, sau đó chạy `bang_mau.py`.

Tranh dựng 3D (`lich3_<tên>`, đặt tên "… 3D") là bức thứ hai của cùng nơi đó, thêm vào chứ không thay tranh vẽ `lich_<tên>`. `tranh-ve/art/h/dua_vao.py` lo bước 1 và 2: luôn nối vào cuối mảng để khóa hình nền đang dùng không bị lệch.
