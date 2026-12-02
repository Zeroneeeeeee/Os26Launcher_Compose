# ST4 — Khung widget cao 4 hàng (Home, Today, ngăn xếp) và widget Screen Time 4 × 4 — Plan

**Mục backlog:** B26 (chủ dự án 2026-12-02). **Bắt đầu:** 2026-12-02. **Trạng thái:** Xong 2026-12-02 (chủ dự án kiểm 11:52). **Plan duyệt:** 2026-12-02 11:09 (Q1: có, theo đề xuất).
**Đổi schema Room:** không (`className = "screen_time"`, cỡ nằm ở `spanX` / `spanY` như mọi widget). **Đổi định dạng DataStore:** có (`today_widgets`: mã cỡ `l` = 4 × 4).

**Goal:** Widget tự vẽ có cỡ 4 × 4 kiểu iOS (thẻ cao bằng 2 thẻ vuông + khe hàng) trên lưới Home, trên Today và trong ngăn xếp; Screen Time là widget đầu tiên dùng cỡ này: nửa trên như bản 4 × 2, nửa dưới lưới 6 app (icon, tên, thời gian).
**Architecture:** Hai phép hình học thuần chuyển vào `domain/layout` để có test: khung thẻ trong vùng ô (`WidgetCardFrame`) và phép xếp tự chảy của Today (`TodayFlowPlanner`). UI chỉ gọi hai planner này. Today thêm cờ `tall` cho `TodayWidget` (4 × 4 luôn rộng cả hàng). Screen Time 4 × 4 vẽ hết bằng Canvas; `ScreenTimeWidgetHub` nạp sẵn bitmap icon của 6 app.
**Tech Stack:** Kotlin, Compose, Canvas `WidgetRenderer`, DataStore, `UsageStatsManager`, `IconLoader`, JUnit 4 (chỉ `domain/layout`).
**Spec:** chat chủ dự án 2026-12-02 (10:32–10:59): bộ khảo sát widget iOS, ảnh mẫu `docs/sample_widgets/e66d3a3f-….jpg` (không commit), duyệt hướng A (renderer Canvas + hub nạp icon) và thứ tự 4 dự án (ST4 → PK → CK → CM, xem [BACKLOG.md](BACKLOG.md)).

## Ảnh mẫu (iOS 26, Today, chế độ Mặc định sáng)

- Thẻ rộng bằng thẻ 4 × 2, cao ≈ 2 thẻ 2 × 2 + khe hàng.
- Nửa trên (≈ 50 % chiều cao, nền thẻ): vòng tròn + tổng ("1g 2ph"); biểu đồ 24 cột, đường lưới 60 / 30 / 0 ph nhãn mép phải, vạch đứt 00 / 06 / 12 / 18 giờ; chú thích 3 nhóm tô màu + thời gian. Trùng bản 4 × 2 hiện có.
- Nửa dưới (nền sáng hơn): lưới 2 cột × 3 hàng; mỗi ô icon bo góc bên trái, tên app (chữ thường) và thời gian (chữ mờ, dòng dưới).
- Nền giữ thẻ kính + chữ trắng như mọi widget tự vẽ (R11 của ST; chủ dự án 2026-12-02 "thử kiểu kính trước").

## Hiện trạng (đọc code 2026-12-02)

- `WidgetKind` ghi luật "mọi cỡ ≤ 4 × 2"; `SCREEN_TIME` có 2 × 2, 4 × 2. Lưới nhỏ nhất `GridPreset.P4X5` (4 × 5) chứa được 4 × 4.
- Khung thẻ: `widgetCardFrame(w, h, spanX, gapX)` (thẻ vuông kiểu iOS, chỉ cao 1 thẻ) và `stackCardFrame(…, spanY, gapX)` (2 × 2 / 4 × 2 theo `widgetCardFrame`, cỡ khác lấy cả vùng ô). Gọi ở `HomeWidgetCell`, `HomeAppWidgetCell` (qua `StackFramed`), `HomeStackCell`, `HomeGridPage` (dấu "−"), `HomeDragLayer` (bóng), `HomeDragState.cardRect` / `cardRectOf`, `HomeStackEditor`. Không chỗ nào có khe dọc (`gutterY`).
- Today: `TodayWidget.wide` (4 × 2 / 2 × 2), `spanY` luôn 2. `todaySlots` (trong `HomeToday.kt`) trả `[trái, trên, rộng]`; chiều cao mọi ô là `blockH` (`TodayGridModel.Layout.blockH`, ~15 chỗ dùng). `TodayWidgetsStore.firstHalfGap` lặp lại luật xếp. Chuỗi lưu `<id>|<kind>|<w/n>…`, ngăn xếp `<id>|s|<w/n>|…`.
- `ScreenTimeWidgetRenderer(medium = spanX > 2)`; `ScreenTimeSnapshot.topApps` (≤ 6, không có app ẩn) chưa vẽ ở đâu. Hub là `object`, nối repository ở `LauncherApp`. `IconLoader.load(key, sizePx)` (suspend, `@Singleton`).
- Bảng chọn: khung xem trước rộng `previewW × 0.9` (cỡ 4 cột) theo tỉ lệ `spanX / spanY`; pager cao tối đa 360 dp → thẻ 4 × 4 (tỉ lệ 1) sẽ tràn.
- Chế độ Sửa ngăn xếp: `fit` chỉ tính theo bề ngang → ngăn xếp 4 × 4 có thể cao quá màn.

## Thiết kế

### Khung thẻ (`domain/layout/WidgetCardFrame.kt`)

`WidgetCardFrame.of(widthPx, heightPx, spanX, spanY, gapXPx, gapYPx): Frame(left, top, width, height)`:
- Cỡ kiểu iOS `(2,2)`, `(4,2)`, `(4,4)`: đơn vị ngang `unitW = spanX == 4 ? (w − gapX) / 2 : w`; đơn vị dọc `unitH = spanY == 4 ? (h − gapY) / 2 : h`; `side = min(unitW, unitH)`.
  - rộng = `spanX == 4 ? 2·side + gapX : side`; cao = `spanY == 4 ? unitH + gapY + side : side`; căn giữa ngang, neo trên.
  - Vì vậy đáy thẻ 4 × 4 trùng đáy thẻ 2 × 2 đặt ở 2 hàng dưới, đỉnh trùng thẻ 2 × 2 ở 2 hàng trên (như iOS).
- Cỡ khác (chỉ widget app có): cả vùng ô `(0, 0, w, h)`.
- UI: một hàm `cardFrame(…): IntRect` thay cho cả `widgetCardFrame` và `stackCardFrame`; mọi chỗ gọi truyền thêm khe dọc (Home: `cells.gutterY`; Today: khe hàng `widgetGapY`; ngăn xếp trong chế độ Sửa: 0, thẻ đã là khung).

### Today

- `TodayWidget.tall: Boolean = false` (tham số CUỐI, sau `children`): 4 × 4, luôn kèm `wide = true`. `spanY = if (tall) 4 else 2`.
- Mã cỡ trong chuỗi: `n` (2 × 2), `w` (4 × 2), `l` (4 × 4). Đọc `l` → `wide = tall = true`; loại không cho 4 × 4 (`!kind.allows(4, 4)`) thì bỏ mục. Bản cũ gặp `l` hiểu là `n` (2 × 2): Screen Time có 2 × 2 nên vẫn hiện, chỉ nhỏ lại.
- `domain/layout/TodayFlowPlanner`: `slots(items: List<Item>, left, top, halfW, fullW, gapX, blockH, gapY): List<Slot(left, top, width, height)>` và `firstHalfGap(items): Int`, với `Item(wide, tall)`. Luật như cũ (2 × 2 lấp nửa trái rồi nửa phải; 4 × 2 chiếm cả hàng, gặp hàng chỉ có nửa trái thì xuống hàng), thêm: 4 × 4 xử lý như 4 × 2 nhưng cao `2·blockH + gapY` và đẩy hàng kế xuống 2 bậc. `firstHalfGap`: 4 × 4 như 4 × 2.
- Ô Today: mảng ô thêm phần tử thứ 4 là chiều cao; mọi chỗ dùng `blockH` làm chiều cao ô đổi sang chiều cao của chính ô (`s[3]`). Kéo: 4 × 4 theo luật kéo của 4 × 2 (cả hàng).
- Ngăn xếp Today: gộp khi cùng `wide` VÀ cùng `tall`; con của ngăn xếp 4 × 4 lưu `tall` theo ngăn xếp.
- Thêm từ bảng chọn: `add(kindId, wide, tall)`; widget 4 × 4 thêm vào cuối như 4 × 2.

### Screen Time 4 × 4

- `WidgetKind.SCREEN_TIME` thêm `WidgetSize(4, 4)`; sửa KDoc luật cỡ thành "≤ 4 × 4 (vừa lưới nhỏ nhất 4 × 5)".
- Renderer nhận `large = spanY >= 4`. Nửa trên: đúng bố cục `medium` trong khung `(0, 0, w, h/2)`. Nửa dưới `(0, h/2, w, h)`: lớp nền sáng hơn (màu mới `st_list_bg`, trắng alpha thấp), lưới 2 × 3: icon vuông bo góc (bo theo `widgetRadius` tỉ lệ icon), tên (`textColor`), thời gian (`dimColor`, `formatDuration`). Ít hơn 6 app thì để trống ô thừa; không có app nào thì một dòng mờ ở giữa ("Chưa dùng app nào hôm nay", chuỗi mới). Chưa có quyền: lời mời cấp quyền ở giữa cả thẻ như bản nhỏ.
- Hub: sau mỗi lần đọc snapshot, nạp bitmap icon của `topApps` (`IconLoader.load(key, ICON_PX)`, `ICON_PX = 144`) trên IO, giữ trong `State.Ready.icons: Map<ComponentKey, Bitmap>`; renderer vẽ bằng `drawBitmap` với `Rect` dựng sẵn ở `prepare` (không cấp phát trong `draw`). Thiếu icon thì vẽ ô màu xám.
- Bảng chọn (`sample = true`): 6 dòng mẫu dạng khung xương: ô icon xám nhạt + thanh mờ cho tên / thời gian (không dùng icon / tên app thật).

### Bảng chọn, chế độ Sửa ngăn xếp

- Trang chi tiết Screen Time có 3 cỡ; tiêu đề / mô tả 4 × 4 là chuỗi mới (9 ngôn ngữ). Khung xem trước cỡ cao: bề rộng = `min(previewW × 0.9, chiều cao còn lại × tỉ lệ)` (đo bằng `BoxWithConstraints` trong vùng `weight(1f)`), tỉ lệ thẻ 4 × 4 = 1.
- Chế độ Sửa ngăn xếp: `fit` lấy min của khớp ngang (như cũ) và khớp dọc (`listH + 2·padY` ≤ 85 % chiều cao màn).

## Quyết định cần chủ dự án xem khi duyệt plan

- **Q1 — Widget app 4 × 4 cũng dùng khung thẻ iOS?** **Chốt CÓ (chủ dự án 2026-12-02).** Đề xuất CÓ (luật SA R2: mọi widget cùng khung; ngăn xếp 4 × 4 trộn Screen Time + widget app phải cùng khung). Hệ quả: widget app 4 × 4 đang đặt trên Home ngắn lại một chút (bỏ phần đáy dành cho nhãn hàng cuối), giống 2 × 2 / 4 × 2 hiện nay.

## Global Constraints

- Chuỗi mới có đủ 9 file `strings.xml` (values, vi, es, pt, in, hi, ja, ko, th).
- Unit test chỉ cho `domain/layout/*` (JUnit 4, `app/src/test/`). Đổi luật planner thì sửa test cùng lượt.
- `draw` của renderer không cấp phát (GL Task 6); kích thước theo cạnh ngắn / bề rộng thẻ, không theo `sp`.
- App ẩn không lộ tên / icon (R7 của ST): `topApps` đã lọc, renderer không thêm nguồn nào khác.
- Định dạng DataStore mới ghi vào `docs/reference/config-schema.md`; không đổi schema Room.
- Không commit `docs/sample_widgets/`.

## Review Focus

1. Lưới 4 × 5 (P4X5) bật nhãn: widget 4 × 4 đặt ở hàng 2 chỉ còn đúng 4 hàng — thêm / kéo phải vừa, không bị từ chối nhầm hay tràn sang dock.
2. Today có 4 × 4 xen giữa các 2 × 2 lẻ: hàng có một 2 × 2 đứng trước 4 × 4 giữ nửa phải trống (như 4 × 2), `firstHalfGap` chen 2 × 2 mới vào đúng chỗ đó.
3. Kéo 4 × 4 trên Today và cuộn tự động: ô đích dò theo chiều cao thật của từng ô, không theo `blockH`.
4. Ngăn xếp 4 × 4 ở chế độ Sửa ngăn xếp trên màn thấp (Live 4): thẻ thu nhỏ vừa màn, dấu "−" không bị cắt.
5. Screen Time 4 × 4 khi `topApps` < 6 hoặc rỗng, và khi chưa cấp quyền: không vẽ ô rác, không lỗi chỉ số.

---

## Task

- [x] **Task 1 — `WidgetCardFrame` + đổi mọi chỗ gọi khung thẻ.**
  - Tạo `domain/layout/WidgetCardFrame.kt`, test `WidgetCardFrameTest`: 2 × 2 vùng cao hơn rộng (thẻ vuông neo trên, căn giữa); 2 × 2 vùng rộng hơn cao (vuông theo chiều cao); 4 × 2 (rộng `2·side + gapX`, cao `side`); 4 × 4 (cao `unitH + gapY + side`, đáy trùng đáy 2 × 2 ở hàng 3–4 của cùng vùng); 4 × 4 vùng rộng hơn cao; cỡ khác (1 × 1, 3 × 2, 4 × 3) = cả vùng. Chạy test thấy fail trước khi có code.
  - UI: hàm `cardFrame` trong `HomeWidgetCell.kt` thay `widgetCardFrame` / `stackCardFrame`; thêm `gapYPx` vào `HomeWidgetCell`, `HomeAppWidgetCell`, `HomeStackCell`, `StackFramed`; truyền khe dọc ở `HomeGridPage`, `HomeDragLayer`, `HomeDragState`, `HomeStackEditor`, `HomeToday`.
  - Kiểm: 2 × 2 / 4 × 2 trên Home, Today, ngăn xếp, ảnh kéo, dấu "−" không đổi so với trước.
- [x] **Task 2 — Today 4 × 4: `TodayWidget.tall`, định dạng `l`, `TodayFlowPlanner`.**
  - Tạo `domain/layout/TodayFlowPlanner.kt`, test `TodayFlowPlannerTest`: chuỗi cũ (n, n, w, n, w) cho đúng toạ độ như `todaySlots` hiện tại; 4 × 4 cao `2·blockH + gapY` và hàng sau xuống 2 bậc; n rồi l → nửa phải hàng đầu trống; `firstHalfGap` với l như với w. Chạy test thấy fail trước khi có code.
  - `HomeToday` / `TodayGridModel` / `TodayLeaving` dùng planner và chiều cao từng ô; `TodayWidgetsStore` (đọc / ghi `l`, `append`, `stack`, `addToStack`, `addAppWidgetToStack`, `firstHalfGap` → planner); `TodayWidgetsRepository.add(kindId, wide, tall)`; `HomeViewModel.addTodayWidget`; `config-schema.md`.
- [x] **Task 3 — Screen Time có cỡ 4 × 4 ở bảng chọn, Home, Today, ngăn xếp.**
  - `WidgetKind.SCREEN_TIME` + 4 × 4, KDoc luật cỡ; bảng chọn: trang 4 × 4, chuỗi tiêu đề / mô tả (9 ngôn ngữ), khung xem trước khớp chiều cao, thêm vào Today truyền `tall`; chế độ Sửa ngăn xếp `fit` theo cả chiều dọc. Renderer tạm vẽ 4 × 4 bằng bố cục `medium` (Task 4 thay).
- [x] **Task 4 — Renderer Screen Time 4 × 4 + hub nạp icon.**
  - `ScreenTimeWidgetHub.State.Ready(snapshot, icons)`, `init(repository, iconLoader, scope)` (sửa `LauncherApp`); renderer `large`: nửa trên `medium`, nửa dưới lưới 2 × 3, khung xương ở bản mẫu, trạng thái rỗng / chưa có quyền; màu `st_list_bg`; chuỗi "Chưa dùng app nào hôm nay" (9 ngôn ngữ).
- [x] **Task 5 — Tài liệu + kiểm.** `lessons/widgets.md`, `reference/Launcher-Features.md`, `BACKLOG.md` (B26 → plan này), nhật ký; kịch bản kiểm máy (Review Focus 1–5, Oppo + Live 4).

Mỗi Task một commit (chỉ commit khi chủ dự án bảo). Kiểm ở VM: kotlinc + shim JUnit cho `domain/layout`; phần UI chủ dự án build `.\gradlew.bat assembleDebug lintDebug installDebug` và `.\gradlew.bat :app:testDebugUnitTest`.

## Nhật ký

| Ngày | Task | Việc | Commit | Kiểm |
|---|---|---|---|---|
| 2026-12-02 | Plan | Viết plan, chờ duyệt | | |
| 2026-12-02 | Plan | Chủ dự án duyệt (Q1: có) | | |
| 2026-12-02 | 1–5 | Code xong cả 5 Task (chưa commit): `WidgetCardFrame` + `cardFrame` (khe hàng ở mọi chỗ vẽ thẻ Home); `TodayFlowPlanner`, `TodayWidget.tall`, mã `l`, ô Today cao riêng; Screen Time 4 × 4 ở bảng chọn (chuỗi 9 ngôn ngữ, xem trước co theo chiều cao), chế độ Sửa ngăn xếp co theo chiều dọc; renderer 4 × 4 + hub nạp icon; docs. Kiểm ở VM: `domain/layout` 127/127 (kotlinc + shim; 2 test mới thấy fail trước khi có code). UI chưa biên dịch | | Chủ dự án kiểm ổn 2026-12-02 11:52 |
