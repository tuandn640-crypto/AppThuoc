# Nhắc uống thuốc (Android)

Tính năng: nhắc bằng thông báo đúng giờ (nút "Đã uống" / "Nhắc lại sau 10 phút"), danh sách liều theo ngày,
thống kê, lặp lại hằng ngày / mỗi N ngày / theo thứ (T2, T4, T6...). Dữ liệu lưu trong máy.

## Cách 1 – Không cần cài gì (khuyên dùng)
1. Tạo repo mới trên github.com, upload toàn bộ thư mục này (giữ nguyên thư mục .github).
2. Vào tab Actions > "Build APK" > Run workflow (hoặc tự chạy khi push).
3. Chạy xong, tải artifact "ThuocApp-APK" > giải nén ra app-debug.apk > copy sang điện thoại > mở để cài
   (cho phép "Cài đặt từ nguồn không xác định").

## Cách 2 – Android Studio
Open thư mục này > chờ Gradle sync > Build > Build APK(s) > file ở app/build/outputs/apk/debug/app-debug.apk.
