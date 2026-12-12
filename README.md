# AI Study Mentor (Android Studio · Kotlin · View Binding · Firebase · Gemini 2.5 Flash)

Dự án Android Studio hoàn chỉnh được xây dựng theo **Lab 13 — Dựng AI Study Mentor từng bước (62 bước, 11 giai đoạn A–K, 8 mốc chạy thử)**.

## 1. Cấu hình bắt buộc trước khi chạy

### A. Firebase (Chưa đính kèm `google-services.json`)
1. Mở [Firebase Console](https://console.firebase.google.com) → tạo dự án tên **AI Study Mentor**.
2. Thêm ứng dụng Android với package name chính xác: `com.example.aistudymentor`.
3. Tải file `google-services.json` thật và đặt vào thư mục `app/google-services.json`.
4. Bật **Authentication** → Sign-in method → **Email/Password**.
5. Bật **Firestore Database** (ví dụ vùng `asia-southeast1`) và publish nội dung file `firestore.rules`.
6. Bật **Firebase Storage** và publish nội dung file `storage.rules` (tách riêng `allow read` theo chủ sở hữu và `allow write` có giới hạn `< 5 MB`).

### B. Gemini API Key
1. Lấy API key từ [Google AI Studio](https://aistudio.google.com).
2. Mở file `local.properties` ở thư mục gốc dự án và thay `YOUR_API_KEY` bằng khóa thật:
   ```properties
   GEMINI_API_KEY=AIza...
   ```
3. Android Studio sẽ tự điền `sdk.dir=...` khi mở dự án.

### C. Tạo Android Virtual Device (AVD)
1. Mở **Device Manager** trong Android Studio → **Create Virtual Device** (API 24–35, khuyến nghị API 34/35).
2. Sync Gradle → Build → Run.

## 2. 8 Mốc chạy thử (Lab 13)

| Mốc | Bước | Nội dung kiểm thử |
|-----|------|-------------------|
| 1 | Bước 9 | Khung dự án chạy trên máy ảo, `BuildConfig.GEMINI_API_KEY` đọc được |
| 2 | Bước 30 | Đăng ký (kiểm tra mật khẩu yếu), Onboarding 3 lựa chọn, BottomNav 3 tab, Đăng xuất/Đăng nhập |
| 3 | Bước 38 | Hỏi Gemini 2.5 Flash, nhận 6 mục có cấu trúc, lưu Firestore, xử lý mất mạng / sai key |
| 4 | Bước 40 | Bộ nhớ đệm (CACHE MISS → CACHE HIT khi hỏi lại không dấu/khác khoảng trắng) |
| 5 | Bước 45 | Chọn ảnh bằng Photo Picker, nén JPEG, gửi Base64 `inlineData` tới Gemini |
| 6 | Bước 51 | Lịch sử, tìm kiếm không dấu, lọc theo môn & đánh dấu sao, xem lại offline |
| 7 | Bước 57 | Quiz 5 câu do AI sinh, phản hồi tức thì, khóa chọn lại, lưu `QuizResult`, bắt lỗi JSON hỏng |
| 8 | Bước 61 | Nghiệm thu cuối toàn bộ luồng + Dashboard biểu đồ cột & nhận xét |
