# PK — Trang chi tiết bảng chọn widget theo iOS 26, khung xem trước tự nghiêng — Plan

**Mục backlog:** B34 (chủ dự án 2026-12-02). **Bắt đầu:** 2026-12-02. **Trạng thái:** Xong 2026-12-02 (chủ dự án kiểm 14:18).
**Đổi schema Room:** không. **Đổi định dạng DataStore:** không.

**Goal:** Trang chi tiết của bảng chọn widget giống màn "Thêm tiện ích" của iOS 26 (ảnh mẫu `docs/sample_widgets/`, không commit): chữ đầu trang nhỏ, tiêu đề kiểu lớn, mô tả xám; khung xem trước tự nghiêng 3D chậm rãi, có bóng, về phẳng ngay khi đặt tay.
**Architecture:** Chỉ sửa `HomeWidgetPicker.kt`: kiểu chữ của `Detail`, một `Modifier.idleTilt` bọc khung xem trước của từng trang. Không đổi dữ liệu.
**Tech Stack:** Compose (`graphicsLayer`, `Animatable`, `pointerInput` pass Initial).
**Spec:** khảo sát widget iOS + chủ dự án 2026-12-02: 10:39 (bảng chọn theo iOS 26), 10:54 / 10:59 (nghiêng, về phẳng ≤ thời gian nhấn giữ), 11:52 (nút giữ xanh hệ thống).

## Quyết định đã chốt (chủ dự án 2026-12-02)

- **Nút "Thêm tiện ích" giữ xanh hệ thống** (không tô theo loại như iOS; lý do tương phản WCAG). Giữ chốt cũ của PD.
- **Nghiêng:** ±15° hai trục (`rotationX`, `rotationY`), đổi góc ngẫu nhiên mỗi 4–6 giây (chủ dự án 13:53 biên độ, 14:01 chậm còn một nửa; đã thử ±10° / ±20°, 2–3 và 2,5–3,75 giây), chuyển êm; phối cảnh; bóng mềm; chỉ trang đang hiện; đặt tay lên khung xem trước thì về phẳng trong thời gian ≤ `longPressTimeout` (kịp trước lúc PG2 vào kéo); tắt khi máy đặt "Thang thời lượng hoạt ảnh" = 0; áp cho mọi khung xem trước (cả widget app).
- **Trang theo kiểu × cỡ** (Đồng hồ I / số / Thành phố…) làm ở CK (B35), khi có kiểu thứ hai; PK không đổi danh sách trang.

## Thiết kế

- Đầu trang: icon 26 dp + tên 16 sp nửa đậm (trước 32 dp, 18 sp đậm) + nút đóng như cũ.
- Tiêu đề trang: 24 sp đậm, căn giữa, tối đa 2 dòng; mô tả: 15 sp, màu chữ chính alpha 0,6, lề ngang 16 dp, tối đa 3 dòng. Khung xem trước co theo phần còn lại (ST4 `PREVIEW_HEIGHT_FILL`).
- `Modifier.idleTilt(active, shadow)`:
  - Hai `Animatable` góc X / Y. Đang hoạt động: lặp chọn góc đích ngẫu nhiên trong ±`IDLE_TILT_DEG` (15°), khác góc hiện tại ít nhất 40 % biên độ, chạy `tween` 4000–6000 ms `FastOutSlowInEasing` cho cả hai trục cùng lúc.
  - Không hoạt động (trang khác, đang chạm, tắt hoạt ảnh): về 0 bằng `tween(min(IDLE_TILT_FLATTEN_MS = 180, longPressTimeout))`.
  - Chạm: `pointerInput` đọc pass Initial, KHÔNG tiêu thụ (pager, PG2 kéo, bấm vẫn như cũ); có ngón đang nhấn = đang chạm.
  - Bóng: `shadowElevation` 14 dp, hình bo 12 % cạnh ngắn (như thẻ widget) cho widget tự vẽ; widget app (ảnh xem trước tự đo, hình không biết) không có bóng.
  - Phối cảnh: `cameraDistance` theo bề rộng như hiệu ứng vuốt trang (`CAMERA_DISTANCE_FACTOR`).

## Task

- [x] **Task 1 — Kiểu chữ đầu trang / tiêu đề / mô tả.**
- [x] **Task 2 — `idleTilt` + bóng cho khung xem trước.**
- [x] **Task 3 — Tài liệu + kiểm.** `lessons/widgets.md`, BACKLOG (B34), nhật ký. Kịch bản kiểm máy: (1) thẻ lắc chậm, không giật trên Live 4; (2) đặt tay giữ lên thẻ: phẳng ngay, kéo ra lưới đúng chỗ ngón tay như trước; (3) vuốt sang trang khác: trang cũ về phẳng, trang mới bắt đầu nghiêng; (4) bật "Thang thời lượng hoạt ảnh = Tắt": thẻ đứng phẳng; (5) bảng mở từ Today / ngăn xếp (không kéo): vẫn nghiêng, chạm vẫn phẳng.

Không có test (UI; luật dự án chỉ test `domain/layout`). Chủ dự án build `.\gradlew.bat assembleDebug lintDebug installDebug`.

## Nhật ký

| Ngày | Task | Việc | Commit | Kiểm |
|---|---|---|---|---|
| 2026-12-02 | Plan | Viết plan (thiết kế đã duyệt trong chat), làm luôn | | |
| 2026-12-02 | 1–3 | Code xong (chưa commit): chữ đầu trang 16 sp nửa đậm + icon 26 dp, tiêu đề 24 sp đậm, mô tả 15 sp xám; `idleTilt` (±10°, 2–3 s, về phẳng `min(180 ms, longPressTimeout)`, bóng 14 dp cho widget tự vẽ, tắt khi thang hoạt ảnh = 0). UI chưa biên dịch | | Chờ chủ dự án build, kiểm |
| 2026-12-02 | Chỉnh | Chủ dự án 13:46: biên độ ±10° → ±20°, mỗi lượt 2000–3000 → 2500–3750 ms | | Thử |
| 2026-12-02 | Chỉnh | Chủ dự án 13:53: biên độ ±15°, mỗi lượt về 2000–3000 ms | | Biên độ ổn |
| 2026-12-02 | Chỉnh | Chủ dự án 14:01: tốc độ còn một nửa: mỗi lượt 4000–6000 ms | | Chủ dự án kiểm ổn 14:18 |
