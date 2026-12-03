# Bài làm Applied AI

Họ tên: Trần Võ Hữu Tài
Mã sinh viên: N24DTCN074
Lớp: HCM-KS24-CNTT1
Repository: HCM-KS24-CNTT1_AppliedAI_DanhGiaNangLuc_TranVoHuuTai
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot): Gemini (Antigravity)

## 1. Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| # | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
|---|---|---|---|---|
| 1 | Đọc mã nguồn và tìm nguyên nhân 3 lỗi B1, B2, B3 | Chỉ ra 3 lỗi ở `BookRepository.java` (thiếu `author` và `lower()`), `LoanService.java` (`plusWeeks` thay vì `plusDays`, `- 1` thay vì `+ 1`) | Giữ nguyên phân tích vì khớp chính xác với đặc tả Mục 3.4 và mã nguồn | Chạy `.\gradlew.bat test` nền (`BUILD SUCCESSFUL`) và đối chiếu trực tiếp mã nguồn |
| 2 | Sửa tối thiểu 3 lỗi B1, B2, B3 (Mục 4.1) | Cập nhật JPQL tìm kiếm trong `BookRepository` và sửa 2 dòng logic ngày/số bản trong `LoanService` | Giữ vì sửa gọn, đúng nguyên nhân, không làm thay đổi API có sẵn | Chạy `.\gradlew.bat test` và gọi API local `/api/books?keyword=holmes`, `hawking`, `/api/loans`, `/api/loans/1/return` |
| 3 | Triển khai API gia hạn `POST /api/loans/{id}/renew` (Mục 4.2.1) | Thêm endpoint trong `LoanController` và `LoanService.renew` kiểm tra lần lượt 404, `ALREADY_RETURNED`, `OVERDUE`, `RENEW_LIMIT` | Giữ, kiểm tra kỹ điều kiện `dueDate.isBefore(today)` để hạn đúng hôm nay vẫn gia hạn được | Chạy `LibraHubFeatureTest` (3 test case gia hạn) và gọi `POST /api/loans/5/renew`, `/api/loans/2/renew` trên `librahub.jar` |
| 4 | Triển khai API `GET /api/readers/{email}/loans?status=` (Mục 4.2.2) | Tạo `ReaderController`, `ReaderLoanResponse`, chuẩn hoá email, tính `status`, `overdueDays`, `lateFee` | Giữ và bổ sung `@EntityGraph(attributePaths = "book")` ở `LoanRepository` để tránh lỗi lazy load khi `open-in-view=false` | Chạy `LibraHubFeatureTest` và gọi API local với `status=OVERDUE`, `RETURNED`, `INVALID` |
| 5 | Viết test tự động cho Mục 4.1 và 4.2 | Sinh `LibraHubFeatureTest.java` (7 test); lần chạy đầu fail ở `$.items` do nhầm tên trường của `PageResponse` | Sửa `$.items` thành `$.content` cho khớp `PageResponse.java`, giữ nguyên các assertion nghiệp vụ | Chạy `.\gradlew.bat test` (9/9 test xanh) và `.\gradlew.bat bootJar` (`BUILD SUCCESSFUL`) |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
|---|---|---|---|
| B1 | `src/main/java/vn/rikkei/libra/book/BookRepository.java` (dòng 13–14): JPQL chỉ lọc `b.title like concat('%', :kw, '%')`, thiếu `b.author` và phân biệt hoa thường | Đổi sang `lower(b.title) like lower(concat('%', :kw, '%')) or lower(b.author) like lower(concat('%', :kw, '%'))` | `LibraHubFeatureTest#b1_timSachKhongPhanBietHoaThuongVaTheoTacGia`; `GET /api/books?keyword=holmes` và `keyword=hawking` trả 200 đúng số sách |
| B2 | `src/main/java/vn/rikkei/libra/loan/LoanService.java` (dòng 39): dùng `today.plusWeeks(LOAN_DAYS)` khiến hạn trả cộng 14 tuần | Đổi thành `today.plusDays(LOAN_DAYS)` (cộng 14 ngày) | `LibraHubFeatureTest#b2_muonSachHanTraLa14Ngay`; `POST /api/loans` trả `dueDate = borrowedAt + 14 ngày` |
| B3 | `src/main/java/vn/rikkei/libra/loan/LoanService.java` (dòng 51): khi trả sách trừ `book.getAvailableCopies() - 1` | Đổi thành `book.getAvailableCopies() + 1` | `LibraHubFeatureTest#b3_traSachTangSoBanConLen1`; `POST /api/loans/1/return` làm `availableCopies` của sách 1 tăng từ 3 lên 4 |

## 3. Tính năng AI POST /api/ai/recommendations (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra
