# UF — Font đồng nhất phía launcher, Today vuốt xuống để tìm kiếm, dọn màn chọn ảnh — Plan

> Làm theo `docs/AGENTS.md` và `docs/Workflow.md`: code từng Task, báo cáo, chờ chủ dự án xác nhận mới tick và sang Task sau. Không test tự động (trừ planner thuần); chủ dự án build và kiểm tay.

**Bắt đầu:** 2026-12-03 · **Plan duyệt:** 2026-12-03 09:12 (chủ dự án: làm một mạch tới chỗ cần chủ dự án)
**Trạng thái:** Xong 2026-12-03 (chủ dự án kiểm Task 1–3 "có vẻ ổn"; Task 4 chủ dự án duyệt xóa, chưa build sau khi xóa)
**Mục backlog:** B39 (font), B40 (Today vuốt tìm kiếm), B41 (dọn màn chọn ảnh). **Máy:** Oppo PKD130 + Vsmart Live 4. **Đổi schema Room:** không. **Đổi khóa DataStore:** không.

## Việc (chủ dự án 2026-12-03 08:52)

| # | Việc |
|---|---|
| U1 | Rà mọi chỗ trong launcher (trừ màn Cài đặt) để chữ dùng chung một font như nhãn ứng dụng (SF Pro Display, WC W7) |
| U2 | Today View bỏ thanh tìm kiếm; vuốt xuống khi danh sách đang ở đầu thì mở tìm kiếm như Home |
| U3 | Dọn code màn chọn ảnh của widget Ảnh (`PhotoWidgetActivity`): anh dvha đã đổi cơ chế (widget lấy ảnh ngẫu nhiên từ thư viện), màn này không còn chỗ nào mở |

## Quyết định đã chốt (chủ dự án 2026-12-03, trả lời câu hỏi)

1. U1: chỉ phía launcher. Thành phần dùng chung của hệ thống thiết kế (hộp thoại, sheet, ô tìm, nút, hàng) đọc font theo màn đang vẽ: launcher = SF Pro Display, màn Cài đặt giữ Be Vietnam Pro.
2. U1 phạm vi: Home, Today, Thư viện, Spotlight / tìm kiếm, thư mục, menu nhấn giữ, bảng chọn widget, sheet Thời tiết / thành phố, Sửa ngăn xếp, **Trung tâm điều khiển** (bảng CC và màn sửa ô `CustomizeTilesActivity`). Không đổi: màn Cài đặt (kể cả các màn cài đặt của CC: `ControlCenterSettingsActivity`, `EdgeSettingsActivity`, `NightShiftSettingsActivity`), Onboarding. Widget tự vẽ đã là SF Pro (PW); widget của app khác không đụng.
3. U2 bố cục: theo cách Home làm (Home luôn chừa chỗ viên edit mode ở đỉnh lưới): **giữ hàng của thanh cũ**, viên "+" / "Xong" vẫn ở hàng đó, danh sách không dịch khi vào / ra chế độ sửa. Ngoài chế độ sửa, hàng đó để trống. **Sửa 09:45:** hàng chỉ cao bằng viên "+" / "Xong" (`PILL_TOUCH_DP`), không cao theo thanh tìm kiếm cũ nữa. **Sửa 09:56 (theo Home thật):** đỉnh danh sách = max(thanh trạng thái, viên + khe 2 dp) như `gridTopPx` của `HomeScreen`; viên nằm giữa mép trên màn và hàng widget đầu, chồng lên vùng thanh trạng thái; chế độ sửa của Today ẩn thanh trạng thái như Home; đỉnh tính theo `systemBarsIgnoringVisibility` để không nhảy khi thanh ẩn / hiện.
4. U2 công tắc: vuốt ở Today theo công tắc "Vuốt xuống để tìm kiếm" của Home (`HomeToggles.swipeDownSearch`); tắt công tắc thì Today không mở tìm kiếm bằng vuốt.
5. U3: chủ dự án hỏi dọn được không → khảo sát trong Task 4, liệt kê file / chuỗi cần xóa kèm lý do để chủ dự án duyệt (không tự xóa).

## Thiết kế (Claude 2026-12-03, đọc code sơ bộ)

### U1 — font

- **Hiện trạng:** chữ phía launcher đến từ 2 nguồn. (a) Thành phần DS (`core/designsystem/compose/`: `DsDialogs`, `DsSearchField`, `DsRow`, `DsButton`, `DsSegmented`, `DsSlider`, `DsSmall`, `DsTextField`, `DsNavBar`) dùng `DsTextStyles` có `fontFamily` Be Vietnam Pro gắn cứng. (b) Chữ tự dựng `TextStyle(...)` không đặt `fontFamily` (= font hệ thống): `SearchOverlay` (10 chỗ), `HomeLibrary` (7), `HomeWidgetPicker` (7), `HomeToday` (3), `RemoveAppDialog` (3), `HomeStackEditor` (3), `HomeSearchPill` (2), `HomeFolderPanel` (2), `HomeEditMode` (2), `HomeAppWidgetCell` (2), `CcParts` (2), `HomeIconMenu` (1), `HomeHello` (1, đang Be Vietnam Pro Bold), cộng các chỗ dùng `DsTextStyles` trực tiếp ở `WeatherSheetController`, `CitySearchDialog`, `ClockCityPicker`, `HomeWidgetPicker`, `CustomizeTilesActivity`, `WallpaperTile`.
- **Cơ chế:** `CompositionLocal` mới `LocalDsFontFamily` (mặc định Be Vietnam Pro, ở `DsText.kt`). Thành phần DS và chỗ dùng `DsTextStyles` đọc font qua hàm `@Composable` (`DsTextStyles.body` → `dsStyle(DsTextStyles.body)` gắn `fontFamily = LocalDsFontFamily.current`); chữ tự dựng phía launcher đặt `fontFamily = LocalDsFontFamily.current`. Gốc của các màn launcher cung cấp SF Pro Display: `setContent` của `HomeActivity` (gồm Today, Thư viện, Spotlight, bảng chọn, sheet, `dsDialogs`), `PanelComposeView` của bảng CC, `CustomizeTilesActivity`. Màn Cài đặt và Onboarding không cung cấp → giữ Be Vietnam Pro, không phải sửa.
- **Code (2026-12-03):** `DsTextStyles.headingLarge … sectionHeader` thành getter `@Composable @ReadOnlyComposable` đọc `LocalDsFontFamily` (không phải sửa ~80 chỗ gọi; Cài đặt nhận mặc định Be Vietnam Pro). Chữ tự dựng: thêm `fontFamily = LocalDsFontFamily.current` (41 chỗ, 12 file); `HomeSearchPill.pillWidth` đo cùng font; "Xin chào" vẽ trong DrawScope nên dùng thẳng `DsTextStyles.SfProDisplayFamily`. Gốc cung cấp SF Pro: `HomeActivity.setContent` (bọc cả khối, thụt lề lại), `PanelComposeView` (CC), `CustomizeTilesActivity`.
- Họ `SfProDisplayFamily` (WC W7, `ui/widget/WidgetText.kt`) chuyển về `core/designsystem/compose/DsText.kt` (tầng DS, không để `core` phụ thuộc `ui`) và thêm độ đậm Bold (tệp `sf_pro_display_bold` đã có) cho chữ đậm (tiêu đề sheet, "Xin chào").
- Hộp thoại dùng chung (xin quyền, xác nhận) theo màn đang mở: ở launcher là SF Pro, ở Cài đặt là Be Vietnam Pro.
- Chữ không Latin (Thái, Hindi, Nhật, Hàn) rơi về font hệ thống như WC W7. Line height của `DsTextStyles` giữ nguyên số (theo Figma), chỉ đổi họ font: cần kiểm chữ có bị cắt không.

### U2 — Today vuốt xuống để tìm kiếm

- **Hiện trạng:** `HomeToday` vẽ `TodaySearchBar` ở hàng trên cùng (ngoài chế độ sửa), bấm thì `searchViewModel.open(SearchMode.SPOTLIGHT)`; chế độ sửa vẽ viên "+" / "Xong" cùng hàng. Home mở tìm kiếm bằng cử chỉ `HomeSearchSwipe` (`HomeDragGesture.kt`) theo `toggles.swipeDownSearch`, đang tắt khi Today mở (`!state.todayOpen`).
- **Sửa:** bỏ `TodaySearchBar` (và tham số `onSearchClick` nếu không còn dùng), giữ nguyên hàng (`barTop`, `barH`, `fadeLine`) nên danh sách không dịch. Khung cuộn của Today thêm `nestedScroll`: khi `scroll.value == 0`, ngoài chế độ sửa, ngón kéo xuống phần cuộn không dùng hết (`onPostScroll` / `onPreFling`) cộng dồn quá ngưỡng của `HomeSearchSwipe` thì mở tìm kiếm (cùng chế độ thanh cũ mở: Spotlight), một lần mỗi cử chỉ. Bật / tắt theo `swipeDownSearch`.
- **Code (2026-12-03):** `TodayPullSearch` (`NestedScrollConnection`, đặt NGOÀI `verticalScroll`): cộng phần kéo xuống khung cuộn không dùng khi `scroll.value == 0`, đủ 64 dp thì mở Spotlight, một lần mỗi cử chỉ, không tiêu thụ gì. `TodayActions.onSearchClick` → `onPullSearch` + `pullSearchEnabled` (đọc `HomeActivity.todaySwipeSearch`, `setContent` cập nhật từ `swipeDownSearch`). Bỏ `TodaySearchBar`. Đánh đổi: ngăn xếp (pager dọc) đang ở trang đầu mà vuốt xuống thì phần dư chuyền lên, Today cũng mở tìm kiếm.
- **Bổ sung (chủ dự án 09:45):** danh sách NẢY xuống theo ngón khi kéo ở đầu (co giãn kiểu iOS, hệ số 0,55, `graphicsLayer.translationY`), nhấc ngón lò xo về; phần kéo đó được tiêu thụ nên hiệu ứng kéo giãn mặc định của Android không chạy chồng. Nảy có cả khi công tắc tắt / chế độ sửa (chỉ không mở tìm kiếm).
- **Cần đọc kỹ lúc code:** cử chỉ cấp Activity của Today (vuốt ngang mở / đóng Today trong `dispatchTouchEvent`) không được nuốt vuốt dọc; ngưỡng và cảm giác như Home (dùng chung hằng của `HomeSearchSwipe` nếu được).

### U3 — dọn màn chọn ảnh

- **Hiện trạng (đọc code):** `PhotoWidgetActivity` chỉ còn được khai ở `AndroidManifest.xml`; không chỗ nào mở nó (chạm widget Ảnh giờ xin quyền / mở ảnh trong Thư viện). Đi kèm: `ui/photo/PhotoWidgetViewModel.kt`, `ui/photo/compose/PhotoCropper.kt`. Kho cấu hình cũ (`PhotoWidgetRepository`, `PhotoWidgetStore` = `photo_widgets.json`, `PhotoFileStore` = thư mục `photo_widgets/`) còn được `PhotoWidgetHub`, `RemoveWidgetUseCase`, `RemoveTodayWidgetUseCase`, `LauncherApp` dùng: phải xem còn vai trò thật không (vd dọn ảnh cũ của máy đã dùng bản trước) trước khi đề xuất bỏ.
- **Khảo sát (2026-12-03, đọc code):** kho cũ (`PhotoWidgetRepository`) chỉ còn được gọi để DỌN: `PhotoWidgetHub` gọi `sweep` (xóa thư mục ảnh của widget không còn), hai use case xóa widget gọi `forget`. Cơ chế mới (ảnh ngẫu nhiên từ thư viện, `GalleryPhotos` + `PhotoBitmapCache`) không đọc / ghi kho này. Không có test nào đụng tới. App chưa phát hành: dữ liệu cũ chỉ có ở máy thử.
- **Đề xuất xóa (chờ chủ dự án duyệt):**
  - File (9): `ui/photo/PhotoWidgetActivity.kt`, `ui/photo/PhotoWidgetViewModel.kt`, `ui/photo/compose/PhotoCropper.kt`, `domain/photo/PhotoWidgetRepository.kt` (gồm `PhotoSource`), `domain/model/photo/PhotoWidgetConfig.kt` (gồm `CropRect`, `PhotoImportResult`), `data/photo/PhotoWidgetRepositoryImpl.kt`, `data/photo/PhotoWidgetStore.kt`, `data/photo/PhotoFileStore.kt`, `di/PhotoWidgetModule.kt`. Giữ `data/photo/GalleryPhotos.kt` (cơ chế mới dùng).
  - Sửa (không xóa file): khai báo `<activity .ui.photo.PhotoWidgetActivity>` trong `AndroidManifest.xml`; `PhotoWidgetHub` bỏ `sweep`, `LauncherApp` bỏ tiêm `PhotoWidgetRepository`; `RemoveWidgetUseCase` / `RemoveTodayWidgetUseCase` bỏ `forget`; thay bằng một lần xóa thư mục `noBackupFilesDir/photo_widgets/` + `photo_widgets.json` cũ lúc khởi động (để máy thử không giữ rác), hoặc bỏ luôn nếu chủ dự án chấp nhận rác trên máy thử.
  - Chuỗi (26, cả 9 `strings.xml`): `ph_activity_title`, `ph_add_photo`, `ph_cancel`, `ph_choose_photo`, `ph_crop_desc`, `ph_crop_done`, `ph_crop_edit_title`, `ph_crop_hint`, `ph_crop_skip`, `ph_crop_title`, `ph_discard_confirm`, `ph_discard_keep`, `ph_discard_message`, `ph_discard_title`, `ph_empty_hint`, `ph_full`, `ph_import_failed`, `ph_importing`, `ph_remove_confirm`, `ph_remove_desc`, `ph_remove_glyph`, `ph_remove_message`, `ph_remove_title`, `ph_rotates`, `ph_thumb_desc`, `ph_too_many`. Dimen: `ph_grid_padding`, `ph_remove_size`.
  - Docs: `config-schema.md` dòng `photo_widgets.json`, `project_structure.md` danh sách tệp G3b (ghi chú "bỏ ở UF").
- **Làm (2026-12-03 10:26, chủ dự án duyệt, cấp quyền xóa cho phiên):** xóa đúng 9 file trên (`git rm`), bỏ khai báo activity, 26 chuỗi × 9 ngôn ngữ, 2 dimen; `PhotoWidgetHub.init(context, scope)` xóa `photo_widgets/` + `photo_widgets.json` còn sót ở nền mỗi lần khởi động (thay `sweep`); `LauncherApp` bỏ tiêm kho ảnh + `LayoutRepository` (chỉ dùng cho `sweep`); hai use case xóa widget bỏ `forget`; sửa `config-schema.md`, `project_structure.md`.
- **Ra:** danh sách file / khai báo manifest / chuỗi `strings.xml` (đủ 9 ngôn ngữ) / mục `config-schema.md` sẽ bỏ, kèm lý do; chủ dự án duyệt rồi mới xóa (chủ dự án xóa, hoặc cấp quyền xóa cho phiên).

## Task

- [x] **Task 1 — U1 cơ chế + thành phần DS:** `LocalDsFontFamily`, `SfProDisplayFamily` về `DsText.kt` (+ Bold), các thành phần DS đọc font qua local; gốc `HomeActivity`, bảng CC, `CustomizeTilesActivity` cung cấp SF Pro. Kiểm: hộp thoại xin quyền / xóa app, ô tìm Spotlight, sheet Thời tiết, bảng chọn widget là SF Pro; mở Cài đặt: vẫn Be Vietnam Pro.
- [x] **Task 2 — U1 chữ tự dựng phía launcher:** các `TextStyle(...)` liệt kê ở Thiết kế. Kiểm từng màn: Home (viên Sửa / Xong, menu nhấn giữ, thư mục), Today, Thư viện, Spotlight, Sửa ngăn xếp, "Xin chào", CC; tiếng Việt / Thái / Hindi không cắt chữ.
- [x] **Task 3 — U2:** bỏ thanh tìm Today, vuốt xuống ở đầu danh sách mở tìm kiếm theo công tắc (**bắt buộc kiểm tay**: cử chỉ mới). Kiểm: Today ở đầu danh sách vuốt xuống mở Spotlight; đang cuộn giữa danh sách vuốt xuống chỉ cuộn; chế độ sửa không mở; tắt công tắc không mở; vuốt ngang đóng Today như cũ; hàng trên cùng giữ chỗ, vào / ra sửa danh sách không dịch.
- [x] **Task 4 — U3 khảo sát + danh sách xóa:** báo danh sách, chờ duyệt; xóa xong thì build kiểm không còn tham chiếu.
- [x] **Chốt:** bài kiểm gộp, bài học, backlog, `plans/README.md`, commit theo task.

## Nhật ký

| Ngày | Việc | Commit | Kiểm |
|---|---|---|---|
| 2026-12-03 | Ghi việc + 5 quyết định từ câu trả lời của chủ dự án; viết Thiết kế + Task (đọc code sơ bộ); chờ duyệt | | |
| 2026-12-03 | Plan duyệt 09:12. Task 1–3 code xong (chưa build); Task 4 khảo sát xong, danh sách xóa chờ duyệt | | |
| 2026-12-03 | Chủ dự án 09:45: Today nảy khi kéo xuống ở đầu danh sách; hàng trên cùng chỉ cao bằng viên "+" / "Xong". Code xong, chưa build | | |
| 2026-12-03 | Chủ dự án 09:56: viên "+" / "Xong" đặt như Home (chồng vùng thanh trạng thái, sửa thì ẩn thanh trạng thái). Code xong, chưa build | | |
| 2026-12-03 | Chủ dự án 10:26: Task 1–3 ổn; duyệt xóa Task 4, cấp quyền xóa. Xóa 9 file + chuỗi + dimen, dọn dữ liệu ảnh cũ lúc khởi động; chốt plan; commit theo task | (xem `git log`) | Task 4 chưa build |
