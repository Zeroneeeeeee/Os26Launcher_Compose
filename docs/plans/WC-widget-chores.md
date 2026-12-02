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

## Nhật ký

| Ngày | Việc | Commit | Kiểm |
|---|---|---|---|
| 2026-12-02 | Ghi 4 việc theo lời chủ dự án | | |
| 2026-12-02 | Thêm W5 (mặc định Today: Ảnh thay Giờ quốc tế) | | |
