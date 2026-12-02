# WC — Việc vặt widget và bảng chọn — Plan

**Mục backlog:** B38 (chủ dự án 2026-12-02 14:18). **Plan duyệt:** 2026-12-02 16:37 (chủ dự án). **Trạng thái:** Xong 2026-12-02.
**Đổi schema Room:** không (W4 ẩn nhãn cố định trong code, xem Thiết kế).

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

## Thiết kế (Claude 2026-12-02, đọc code; chờ chủ dự án duyệt)

**Máy:** Oppo PKD130 (kính, kéo thả) + Vsmart Live 4 (W6, W7 trên màn nhỏ). **Đổi schema Room:** không (W4 không cần cờ: ẩn nhãn là hằng của widget, không phải lựa chọn của người dùng). **Đổi khóa DataStore:** không (W5 chỉ đổi giá trị mặc định khi khóa vắng).

### W1 — nút X của trang chi tiết trượt xuống

- **Hiện trạng:** `HomeWidgetPicker.Detail(onClose)` đặt `detail = null` → lớp `DsBottomSheetLayer` của trang chi tiết rời composition ngay (biến mất). Vuốt xuống / Back / chạm lớp mờ thì đi qua `close()` nội bộ của `DsBottomSheetLayer` (trượt `EXIT_MS` 180 ms rồi mới gọi `onDismiss`), nên trượt đúng.
- **Sửa:** `DsBottomSheetLayer` cung cấp hàm đóng có hoạt ảnh cho nội dung qua `CompositionLocal` mới `LocalDsSheetClose: (() -> Unit)?` (cung cấp quanh `content`, null ngoài sheet). Nút X của `Detail` gọi `LocalDsSheetClose.current` (dự phòng: `onClose` cũ). Không đổi chữ ký `DsBottomSheetLayer` nên các sheet khác (`ClockCityPicker`, `DsBottomSheet` bọc `Dialog`) không đổi hành vi.
- Ngoài phạm vi (giữ như cũ, chủ dự án muốn thì thêm): nút "Thêm" vẫn đóng cả hai bảng ngay (`closeAll`).

### W2 — "App gần đây" + "Thời gian sử dụng" 2 × 2 cùng hàng, trên widget Ảnh

- `HomeWidgetPicker.FEATURED`: RECENTS 4 × 2 → 2 × 2, SCREEN_TIME 4 × 2 → 2 × 2, đặt hai mục này liền nhau TRƯỚC PHOTO 4 × 2. Thứ tự mới: Đồng hồ, Lịch / Thời tiết, Pin / App gần đây, Thời gian sử dụng / Ảnh 4 × 2. `packFeatured` ghép đôi 2 × 2 theo thứ tự nên không phải sửa. Cả hai loại đã có cỡ 2 × 2 trong `WidgetKind.sizes`; trang chi tiết vẫn có đủ cỡ.
- Bản xem trước RECENTS 2 × 2 vẽ `TodayRecentsCard(columns = 2)` (đã có nhánh). Bảng của ngăn xếp (`forStack`) không dùng `FEATURED` nên không đổi.

### W3 — ảnh mặc định của widget Ảnh

- **Ảnh nguồn:** ảnh nền mặc định thật (`WallpaperPresets.DEFAULT_ID` = `wp_ios27_1`, lụa vàng) **không có cô gái**. Ảnh cài sẵn có cô gái: `wp_sunset` (hoàng hôn, ảnh mặc định của theme Minimal) và `wp_night_street` (sân ga đêm). Ảnh đề xuất vùng cắt gửi kèm báo cáo: A = `wp_sunset`, B = `wp_night_street`; mỗi ảnh có vùng 2 × 2 (vuông) và 4 × 2 (2 : 1). **Chốt: B (`wp_night_street`), vùng như ảnh đề xuất** (2 × 2: x 0–760, y 1260–2020; 4 × 2: x 0–1320, y 1330–1944 trên ảnh 1320 × 2264).
- **Tệp:** `res/drawable-nodpi/ph_default_square.webp` (600 × 600) và `ph_default_wide.webp` (1000 × 500), WebP chất lượng 90 như ảnh nền WI. Cắt bằng script Python ngoài app (không commit script), chỉ commit hai ảnh. Giấy phép theo ảnh gốc.
- **Chỗ dùng (chốt: chỉ (1) + (2)):** (1) bản xem trước ở bảng chọn và trang chi tiết (`Preview`, nhánh PHOTO: chọn ảnh theo cỡ, thay `wp_ios27_1_thumb`); (2) ảnh kéo từ bảng chọn và bản `sample` của `PhotoWidgetRenderer` (`!live`, hiện chỉ vẽ biểu tượng núi): vẽ ảnh mặc định phủ kín. Không làm (3) (widget thật khi chưa có ảnh vẫn vẽ biểu tượng + dòng chữ như cũ); lưu ý W5: máy mới chưa cấp quyền ảnh sẽ thấy trạng thái trống này ở Today.
- **Bổ sung (chủ dự án 2026-12-02 16:56):** bản xem trước không còn dòng hướng dẫn, nên thêm widget Ảnh mà chưa có quyền đọc ảnh thì hiện ngay hộp xin quyền của app (`photosPermission`, như chạm widget): thả từ bảng chọn ra lưới / vào ngăn xếp (đợi ảnh kéo bay xong, `PHOTO_ASK_AFTER_DROP_MS` 350 ms) và nút "Thêm" ở Home / Today / ngăn xếp (`HomeWidgetPicker.onPhotoWidgetAdded`). Bộ mặc định Today (W5) không tự hỏi: vẫn chạm widget để cấp.

### W4 — "App gần đây" ở Home ẩn nhãn

- **Vì sao Today đang ẩn (đọc code + suy luận):** Today và Home cùng truyền `showLabels` của lưới Home vào `TodayRecentsCard`; nhãn bị `GridMetrics.measure` tự ẩn khi icon trong thẻ nhỏ (`labelScale < LABEL_MIN_SCALE`). Thẻ 4 × 2 (mặc định của Today) có ô nhỏ nên nhãn tự ẩn; thẻ 2 × 2 trên Home có ô to (2 cột) nên còn nhãn. Tức là hiện ẩn "do tình cờ", và W7 (chữ nhỏ lại) sẽ làm nhãn hiện lại ở Today nếu không sửa.
- **Sửa:** widget "App gần đây" luôn không nhãn: `TodayRecentsCard` bỏ tham số `showLabels`, đo lưới trong thẻ với `showLabels = false` (icon lấy chỗ nhãn, như Today hôm nay). Ba chỗ gọi (`HomeRecentsWidget`, `HomeToday`, bản xem trước bảng chọn) bỏ đối số; `HomeRecents.showLabels` bỏ. Spotlight không dùng `TodayRecentsCard` nên vẫn có nhãn.

### W5 — mặc định Today: ô 4 × 2 cuối là widget Ảnh

- `TodayWidget.DEFAULT`: mục 4 × 2 cuối đổi Giờ quốc tế (`ID_BASE + 4`) → Ảnh `WidgetKind.PHOTO.id` (`wide = true`) với id MỚI `ID_BASE + 5` (sửa lúc code: không dùng lại id cũ để widget Ảnh không dính cấu hình còn sót theo id, vd `clock_cities`). Chỉ áp cho máy có khóa `widgets` vắng (chưa sửa Today); máy đã sửa giữ nguyên. Ảnh lấy ngẫu nhiên từ thư viện như widget Ảnh khác. Bấm: `HomeActivity.onPhotoWidgetClick` (xin quyền ảnh / mở ảnh) như Home.
- Sửa `reference/config-schema.md` mục 4b (dòng mặc định) trong cùng lượt; comment ghi "WC W5".

### W6 — danh sách tìm thành phố cao cố định

- `ClockCityPicker.Search`: nhận `Modifier.weight(1f)` từ vùng nội dung của `DsBottomSheetLayer` (đã có `maxHeightFraction = 0.85`), `LazyColumn` đổi `weight(1f, fill = false)` → `weight(1f)`. Màn tìm luôn cao đúng 85 % màn như bảng chọn widget (`Gallery`), gõ tìm không làm sheet nhảy; dòng "Không có thành phố" nằm trong vùng cao cố định.
- Màn 4 dòng của Giờ quốc tế (`WorldRows`) giữ cao theo nội dung; chạm một dòng sang màn tìm thì sheet cao lên 85 % (một lần, như iOS mở trang tìm). Chủ dự án muốn cả hai cùng cao thì cho `WorldRows` cùng `weight(1f)`.

### W7 — nhãn tên app 60 % và đúng font

- **Cỡ:** `GridMetrics.IconSizing.DEFAULT.labelTextSp` 12,5 → 7,5 sp (60 %), chủ dự án chỉnh lên 8,5 sp (17:21) rồi **9,5 sp** (17:24) lúc kiểm, một hằng cho mọi chỗ dùng `HomeLabel`: lưới Home, thư mục đóng, bảng thư mục, ô app trong thẻ (thẻ App gần đây sau W4 không còn nhãn).
- **Ngưỡng ẩn nhãn:** `LABEL_MIN_SCALE` 0,8 so cỡ ICON (icon / 44 dp), không so cỡ chữ; comment "chữ dưới ~8 sp" là khi chữ gốc 10 sp. Giữ luật co cũ thì chữ có thể co tới 7,5 × 0,8 = 6 sp. **Chốt:** chữ cố định 7,5 sp, không co theo icon nữa (`labelScale` luôn 1, khe icon → nhãn và chiều cao nhãn đầy đủ, icon = cỡ tính với nhãn đầy đủ); vẫn ẩn nhãn khi icon dưới ngưỡng cũ (`LABEL_MIN_SCALE`, giữ hành vi ở lưới dày / chia đôi màn). Sửa comment của hằng cho đúng nghĩa (so cỡ icon).
- **Vị trí hàng:** chiều cao chừa cho nhãn tính theo cỡ chữ (`LABEL_HEIGHT_DP × labelTextSp / 10`), chữ 7,5 sp làm ô thấp đi ~10 dp, các hàng icon sát lại. **Chốt: để hàng sát lại** (chỗ chừa cho nhãn thu theo chữ, không thêm hằng). Tắt nhãn thì các hàng vẫn giữ vị trí như khi có nhãn (PW Task 4), nay theo nhãn 7,5 sp.
- **Font:** `HomeLabel` hiện không đặt `fontFamily` (font hệ thống). Hai lựa chọn có sẵn: Be Vietnam Pro (`DsTextStyles`, font chữ giao diện app) hoặc SF Pro Display (`res/font`, font của widget tự vẽ, `WidgetText`). **Chốt: SF Pro Display** (giống iOS). Khai một `FontFamily` Compose từ các tệp `R.font.sf_pro_display_*` cạnh `WidgetFont` (`ui/widget/WidgetText.kt`), dùng chung cho `HomeLabel` và nhãn nhóm của Thư viện; nhãn dùng độ đậm Regular. Chữ không Latin tự rơi về font hệ thống.
- **Thư viện ứng dụng:** nhãn dưới ô nhóm (`HomeLibrary` `sz.labelSp`, 12 sp co theo màn) là tên NHÓM, không phải tên app: giữ cỡ, chỉ áp SF Pro Display. Chủ dự án muốn thu nhỏ cả nhãn này thì báo.
- **Test:** `GridMetricsTest` (được phép theo `AGENTS.md`): sửa ca `default sizing uses the larger icon scale and the smaller label` (đang ghi 11,5 trong khi code là 12,5, ca này đỏ từ trước) và các ca co / ẩn nhãn theo luật đã chốt.

### W8 — dấu "−" thoáng hiện sau widget mới thả

- **Nguyên nhân:** ghi ở bảng Việc. Thêm: trong lúc bay, `HomeDragState.settlingId` = id tạm; VM thêm lạc quan hàng id tạm (ẩn đúng), DB phát lại hàng id thật (không ẩn) → ô thật hiện cả dấu "−" dưới ảnh nổi.
- **Sửa (tầng UI, không đổi VM / DB):** `HomeDragState` giữ thêm `newLanding` = (id tạm, trang đích, ô + cỡ, loại), ghi ở nhánh thả xuống lưới TRƯỚC `commitDrop` khi phiên là widget mới (`s.newWidget != null`); chỉ có hiệu lực khi `settlingId == id tạm`, nên không phải xóa riêng ở từng chỗ (sửa lúc code: gọn hơn xóa ở mọi chỗ đang xóa `settlingId`). Hàm mới `isHidden(item, pageId)` = `isHidden(item.itemId)` HOẶC (item là widget tự vẽ cùng loại, cùng ô, cùng cỡ, trên trang đích). Trang đích là trang mới (`PageId.NEW`) thì id trang thật chưa biết: chỉ so loại + ô + cỡ. Hai chỗ gọi trong `HomeGridPage` dùng hàm mới: `rememberSlideOffset.snap` và `homeItemDecor` (ẩn cả ô lẫn dấu "−" vì dấu vẽ trong ô); tấm kính icon chỉ xét `PlacedApp` nên giữ hàm cũ.
- Đánh đổi: trang mới tạo thì rỗng nên không có widget nào khác trùng; ở trang thường chỉ so đúng ô đích nên không ẩn nhầm.
- Không đụng nhánh thả widget mới vào ngăn xếp (`dropIntoStack`); kiểm thử xem có cùng lỗi không, có thì ghi việc mới.

## Task (đề xuất thứ tự: việc ít rủi ro trước, kéo thả và nhãn sau)

- [x] **Task 1 — W1 + W2** (bảng chọn): `DsDialogs.kt` (`LocalDsSheetClose`), `HomeWidgetPicker.kt` (nút X, `FEATURED`). Kiểm: mở bảng chọn → chạm ô bất kỳ → nút X: trang chi tiết trượt xuống, trang danh sách còn; vuốt xuống / Back như cũ. Hàng thứ ba là App gần đây 2 × 2 + Thời gian sử dụng 2 × 2, dưới đó Ảnh 4 × 2; kéo hai ô 2 × 2 ra Home được; tìm "gần" chỉ còn ô App gần đây.
- [x] **Task 2 — W4 + W6**: `HomeToday.kt`, `HomeRecentsWidget.kt`, `HomeActivity.kt`, `HomeWidgetPicker.kt` (bỏ `showLabels` của thẻ), `ClockCityPicker.kt`. Kiểm: widget App gần đây 2 × 2 và 4 × 2 trên Home, Today, bảng chọn không nhãn; Spotlight còn nhãn. Chạm widget Thành phố / Giờ quốc tế → gõ tìm từng chữ: sheet không đổi cao; gõ chuỗi không khớp: dòng "không có" trong sheet cao cũ.
- [x] **Task 3 — W3 + W5**: 2 ảnh WebP mới, `HomeWidgetPicker.kt` (xem trước), `PhotoWidgetRenderers.kt` (bản sample / ảnh kéo), `TodayWidget.kt`, `config-schema.md`. Kiểm: bảng chọn + trang chi tiết Ảnh hiện ảnh cắt đúng cỡ; nhấn giữ kéo ra Home thấy ảnh trong ảnh kéo. Today của máy chưa sửa (xóa `files/datastore/today_widgets.preferences_pb` bằng `run-as` sau `force-stop`) có Ảnh 4 × 2 ở cuối; máy đã sửa giữ nguyên.
- [x] **Task 4 — W8** (**bắt buộc kiểm tay**: cử chỉ kéo thả): `HomeDragState.kt`, `HomeGridPage.kt`. Kiểm: edit mode → bảng chọn → kéo Đồng hồ 2 × 2 (và Ảnh 4 × 2) thả vào ô trống, ô đẩy dồn, trang mới ở mép phải: không còn dấu "−" sau ảnh bay; kéo widget có sẵn như cũ; thả vào ngăn xếp cùng cỡ xem có lóe không.
- [x] **Task 5 — W7**: `GridMetrics.kt`, `GridMetricsTest.kt`, `HomeGridPage.kt` (`HomeLabel`), `WidgetText.kt` (họ font Compose), `HomeLibrary.kt` (font nhãn nhóm). Ngoài ra sửa ca `dock cap applies only when enabled` (đang ghi icon 92 của iconScale 0,96 cũ; nay 96). Chạy `.\gradlew :app:testDebugUnitTest`. Kiểm trên Oppo + Live 4: nhãn Home, thư mục (đóng + bảng), lưới 4 × 6 / 4 × 5 (sửa lúc kiểm: 5 × 6 đã bỏ khỏi `GridPreset`, không có 6 × 7); bật / tắt nhãn: hàng icon không dịch (so với nhau; so với bản cũ thì hàng sát hơn là đúng); tiếng Việt có dấu và tiếng Thái / Hindi không bị cắt dòng.
- [x] **Chốt:** bài kiểm gộp, bài học vào `lessons/widgets.md` (W3, W4) và `lessons/drag-and-layout.md` (W8), tick B38 trong `BACKLOG.md`, `plans/README.md`.

## Bài kiểm gộp (cả WC)

Máy: Oppo PKD130 (kính, kéo thả) + Vsmart Live 4. Chuẩn bị: lưới có nhãn, quyền ảnh chưa cấp, một máy chưa sửa Today.

1. **Nhãn (W7):** Home 4 × 6 và 4 × 5: nhãn 9,5 sp SF Pro Display, hàng icon sát hơn bản cũ; tắt / bật nhãn hàng không dịch; thư mục (icon + bảng) và nhãn nhóm của Thư viện cùng font; tiếng Việt / Thái / Hindi không cắt dòng.
2. **Bảng chọn (W1, W2, W3):** edit mode → "+": hàng thứ ba App gần đây 2 × 2 + Thời gian sử dụng 2 × 2, dưới là Ảnh 4 × 2 hiện ảnh sân ga; chạm một ô → X: trang chi tiết trượt xuống; vuốt / Back như cũ.
3. **Kéo thả (W8, W3):** kéo Đồng hồ 2 × 2 và Ảnh 4 × 2 ra ô trống, ô có icon (đẩy dồn), trang mới ở mép phải: ảnh kéo của Ảnh là ảnh mặc định; trong lúc bay không thấy dấu "−" phía sau; hạ cánh xong hiện hộp xin quyền ảnh (chưa có quyền). Kéo widget có sẵn như cũ.
4. **Quyền ảnh (W3):** nút "Thêm" của Ảnh ở Home / Today / Sửa ngăn xếp: hộp xin quyền hiện ngay khi chưa có quyền; có quyền thì không hỏi.
5. **App gần đây (W4):** 2 × 2 / 4 × 2 trên Home và Today không nhãn; Spotlight còn nhãn.
6. **Today mặc định (W5):** máy chưa sửa Today (`force-stop` + xóa `files/datastore/today_widgets.preferences_pb` bằng `run-as`): ô 4 × 2 cuối là Ảnh; máy đã sửa giữ nguyên.
7. **Thành phố (W6):** chạm widget Thành phố / Giờ quốc tế → gõ tìm: sheet cao cố định 85 % màn, chuỗi không khớp vẫn giữ cao.
8. **Hồi quy:** `.\gradlew assembleDebug lintDebug testDebugUnitTest` xanh.

## Kết quả kiểm chứng

- Chủ dự án kiểm và xác nhận từng task 2026-12-02 (Task 1 16:43, Task 2 16:50, Task 3 + hỏi quyền ảnh 17:02, Task 4 17:13, Task 5 17:27; cài trên Live 4 qua `installDebug`). Cỡ nhãn chỉnh 7,5 → 8,5 → 9,5 sp lúc kiểm.
- `assembleDebug`, `lintDebug` xanh; `testDebugUnitTest` xanh sau khi sửa `GridMetricsTest` (xem dưới).
- `GridMetricsTest` trước WC không biên dịch (`GridPreset.P5X6` đã bỏ ở `4f78a5b`) và có 4 ca đỏ sẵn (B9: cỡ mặc định, trần dock, `gutterY` = 4 của `ROW_GUTTER_SCALE`, `cellAt` hàng cuối). Sửa cùng W7 vì W7 đổi đúng các số đó; B9 đóng theo WC.

## Quyết định đã chốt (chủ dự án 2026-12-02, sau khi đọc plan)

1. W3: cắt từ `wp_night_street` (phương án B), vùng như ảnh đề xuất.
2. W3: ảnh mặc định chỉ dùng cho bản xem trước (bảng chọn, trang chi tiết) và ảnh kéo từ bảng chọn.
3. W7: font nhãn SF Pro Display.
4. W7: chữ cố định 7,5 sp (17:21 chỉnh lên 8,5 sp, 17:24 lên 9,5 sp), không co theo icon; hàng icon sát lại theo chỗ nhãn mới.

## Nhật ký

| Ngày | Việc | Commit | Kiểm |
|---|---|---|---|
| 2026-12-02 | Ghi 4 việc theo lời chủ dự án | | |
| 2026-12-02 | Thêm W5 (mặc định Today: Ảnh thay Giờ quốc tế) | | |
| 2026-12-02 | Thêm W6 (sheet thành phố: danh sách tìm kiếm cao cố định) | | |
| 2026-12-02 | Thêm W7 (nhãn app 60 %, đúng font), W8 (dấu "−" sau widget mới thả; đã tra nguyên nhân) | | |
| 2026-12-02 | Viết Thiết kế + Task (5 task) + 4 câu hỏi; chờ duyệt | | |
| 2026-12-02 | Chủ dự án chốt 4 câu hỏi (W3: ảnh B, chỉ xem trước + ảnh kéo; W7: SF Pro Display, 7,5 sp cố định, hàng sát lại) | | |
| 2026-12-02 | Plan duyệt 16:37. Task 1 code xong (W1 `LocalDsSheetClose` + nút X; W2 `FEATURED`), chưa build (phiên VM) | | Chủ dự án: ổn (16:43) |
| 2026-12-02 | Task 2 code xong (W4 `TodayRecentsCard` luôn không nhãn, bỏ `HomeRecents.showLabels`; W6 màn tìm thành phố `weight(1f)`), chưa build | | Chủ dự án: ổn (16:50) |
| 2026-12-02 | Task 3 code xong: 2 ảnh `ph_default_square` 600² / `ph_default_wide` 1000 × 500 (WebP 90, cắt từ `wp_night_street`); xem trước bảng chọn theo cỡ; `PhotoBitmapCache.DEFAULT_MEDIA_ID` giải mã ảnh mặc định ngoài luồng chính cho bản sample / ảnh kéo; `TodayWidget.DEFAULT` Ảnh 4 × 2 id `+5`; `config-schema.md` 4b. Chưa build | | |
| 2026-12-02 | Task 3 bổ sung theo chủ dự án 16:56: thêm widget Ảnh (thả / nút Thêm, Home / Today / ngăn xếp) chưa có quyền ảnh thì hỏi quyền ngay (`HomeActivity.askPhotosForNewWidget`). Chưa build | | Chủ dự án: ổn (17:02) |
| 2026-12-02 | Task 4 code xong: `HomeDragState.newLanding` + `isHidden(item, pageId)`, `HomeGridPage` dùng ở `snap` và `homeItemDecor`. Chưa build | | Chủ dự án: ổn (17:13) |
| 2026-12-02 | Task 5 code xong: `IconSizing.DEFAULT.labelTextSp` 7,5; nhãn không co theo icon (`labelScale` = 1); `SfProDisplayFamily` (`WidgetText.kt`) cho `HomeLabel` + nhãn nhóm Thư viện; `GridMetricsTest` sửa 3 ca (2 ca đỏ từ trước). Chưa build / chưa chạy test | | |
| 2026-12-02 | Task 5: test biên dịch lỗi `P5X6` (đã bỏ ở 4f78a5b) → dùng `P4X6`; 2 ca đỏ sẵn (khe dọc 4 = `ROW_GUTTER_SCALE`) sửa số; chủ dự án chỉnh nhãn 7,5 → 8,5 sp | | |
| 2026-12-02 | Chủ dự án chỉnh nhãn 8,5 → 9,5 sp (17:24) | | |
| 2026-12-02 | Chủ dự án xác nhận Task 5 (17:27); chốt plan, bài học, backlog; commit theo task | (xem `git log`) | Đạt |
