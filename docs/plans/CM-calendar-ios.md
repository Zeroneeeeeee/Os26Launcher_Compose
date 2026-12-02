# CM — Lịch theo ảnh mẫu iOS 26: Ngày, Tháng 2 × 2, 4 × 2 có sự kiện, âm lịch — Plan

**Mục backlog:** B36 (chủ dự án 2026-12-02). **Bắt đầu:** 2026-12-02. **Trạng thái:** Xong 2026-12-02 (chủ dự án kiểm 16:08). **Plan duyệt:** 2026-12-02 15:42.
**Đổi schema Room:** không (kiểu mới `calendar_month` = `WidgetKind` mới). **Đổi định dạng DataStore:** không (Today nhận thêm mã loại).
**Quyền mới:** `READ_CALENDAR` (xin theo luật PA, chỉ khi người dùng chạm widget 4 × 2).

**Goal:** Nhóm Lịch giống ảnh mẫu iOS 26 như nhóm Đồng hồ (CK): nền trắng đặc, chữ không bóng. "Ngày" 2 × 2 (thứ đỏ + tháng xám, ngày rất to, âm lịch xám), "Tháng" 2 × 2 mới (lưới tháng, hôm nay chấm đỏ), 4 × 2 "Tiếp theo" (bên trái thứ, ngày, âm lịch và sự kiện sắp tới trong ngày; bên phải lưới tháng). Âm lịch hiện theo ngôn ngữ (Việt, Trung, Hàn).
**Architecture:** Như CK: `WidgetKind.CALENDAR_MONTH` thuộc nhóm `CALENDAR`, renderer Canvas nền đặc (`cardColor`, `shadow = false`). Âm lịch: `android.icu.util.ChineseCalendar` + `DateFormat` skeleton theo ngôn ngữ (offline). Sự kiện: `CalendarEventsHub` (như `ScreenTimeWidgetHub`) đọc `CalendarContract.Instances` khi có widget 4 × 2 đang hiện, đọc lại mỗi phút và khi lịch đổi (`ContentObserver`).
**Spec:** khảo sát + chủ dự án 2026-12-02: 15:12 ("lịch làm y hệt" đồng hồ), 15:39 (âm lịch như ảnh, mở rộng cho nước dùng âm lịch; 4 × 2 có thật, xin quyền lịch, tra cách iOS hiện sự kiện). Ảnh mẫu `docs/sample_widgets/` (không commit): `40b21e42` Ngày, `8f74b18b` Tháng, `32f86e68` Tiếp theo 4 × 2.

## Ảnh mẫu và iOS (tra 2026-12-02)

- **Ngày 2 × 2:** dòng trên "Thứ 4" (đỏ) + "Tháng 12" (xám) căn giữa; số ngày đen rất to giữa thẻ; dưới là âm lịch "24/10" (xám).
- **Tháng 2 × 2:** "THÁNG 12" đỏ + "24/10" xám ở đầu; hàng tên thứ (T2 … CN), lưới ngày; hôm nay chấm tròn đỏ chữ trắng; cột T7, CN xám.
- **Tiếp theo 4 × 2:** trái: "THỨ 4" đỏ + "24/10" xám, số ngày to, dưới là sự kiện; phải: "THÁNG 12" đỏ + lưới tháng như bản Tháng. Không có sự kiện: "0 sự kiện hôm nay" (xám).
- iOS (Up Next / Calendar widget, tra mạng): mỗi sự kiện có vạch màu theo màu lịch, tên sự kiện đậm, giờ bên dưới xám; widget vừa hiện 2–3 sự kiện sắp tới.

## Hiện trạng (đọc code 2026-12-02)

- `WidgetKind.CALENDAR`: 2 × 2 `CalendarSmallRenderer` (thứ đỏ, ngày to, tháng), 4 × 2 `CalendarMediumRenderer` (ngày + lưới tháng, đầu tuần theo locale). Nền thẻ kính, chữ trắng có bóng.
- Chạm widget Lịch: `onWidgetTapped` → `appRepository.openCalendar()`.
- `PermissionRequester` / `PermissionKind` (PA: hộp của app trước hộp hệ thống; bị chặn thì mở Cài đặt). Manifest chưa có `READ_CALENDAR`.

## Quyết định đã chốt (chủ dự án 2026-12-02)

- Nền trắng đặc, chữ không bóng, giống ảnh mẫu (như CK).
- Kiểu: Ngày 2 × 2 (`calendar` 2 × 2, vẽ lại), Tháng 2 × 2 (`calendar_month` mới), Tiếp theo 4 × 2 (`calendar` 4 × 2, vẽ lại, có sự kiện).
- **Âm lịch:** hiện khi ngôn ngữ app là tiếng Việt, tiếng Trung hoặc tiếng Hàn (các nước dùng âm lịch); ngôn ngữ khác bỏ dòng âm lịch.
- **Sự kiện (4 × 2):** xin `READ_CALENDAR`. Chưa có quyền: chỗ sự kiện hiện "Chạm để xem sự kiện"; chạm nửa trái widget (cột ngày + dòng đó) → hộp xin quyền (PA), nửa phải (lưới tháng) mở app Lịch (chủ dự án 15:57). Có quyền: chạm mở app Lịch.

## Thiết kế

- **Âm lịch** (`ui/widget/LunarDate.kt`): `ChineseCalendar` đặt theo ngày dương; chuỗi bằng `android.icu.text.DateFormat.getInstanceForSkeleton(lịch âm, "Md", locale)` (vi "24/10", zh "十月廿四", ko theo mẫu Hàn). Ngôn ngữ được hiện: `vi`, `zh`, `ko`. Tính lại khi đổi ngày.
- **Sự kiện** (`CalendarEventsHub`): `Instances` từ bây giờ tới hết hôm nay (sự kiện cả ngày của hôm nay tính), bỏ sự kiện đã hủy / đã từ chối; tối đa 3, xếp theo giờ bắt đầu; trường: tên, giờ bắt đầu–kết thúc hoặc "Cả ngày", màu (`DISPLAY_COLOR`). Đọc trên IO; `acquire` / `release` theo ô đang hiện; đọc lại mỗi phút (nhịp `WidgetTicker`) và khi `ContentObserver` báo đổi. Không có quyền: trạng thái `NoAccess`.
- **4 × 2:** cột trái (≈ 45 %): thứ đỏ + âm lịch xám, ngày to, rồi tối đa 2 sự kiện (vạch màu dọc + tên đậm + giờ xám) hoặc "0 sự kiện hôm nay" / "Chạm để xem sự kiện"; cột phải: tên tháng đỏ + lưới tháng (như bản Tháng). Bản xem trước bảng chọn: dữ liệu mẫu cố định (1 sự kiện mẫu), không đọc lịch.
- **Bảng chọn:** nhóm Lịch: Ngày 2 × 2, Tháng 2 × 2, Tiếp theo 4 × 2 (tiêu đề / mô tả theo iOS: "Ngày", "Tháng", "Tiếp theo"; 9 ngôn ngữ).
- **Màu:** dùng lại `clock_light_card`, `clock_light_ink`, `clock_dim`; đỏ `widget_accent` (`#FF453A` → đổi sang đỏ iOS sáng `#FF3B30` cho nền trắng).

## Task

- [x] **Task 1 — Loại `calendar_month` + nhóm + `when` đầy đủ + chuỗi.**
- [x] **Task 2 — Âm lịch (`LunarDate`).**
- [x] **Task 3 — Renderer nền trắng: Ngày, Tháng, Tiếp theo (chưa có sự kiện: dòng "0 sự kiện hôm nay").**
- [x] **Task 4 — Quyền lịch + `CalendarEventsHub` + sự kiện ở 4 × 2 + chạm widget.**
- [x] **Task 5 — Tài liệu + kiểm.** `room-schema.md` (`className`), `config-schema.md` (mã Today), Launcher-Features, lessons, BACKLOG. Kịch bản: ba kiểu ở Home / Today / ngăn xếp; đổi ngôn ngữ (vi / zh / en: âm lịch hiện / ẩn); 4 × 2 chưa cấp quyền → chạm → hộp PA → cấp → sự kiện hiện; thêm / xóa sự kiện trong app Lịch → widget đổi trong vòng 1 phút; qua nửa đêm đổi ngày.

## Rủi ro

- `ChineseCalendar` của ICU tính theo giờ Trung Quốc (+8); âm lịch Việt (+7) / Hàn (+9) lệch 1 ngày ở vài năm hiếm (ngày sóc rơi gần nửa đêm). Chấp nhận, ghi trong lessons.
- `CalendarContract` trên một số ROM (ColorOS) trả màu / trạng thái khác; lọc theo `STATUS_CANCELED` và `SELF_ATTENDEE_STATUS`.

## Nhật ký

| Ngày | Task | Việc | Commit | Kiểm |
|---|---|---|---|---|
| 2026-12-02 | Plan | Viết plan, chờ duyệt | | |
| 2026-12-02 | Plan | Chủ dự án duyệt 15:42 | | |
| 2026-12-02 | 1–5 | Code xong (chưa commit): `calendar_month` + nhóm Lịch (Ngày, Tháng, Tiếp theo); `LunarDate` (ICU, vi / zh / ko); `CalendarEventsHub` (Instances, ContentObserver, quyền `READ_CALENDAR` theo PA khi chạm widget 4 × 2); `CalendarWidgetRenderers` viết lại nền trắng (`MonthGrid` dùng chung), bản xem trước một sự kiện mẫu; chuỗi 9 ngôn ngữ (đổi tiêu đề: Ngày / Tiếp theo; thêm Tháng); màu `cal_red` `#FF3B30`; docs. UI chưa biên dịch | | Chờ chủ dự án build, kiểm |
| 2026-12-02 | 3 | Chủ dự án 15:57: chỉ xin quyền khi chạm nửa trái widget 4 × 2 (cột ngày + dòng "Chạm để xem sự kiện"); nửa phải (lưới tháng) vẫn mở app Lịch. Ô widget ghi chỗ chạm xuống (`pointerInput`, pass `Initial`, không tiêu thụ) vào `CalendarEventsHub.lastTapLeftHalf`; `HomeActivity.onWidgetClick` đọc cờ này | | Chờ chủ dự án kiểm |
| 2026-12-02 | — | Chủ dự án kiểm xong 16:08; commit | | Đạt |
