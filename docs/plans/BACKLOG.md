# Việc còn lại (backlog)

> DC (2026-11-25). Mỗi việc một dòng, kèm nguồn. Bắt đầu làm một mục: chủ dự án duyệt → viết plan `plans/<ID>-<slug>.md` → xong thì chuyển dòng xuống "Đã xong" kèm tên plan. Mục lục plan: [README.md](README.md).

## Đang mở

| # | Việc | Loại | Ưu tiên | Nguồn | Ghi chú |
|---|---|---|---|---|---|
| B4 | Mở rộng kéo từ Thư viện: gộp thư mục khi thả lên app / thư mục; kéo từ kết quả tìm kiếm; kéo nhiều app một lúc | Tính năng | — | `LD-library-drag.md` (ngoài phạm vi) | |
| B5 | Lối "Sắp xếp lại màn hình chính" trong Cài đặt cho người đã có bố cục | Tính năng | — | FL, WF (ngoài phạm vi) | AG (2026-11-26): Cài đặt → Chung gom app thành thư mục theo nhóm; sắp xếp lại cả màn hình vẫn chưa có |
| B6 | Thẻ xác nhận xóa trên máy dưới Android 12: nền là kính mờ tĩnh (`dsGlass(frosted = …)`) thay cho nền tối trong suốt | Lỗi hiển thị | Thấp | `PD-picker-menus-dialogs.md` (ngoài phạm vi), ảnh Live 4 | Theo quyết định "dưới API 31 chỉ mờ tĩnh" |
| B7 | Kiểm TalkBack (K1 mục 5c) | Kiểm | — | `PG4-home-perf-and-device-checks.md` | Chủ dự án bỏ qua 2026-11-23 |
| B8 | Nhãn tên dưới widget tự vẽ như iOS (dùng phần đáy để trống của thẻ vuông) | Tính năng | — | `PW-menu-block-widget-square-font.md` (ngoài phạm vi), FL Q9 | |
| B30 | Chạm widget đơn ở chế độ sửa: mở tùy chọn của widget (Thời tiết: địa điểm; widget app có cấu hình lại) như iOS | Tính năng | — | SA Q10 (ngoài phạm vi) | |
| B31 | Today: widget app của app đang ẩn vẫn hiện (ô đơn và con của ngăn xếp); Home đã ẩn tạm (P3-7) | Riêng tư | — | Đọc code SA 2026-12-01 | Theo luật "app ẩn không lộ ở màn nào khác" |
| B33 | Luật ưu tiên khi kéo thả trên Home: icon / thư mục thấp nhất, widget theo diện tích; item thấp hơn bị dời, bằng / cao hơn đứng yên (thay luật "widget là vật cản, chồng ≥ 2 widget thì từ chối" của G2c / WS) | Hành vi | — | Chủ dự án 2026-12-01 | Chưa chốt: item nhỏ thả lên item lớn đi đâu, cùng ưu tiên, so theo diện tích, icon có lấp chỗ widget vừa rời |
| B37 | Pin 4 × 2 (4 vòng như iOS): khảo sát thêm nguồn pin thiết bị ghép nối trước khi làm | Khảo sát | — | Khảo sát widget iOS 2026-12-02 | Chủ dự án gác 2026-12-02 |
| B43 | Dưới API 31: kính mờ tĩnh của thẻ Today / ô Thư viện gây cú khựng > 33 ms lúc mở / đóng (đo PF: tắt kính 16 → 4, 37 → 19). Vẽ kính rẻ hơn mà giữ hình (lát ảnh mờ vẽ thẳng thay vì lấy mẫu lớp ghi lại), đo bằng `measure-home.ps1 -Scenario today|library` | Hiệu năng | — | Chủ dự án 2026-12-03 16:38 (giữ kính, ghi backlog) | `PF-home-scroll-perf.md` |

## Chờ anh dvha (tick khi merge lên `master`)

| # | Việc | Nguồn |
|---|---|---|
| D1 | RA phần giao diện: menu nhấn giữ ở Thư viện và Tìm kiếm, mục "Thêm vào Màn hình chính" (anh dvha đã làm, chưa đẩy lên) | `AGENTS.md` (TF Task 5) · Kiểm 2026-11-26 (sau merge `master` `016c6d0`): chưa có (không có chuỗi "Thêm vào Màn hình chính", chưa có `TF-test-fixes.md`) |
| D2 | LD Task 4: kiểm tay kéo app từ Thư viện ra Home | `LD-library-drag.md` · Kiểm 2026-11-26: plan vẫn "chờ kiểm tay", không có commit mới |
| D4 | Tài liệu cho kính sau icon kiểu Kính (`core/glass/compose/IconGlass.kt`, `IconGlassShader.kt`, công tắc `noIconGlass` / `noIconShader`, commit `7abcbcf`, `5f716ae`): chưa có plan / docs | `git log --author=dvha` (2026-11-26) |

## Hoãn

| # | Việc | Lý do | Nguồn |
|---|---|---|---|
| B15 | Cài đặt → Vị trí: "Cập nhật vị trí" lưu chữ "Vị trí hiện tại" khi `reverse` (OWM `geo/1.0/reverse`) lỗi, cập nhật im lặng chỉ đổi tên khi đi xa > 5 km | Chủ dự án 2026-11-26: bỏ khỏi việc cần làm; khóa đã ghi thẳng trong `buildTypes` nên chỉ còn khi mạng lỗi / 429. Cần thì đổi cách gọi (proxy, thử lại `reverse` khi chưa có tên) | Chủ dự án 2026-11-26, `LocationSettingsViewModel.updateAutoPlace`, `CurrentLocationUpdater` |
| H1 | Home nhiều trang (> 5) còn khựng lúc dựng trang mới (baseline profile, trang nhẹ hơn khi dựng) | Chủ dự án kiểm Oppo thấy ổn (2026-11-25); làm khi mượn được máy lag để xác nhận nguyên nhân (anh Nam báo còn lag) | `SW-home-swipe-smoothness.md` Task 4 |

## Đã bỏ

| Việc | Quyết định |
|---|---|
| B14: ghép hình nền cài sẵn với preset theme (`wp_ios27_1..3`, `wp_sunset`) | Chủ dự án 2026-11-26: bỏ, vì B19 bỏ luôn màn chọn preset theme |
| B10: kính cho widget Today ngoài 4 widget đầu | Chủ dự án 2026-11-26: giữ nguyên (`GLASS_BUDGET = 4` tính theo thứ tự danh sách, xóa / kéo widget thì widget kế lên có kính) |
| Kính mờ tĩnh kiểu XML cho mọi bề mặt còn lại dưới API 31 | Chủ dự án 2026-11-25: dưới API 31 chỉ mờ tĩnh cho qua, tập trung API 31+ (`AGENTS.md`) |

## Đã xong (gần đây)

| Việc | Plan |
|---|---|
| B42: Hiệu năng cuộn Home / Today / Thư viện trên Live 4: widget nền đặc vẽ vào lớp riêng, nhịp widget chỉ ở trang hiện + đứng khi kéo, kim giây dùng chung một nhịp, bỏ khung vẽ thừa sau mỗi nhịp, không vẽ Home dưới Today / Thư viện đã mở hẳn; script đo so app mẫu cùng phiên (`ref:`), kịch bản `today` / `library` (chủ dự án đo 2026-12-03) | `PF-home-scroll-perf.md` |
| B39–B41: Font SF Pro Display đồng nhất phía launcher (gồm CC, trừ Cài đặt / Onboarding); Today bỏ thanh tìm kiếm, vuốt xuống ở đầu danh sách mở tìm kiếm + nảy, viên "+" / "Xong" như Home; bỏ màn chọn ảnh + kho ảnh riêng của widget Ảnh (chủ dự án kiểm 2026-12-03) | `UF-font-today-search.md` |
| B38: Việc vặt widget / bảng chọn: X trang chi tiết trượt xuống, App gần đây + Thời gian sử dụng 2 × 2 trên Ảnh, ảnh mặc định widget Ảnh (cắt từ `wp_night_street`) + hỏi quyền ảnh khi thêm, App gần đây không nhãn, Today mặc định có Ảnh 4 × 2, sheet tìm thành phố cao cố định, nhãn icon 9,5 sp SF Pro Display, hết dấu "−" sau widget mới thả (chủ dự án kiểm 2026-12-02) | `WC-widget-chores.md` |
| B9: `GridMetricsTest` hỏng (không biên dịch vì `GridPreset.P5X6` đã bỏ, 4 ca đỏ sẵn): sửa số cùng WC W7 (2026-12-02) | `WC-widget-chores.md` |
| B36: Lịch theo ảnh mẫu iOS 26 nền trắng đặc: Ngày 2 × 2, Tháng 2 × 2 (mới, `calendar_month`), Tiếp theo 4 × 2 có sự kiện hôm nay (quyền lịch xin khi chạm nửa trái widget), âm lịch cho vi / zh / ko (chủ dự án kiểm 2026-12-02) | `CM-calendar-ios.md` |
| B35: Đồng hồ kiểu iOS 26 nền đặc trắng / đen (không kính): Đồng hồ III 2 × 2 (thay mặt kim cũ), Đồng hồ số 2 × 2, Thành phố, Giờ quốc tế 2 × 2 / 4 × 2, kim giây khi widget hiện, chạm đổi thành phố (danh sách offline), bảng chọn theo kiểu × cỡ; bỏ Đồng hồ số 4 × 2 khỏi bảng chọn; Screen Time bỏ kính (chủ dự án kiểm 2026-12-02) | `CK-clock-faces.md` |
| B34: Trang chi tiết bảng chọn widget theo iOS 26: chữ đầu trang / tiêu đề / mô tả, khung xem trước tự nghiêng 3D ±15° (4–6 giây một lượt) + bóng, về phẳng khi chạm (chủ dự án kiểm 2026-12-02) | `PK-picker-detail-ios26.md` |
| B26: Khung widget cao 4 hàng (Home, Today mã `l`, ngăn xếp) và widget Screen Time 4 × 4 có lưới 6 app (chủ dự án kiểm 2026-12-02) | `ST4-screen-time-large.md` |
| B32: Sắp lại `docs/`: mục lục `README.md`, tài liệu hiện hành vào `reference/` + `research/`, đánh dấu lịch sử, sửa link (chủ dự án kiểm 2026-12-01) | `DO-docs-layout.md` |
| B29: Widget app trong ngăn xếp (Home + Today), chạm ngăn xếp ở chế độ sửa mở "Sửa ngăn xếp"; vòng sửa 1: kính phóng dư đều, khung widget chung, bóng ảnh kéo (chủ dự án kiểm 2026-12-01) | `SA-stack-app-widgets.md` |
| Kéo icon / thư mục giữ đúng chỗ ngón tay nhấn như widget, lật trang cùng luật widget (chủ dự án kiểm 2026-12-01) | Không có plan riêng (`HomeDragState.start`, `updateEdge`); bài học ở `lessons/drag-and-layout.md` |
| B28: Luật đẩy dồn icon nhất quán: thả lên icon thì đẩy dây chuyền tới ô trống gần nhất (R1), trang kín tràn đúng 1 icon sang đầu trang kế, không sắp lại cả trang (R2), ẩn / gỡ / "Xóa khỏi Màn hình chính" để lại ô trống (R3b); Gom nhóm ứng dụng vẫn dồn (chủ dự án kiểm 2026-12-01) | `PU-icon-push-rules.md` |
| B27: Khởi động lại máy thì mất hết danh sách app (máy sếp): log `AppListDiag` + script `tools/debug/app-list-diag.ps1`; tái hiện bằng lỗi giả lập (đọc danh sách lỗi / rỗng) và sửa tự đọc lại; nút cuối Onboarding về Home; widget Screen Time 2 × 2 / 4 × 2 (chủ dự án kiểm 2026-11-30) | `ST-screen-time-and-fixes.md` |
| B24: Bấm xin quyền (Vị trí / Danh bạ / Thông báo) thì luôn hiện hộp của app trước, "Cấp quyền" mới mở hộp hệ thống; đã từ chối 2 lần thì "Cấp quyền" mở thẳng Cài đặt như cũ; lời nhắn xin quyền ngắn lại (chủ dự án kiểm 2026-11-29) | `PA-permission-ask-first.md` |
| B25: Ngăn xếp widget (Smart Stack) trên Home và Today: gộp khi thả vào giữa widget cùng cỡ, vuốt dọc, chấm, menu + chế độ Sửa ngăn xếp, Xoay vòng thông minh (chủ dự án kiểm 2026-11-30) | `SS-smart-stack.md` |
| B13: Widget của app khác phủ sát thẻ kính (bỏ padding mặc định 8dp của `AppWidgetHostView`, bù cỡ báo cho provider) và thu nhỏ đều khi nội dung tràn ô (chủ dự án kiểm 2026-11-27) | `B13-appwidget-fit.md` |
| B23: Thời tiết: Open-Meteo (bản miễn phí) làm nguồn dự phòng khi OWM lỗi; giữ bộ icon, không ghi nguồn trên giao diện (chủ dự án kiểm 2026-11-27) | `WM-weather-fallback.md` |
| B22: Widget thời tiết: nút làm mới (icon xoay vòng siêu nhỏ, góc dưới phải); Cài đặt → Thời tiết thêm "Làm mới sau" 1h / 3h / 6h / 9h / 12h / 1 ngày, mặc định 1 ngày (chủ dự án kiểm 2026-11-27) | `WR-weather-refresh.md` |
| B21: Hộp "Đặt làm màn hình chính" (`DefaultLauncherPromptController`) hiện chồng lên hộp "Cấp quyền" (PM) (chủ dự án kiểm 2026-11-27) | `WR-weather-refresh.md` |
| B20: Widget thời tiết chưa có quyền vị trí: bấm thì xin quyền (cấp xong tự cập nhật vị trí, không mở bảng); quyền Vị trí / Danh bạ bị chặn thì hộp "Đóng / Cấp quyền" nói rõ lý do, ở mọi chỗ xin quyền (chủ dự án kiểm 2026-11-27) | `PM-permission-flow.md` |
| B19: Bỏ màn "Màn hình chính mặc định" (Cài đặt → hàng `settings_hub_theme` → `ThemeSettingsActivity`, chọn preset Liquid Glass 27 / Classic 26 / Minimal / Dark Pro) cùng logic preset; bước THEME của Onboarding đổi thành chọn kiểu icon (G2b, chủ dự án chốt 2026-11-26) (chủ dự án kiểm 2026-11-27) | `TR-remove-theme-presets.md` |
| B11: Nút "−" (ẩn / xóa app) ở edit mode: hoạt ảnh phóng to khi vào, thu nhỏ khi ra edit mode (chủ dự án kiểm 2026-11-27) | `WR-weather-refresh.md` |
| B12: Ẩn nhãn ("Hiện tên" tắt) thì icon trong thư mục vẽ lệch (chủ dự án kiểm 2026-11-27) | `FX-folder-polish.md` |
| B16: Mở thư mục: Home phía sau bảng không mờ (chỉ trong bảng mờ) (chủ dự án kiểm 2026-11-27) | `FX-folder-polish.md` |
| B17: Bắt đầu kéo app (từ menu nhấn giữ) còn dư ảnh icon ở chỗ cũ (chủ dự án kiểm 2026-11-27) | `FX-folder-polish.md` |
| B18: Icon trong thư mục to hơn icon ngoài Home (chủ dự án kiểm 2026-11-27) | `FX-folder-polish.md` |
| B3: bố cục lần đầu gom sẵn thư mục theo nhóm (thay bước Onboarding, chủ dự án bỏ) + mục "Gom nhóm ứng dụng" trong Cài đặt → Chung | `AG-app-groups.md` |
| WS: kéo widget đè lên widget khác thì đổi chỗ (anh dvha, kiểm A17 2026-11-25) | `WS-widget-swap.md` |
| B2: Thư viện chỉ tìm app; Spotlight lúc gõ chia section cuộn được (Lối tắt, Danh bạ, Cài đặt, Đề xuất), mọi section thẻ kính thật; "Gần đây" ở ô trống trong thẻ kính; thanh tìm kiếm Today kính thật (chủ dự án đã kiểm) | `SP-spotlight-sections.md` |
| D3 · G2: pager dừng lệch khi kéo icon về trang cuối (chủ dự án kiểm ổn 2026-11-26) | `PG4-home-perf-and-device-checks.md` (K1 mục 1a) |
| Kéo widget từ trang danh sách, "App gần đây" trên Home, bố cục lần đầu (chủ dự án đã kiểm) | `WF-widget-drag-first-run.md` |
| Bảng chọn widget cao tối đa, giữ là kéo ngay, chữ trắng menu, thẻ xác nhận chung chặn chạm (chủ dự án đã kiểm) | `PD-picker-menus-dialogs.md` |
| Đồng bộ tài liệu, mục lục, backlog | `DC-docs-sync.md` |
| Widget Pin tự vẽ kiểu iOS (chủ dự án đã kiểm) | `BW-battery-widget.md` |
| Hộp thoại hết khung mờ thừa; nút "+" / "Xong" của Today dạng kính (chủ dự án đã kiểm) | `DW-dialog-window-glass.md` |
| B1 menu nhấn giữ chặn chạm; widget tự vẽ vuông; font Inter cho widget; tắt nhãn giữ vị trí hàng (chủ dự án đã kiểm) | `PW-menu-block-widget-square-font.md` |
