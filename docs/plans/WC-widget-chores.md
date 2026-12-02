# WC — Việc vặt widget và bảng chọn — Plan

**Mục backlog:** B38 (chủ dự án 2026-12-02 14:18). **Trạng thái:** ghi việc, chưa viết plan chi tiết. Khi bắt đầu làm: đọc code, viết phần "Thiết kế" + "Task" ngay trong file này, chủ dự án duyệt rồi mới code.
**Đổi schema Room:** chưa rõ (W4 có thể cần cờ "ẩn nhãn" cho widget "App gần đây" trên Home; xem lúc viết plan).

## Việc (lời chủ dự án, 2026-12-02 14:18)

| # | Việc | Ghi chú ban đầu (đọc code sau) |
|---|---|---|
| W1 | Nút X ở sheet xem chi tiết các loại widget: sheet trượt xuống thay vì đột ngột biến mất | `HomeWidgetPicker` → `Detail(onClose)`; xem cách bảng đóng khi bấm "Thêm" / vuốt xuống để dùng cùng hoạt ảnh |
| W2 | Xếp lại ô gợi ý "App gần đây" và "Thời gian sử dụng" về dạng 2 × 2, để cùng một hàng, nằm trên widget Ảnh | `HomeWidgetPicker.FEATURED` (hiện: RECENTS 4 × 2, SCREEN_TIME 4 × 2, PHOTO 4 × 2 trên RECENTS); `packFeatured` ghép đôi 2 × 2 theo thứ tự |
| W3 | Widget Ảnh: ảnh mặc định đẹp hơn, ví dụ cắt từ ảnh nền mặc định vùng có chủ thể là cô gái | Bản xem trước dùng `R.drawable.wp_ios27_1_thumb`; cần ảnh cắt riêng cho 2 × 2 / 4 × 2 (và 4 × 4 nếu có); chủ dự án xem vùng cắt |
| W5 | Bộ widget mặc định của Today: ô 4 × 2 cuối là widget Ảnh thay cho Giờ quốc tế (chủ dự án 2026-12-02 15:33) | `TodayWidget.DEFAULT` hiện: App gần đây 4 × 2, Thời tiết 2 × 2, Lịch 2 × 2, Giờ quốc tế 4 × 2 (CK đổi từ Đồng hồ số 4 × 2); chưa có Ảnh. Chỉ áp cho máy chưa sửa Today; nhớ sửa `config-schema.md` mục 4b |
| W4 | Widget "App gần đây" ở Home ẩn nhãn tên app, nhất quán với Today; chỗ duy nhất hiện nhãn là "App gần đây" của Spotlight (không phải widget) | `HomeRecentsWidget` truyền `showLabels` của lưới Home; Today truyền `cells.showLabels` — kiểm lại vì sao Today đang ẩn |
| W6 | Sheet chọn thành phố (đồng hồ City / Giờ quốc tế): danh sách kết quả tìm kiếm có chiều cao cố định, không co giãn theo số kết quả (chủ dự án 2026-12-02 15:57) | `ClockCityPicker`: `LazyColumn(... .weight(1f, fill = false))` nên cao theo nội dung; gõ tìm thì sheet nhảy cao thấp. Hướng: chiều cao cố định (vd. theo tỉ lệ màn) hoặc `fill = true` |
| W7 | Nhãn tên app dưới icon: chữ nhỏ còn 60 % cỡ hiện tại, áp đúng font của app (chủ dự án 2026-12-02 16:08) | `HomeGridPage.HomeLabel`: `TextStyle` không có `fontFamily` (đang là font hệ thống); font app ở `DsText` (Be Vietnam Pro), còn có SF Pro trong `res/font` — chốt font nào lúc viết plan. Cỡ: `GridMetrics.IconSizing.labelTextSp` 12,5 sp × `labelScale`; 60 % ≈ 7,5 sp, dưới ngưỡng ẩn nhãn `GridMetrics.LABEL_MIN_SCALE` 0,8 (≈ 10 sp) nên phải xem lại luật này. Các chỗ nhãn khác: App Library (`HomeLibrary` `sz.labelSp`), thư mục, `HomeRecentsWidget` |
| W8 | Kéo widget mới từ bảng chọn thả xuống lần đầu: dấu "−" thoáng hiện phía sau widget rồi mới nhảy lên trên (chủ dự án 2026-12-02 16:08) | **Nguyên nhân (đọc code):** phiên kéo widget mới dùng id tạm âm (`HomeWidgetPicker`: `TEMP_ID_BASE - seq`); thả xuống thì `settle` đặt `settlingId` = id tạm. DB ghi hàng mới với id thật, ô thật hiện ngay trên lưới nhưng `isHidden(idThật)` = false nên không bị ẩn (khác kéo widget có sẵn: cùng id nên ô bị ẩn tới khi bay xong). Ô thật vẽ dấu "−" (lò xo hiện) dưới ảnh nổi đang bay (lớp phủ trên lưới) → thấy dấu sau widget; ảnh nổi bay xong biến mất → dấu "nhảy" lên trên. Hướng sửa: ẩn ô mới tới khi bay xong (ánh xạ id tạm → id thật khi DB phát lại, hoặc ẩn widget mới đúng loại ở ô đích) |

## Nhật ký

| Ngày | Việc | Commit | Kiểm |
|---|---|---|---|
| 2026-12-02 | Ghi 4 việc theo lời chủ dự án | | |
| 2026-12-02 | Thêm W5 (mặc định Today: Ảnh thay Giờ quốc tế) | | |
| 2026-12-02 | Thêm W6 (sheet thành phố: danh sách tìm kiếm cao cố định) | | |
| 2026-12-02 | Thêm W7 (nhãn app 60 %, đúng font), W8 (dấu "−" sau widget mới thả; đã tra nguyên nhân) | | |
