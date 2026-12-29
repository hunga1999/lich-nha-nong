# Thời Tiết

Ứng dụng Android xem thời tiết kèm lịch âm dương, viết bằng Kotlin. Tác giả: Nguyễn Đức Hưng.

## Tính năng

**Thời tiết**
- Thời tiết theo vị trí hiện tại hoặc địa điểm đã lưu
- Nhiệt độ, cảm giác, độ ẩm, gió, chất lượng không khí
- Dự báo 24 giờ (biểu đồ nhiệt độ và khả năng mưa) và 7 ngày
- Thông báo sắp mưa, bản tin buổi sáng, lời nhắc theo dự báo
- Tự cập nhật mỗi 15, 30, 45 hoặc 60 phút

**Lịch và nhắc nhở**
- Lịch tháng dương kèm âm lịch, giờ hoàng đạo, ngày lễ Việt Nam
- Tiết khí hiện tại và ngày sang tiết kế tiếp
- Ngày cần nhớ theo âm lịch hoặc dương lịch, lặp hằng năm hoặc chỉ một lần
- Gợi ý nhanh khi thêm ngày: Giỗ, Sinh nhật, Ngày cưới, Hẹn
- Tạo nhắc nhanh: chạm vào ngày rồi bấm "Tạo nhắc", hoặc giữ tay vào ngày
- Nhắc mùng 1, rằm và nhắc trước ngày cần nhớ

**Giao diện**
- Widget thời tiết và widget lịch
- Ba kiểu: bình thường, kính trong, kính mờ
- Màu chữ: tự động theo ảnh nền, trắng, vàng, xanh, hồng hoặc tự pha
- Hiệu ứng chữ: bóng, phát sáng, chuyển sắc
- Màu lịch riêng cho ngày thường, cuối tuần, vòng hôm nay; màu nền cho ngày cần nhớ, lễ lớn, lễ thường
- Mỗi theme ngày lễ có bộ màu mặc định riêng (khi màu chữ để Tự động)
- Bảng chọn màu có vòng tròn màu, ARGB, nhập được mã #AARRGGBB
- Cỡ chữ trong app và trên widget: nhỏ, vừa, lớn
- Tab Cài đặt gom toàn bộ thiết lập
- Hình nền theo thời tiết, hình vẽ sẵn hoặc ảnh của bạn
- Tự đổi nền dịp Tết, Giỗ Tổ, 30/4 – 1/5, 2/9, Trung thu, Vu lan, Tết Dương lịch, Valentine, 8/3, 20/10, 1/6, 20/11 và Giáng sinh (tắt được)

## Cài đặt

1. Trên điện thoại, mở trang [bản phát hành mới nhất](https://github.com/hunga1999/thoi-tiet-android/releases/latest) và tải file `.apk`.
2. Mở file vừa tải. Nếu máy hỏi, cho phép trình duyệt cài ứng dụng không rõ nguồn gốc.
3. Bấm **Cài đặt**, mở app và cho phép quyền vị trí.

## Yêu cầu

- Android 8.0 (API 26) trở lên
- Để build: JDK 17 trở lên, Android SDK 35

## Build

Mở dự án bằng Android Studio, hoặc chạy:

```bash
./gradlew testDebugUnitTest   # chạy test
./gradlew assembleRelease     # build APK
```

APK nằm ở `app/build/outputs/apk/release/`. Bản release chưa cấu hình khoá ký, cần ký bằng `apksigner` trước khi cài.

Nếu đường dẫn dự án có dấu tiếng Việt và build hoặc test bị lỗi, hãy chép dự án sang đường dẫn không dấu rồi chạy lại.

## Quyền

| Quyền | Dùng để |
|---|---|
| Internet | Tải dữ liệu thời tiết |
| Vị trí | Lấy thời tiết nơi bạn đang ở |
| Vị trí khi chạy nền | Cập nhật widget và thông báo khi đã đóng app |
| Thông báo | Báo mưa, bản tin, nhắc ngày |

## Dữ liệu

Dữ liệu thời tiết từ [open-meteo.com](https://open-meteo.com). Âm lịch tính theo thuật toán của Hồ Ngọc Đức (múi giờ +7).

## Giấy phép

Mã nguồn mở theo giấy phép [MIT](LICENSE).
