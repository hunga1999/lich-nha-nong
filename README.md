# Lịch Nhà Nông

Lịch âm dương và thời tiết cho bà con Việt Nam: xem ngày, xem tiết khí, biết trời sắp mưa hay nắng trước khi ra đồng.

Ứng dụng Android, viết bằng Kotlin. Miễn phí, mã nguồn công khai. Tác giả: Nguyễn Đức Hưng.

## Cài đặt

1. Trên điện thoại, mở trang [bản phát hành mới nhất](https://github.com/hunga1999/lich-nha-nong/releases/latest) và tải file `.apk`.
2. Mở file vừa tải. Nếu máy hỏi, cho phép trình duyệt cài ứng dụng không rõ nguồn gốc.
3. Bấm **Cài đặt**, mở app và cho phép quyền vị trí.

Cần Android 8.0 trở lên.

## Cách dùng

App có ba tab ở cuối màn hình.

### Lịch

- Lịch tháng dương kèm âm lịch, giờ hoàng đạo, ngày lễ Việt Nam
- Nhật thực, nguyệt thực nhìn thấy ở nơi bạn đứng và các trận mưa sao băng lớn, có báo trước
- Thêm ngày cần nhớ theo âm hoặc dương lịch, lặp hằng năm hoặc chỉ một lần
- Gợi ý nhanh: Giỗ, Sinh nhật, Ngày cưới, Hẹn
- Tạo nhắc nhanh: chạm vào ngày rồi bấm "Tạo nhắc", hoặc giữ tay vào ngày

### Thời tiết

- Thời tiết nơi bạn đang đứng hoặc địa điểm đã lưu
- Nhiệt độ, cảm giác, độ ẩm, gió, chất lượng không khí
- Dự báo 24 giờ (biểu đồ nhiệt độ và khả năng mưa) và 7 ngày
- Âm lịch, tiết khí hiện tại và ngày sang tiết kế tiếp
- Hiệu ứng trời như thật: mưa, sấm sét, bão, tuyết, sương, nắng, sao, cầu vồng; mặt trời và trăng chạy theo giờ, trăng đúng pha từng ngày

### Cài đặt

- **Thông báo:** báo sắp mưa, bản tin buổi sáng, nhắc mùng 1, rằm và ngày cần nhớ
- **Giao diện:** 6 kiểu: giấy dó, toàn cảnh, sơn mài, bình thường, kính trong, kính mờ
- **Cỡ chữ:** nhỏ, vừa, lớn, chỉnh riêng cho app và widget
- **Hình nền:** theo thời tiết, hình có sẵn, kho 348 tranh Việt Nam (vẽ và dựng 3D), ngẫu nhiên mỗi ngày hoặc ảnh của bạn; màu chữ đổi theo ảnh, tranh tự đổi cảnh ngày và đêm
- **Màu chữ:** chạm vào ô màu có sẵn, hoặc pha bằng vòng tròn màu, ARGB, mã `#AARRGGBB`
- **Hiệu ứng chữ:** bóng, phát sáng, chuyển sắc
- **Màu lịch:** ngày thường, cuối tuần, vòng hôm nay, nền ngày lễ và ngày cần nhớ
- **Tự cập nhật:** mỗi 15, 30, 45 hoặc 60 phút
- Chỉnh khó nhìn thì bấm **Đưa màu và cỡ chữ về mặc định**

## Widget

Có widget thời tiết, widget lịch tháng và widget **lịch bloc** (tờ lịch xé hằng ngày: ngày dương, ngày âm, can chi, trực, giờ hoàng đạo, việc nên làm và nên tránh, hướng xuất hành, thời tiết, ca dao tục ngữ, ngày này năm xưa). Trên lịch bloc, chạm dải bên trái để lùi ngày, dải bên phải để sang ngày, chạm số ngày để về hôm nay; còn ba mẫu nhỏ 2×3 chỉ có ngày tháng năm dương lịch và âm lịch; để yên khoảng nửa phút thì widget lịch tự về hôm nay. Vào **Cài đặt → Thêm widget ra màn hình chính**.

## Hình nền ngày lễ

App tự đổi nền và bộ màu vào dịp Tết, Giỗ Tổ, 30/4 – 1/5, 2/9, Trung thu, Vu lan, Tết Dương lịch, Valentine, 8/3, 20/10, 1/6, 20/11 và Giáng sinh. Có thể tắt trong Cài đặt.

## Quyền

| Quyền | Dùng để |
|---|---|
| Internet | Tải dữ liệu thời tiết |
| Vị trí | Lấy thời tiết nơi bạn đang ở |
| Vị trí khi chạy nền | Cập nhật widget và thông báo khi đã đóng app |
| Thông báo | Báo mưa, bản tin, nhắc ngày |

Toạ độ chỉ được gửi tới dịch vụ thời tiết Open-Meteo và dịch vụ tra tên địa điểm của máy. Ngày cần nhớ lưu ngay trên điện thoại.

## Dành cho người lập trình

Cần JDK 17 trở lên và Android SDK 35.

```bash
./gradlew testDebugUnitTest   # chạy test
./gradlew assembleRelease     # build APK
```

APK nằm ở `app/build/outputs/apk/release/`. Bản release chưa cấu hình khoá ký, cần ký bằng `apksigner` trước khi cài.

Nếu đường dẫn dự án có dấu tiếng Việt và build hoặc test bị lỗi, hãy chép dự án sang đường dẫn không dấu rồi chạy lại.

## Dữ liệu

Dữ liệu thời tiết từ [open-meteo.com](https://open-meteo.com). Âm lịch tính theo thuật toán của Hồ Ngọc Đức (múi giờ +7).

## Nguồn hình

Tranh trong app được vẽ bằng mã Python hoặc dựng 3D bằng Blender, với sự hỗ trợ của AI. Bản đồ trong hình nền ngày Giỗ Tổ (`wall_hungking.webp`) lấy từ [Flag map of Vietnam.svg](https://commons.wikimedia.org/wiki/File:Flag_map_of_Vietnam.svg) (phạm vi công cộng).

## Giấy phép

Miễn phí cho mọi người dùng, **không được dùng để kiếm tiền**. Dùng lại mã nguồn phải ghi công khai tên tác giả. Xem [giấy phép](GIAY-PHEP.md).
