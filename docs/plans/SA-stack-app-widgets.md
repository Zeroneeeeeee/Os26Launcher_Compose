# SA — Widget của app khác trong ngăn xếp widget (Smart Stack) — Plan

**Mục backlog:** B29 (chủ dự án 2026-12-01). **Bắt đầu:** 2026-12-01. **Trạng thái:** Task 1–5 xong (chủ dự án kiểm 2026-12-01). Vòng sửa 1: R1, R2 chủ dự án kiểm ổn; R3 chờ kiểm.
**Đổi schema Room:** không (con của ngăn xếp vẫn là hàng `launcher_items`, nay nhận cả `itemType = 3`). **Đổi định dạng DataStore:** có (`today_widgets`: con của ngăn xếp có thể là widget app).

**Goal:** Gộp được widget của app khác (`AppWidgetHostView`) vào ngăn xếp như widget tự vẽ, trộn lẫn hai loại, trên Home và Today; Home / Today đang ở chế độ sửa thì chạm ngăn xếp mở "Sửa ngăn xếp" như iOS.

## Tham khảo iOS (tra 2026-12-01)

- Ngăn xếp nhận mọi widget cùng cỡ, cả widget của app khác; tối đa 10.
- Đang rung (jiggle) mà chạm widget: mở phần sửa của widget đó; chạm ngăn xếp: mở danh sách widget của ngăn xếp (kéo đổi thứ tự, xóa) — nguồn từ thời iOS 14 (Tom's Guide, Gadget Hacks, hướng dẫn Apple), chưa kiểm trên iOS 26.
- Widget iOS không cuộn bên trong, nên vuốt dọc luôn là vuốt ngăn xếp.

## Hiện trạng (đọc code 2026-12-01)

- `StackPlanner.canStack` chỉ nhận `Kind.BUILTIN_WIDGET` làm nguồn, đích là widget tự vẽ hoặc ngăn xếp (D3 của SS). `LayoutReconciler.toStackParticipant` coi `itemType = 3` là `OTHER`.
- `PlacedStack.children: List<PlacedWidget>`; `LayoutRepositoryImpl` chỉ dựng con từ hàng widget tự vẽ; hàng `itemType = 3` có `container != HOME` bị bỏ qua.
- `HomeStackCell` vẽ mỗi trang bằng `WidgetCardContent` (widget tự vẽ); pager dựng trước 1 trang (`beyondViewportPageCount = 1`). Chạm ở edit mode không làm gì (SS D11).
- Ô widget app: `HomeAppWidgetCell` (thẻ kính + `AppWidgetHostView` của `HostedWidgetViews`, MỘT view mỗi id). Ảnh kéo `HomeAppWidgetDragPreview` chụp view bằng `Picture`.
- `LayoutReconciler.removeItem`: xóa ngăn xếp thì xóa luôn các con nhưng chỉ trả id host của CHÍNH hàng bị xóa (ngăn xếp không có id) → id host của con là widget app sẽ rò. `removePackages` / `catchUp` xóa hàng widget app của package bị gỡ (cả con của ngăn xếp) nhưng không giải tán ngăn xếp.
- Today: con của ngăn xếp lưu `cid:kind` (chỉ widget tự vẽ). `LayoutReconciler.todayAppWidgetIds()` chỉ đọc id host của widget Today cấp ngoài cùng → nếu con của ngăn xếp Today là widget app, lượt quét mồ côi sẽ XÓA id của nó.
- Bảng chọn mở cho ngăn xếp (`HomeWidgetPicker.show(forStack = …)`) chỉ có widget tự vẽ.

## Quyết định đã chốt (chủ dự án 2026-12-01)

- **Q1 — Cả Home và Today** (như SS D4). Today đổi định dạng con của ngăn xếp (mục "Dữ liệu").
- **Q2 — Mọi cỡ, miễn cùng cỡ** (Home: 1 × 1 … 4 × 4 theo `AppWidgetLimits`; Today: 2 × 2 / 4 × 2).
- **Q3 — Trộn** widget tự vẽ và widget app trong một ngăn xếp.
- **Q4 — Ngăn xếp luôn thắng vuốt dọc:** widget app có danh sách cuộn không cuộn được khi nằm trong ngăn xếp (như widget iOS).
- **Q5 — "Sửa ngăn xếp" vẽ widget app bằng ảnh chụp** (`Picture` của host view, như ảnh kéo), không gắn view thật.
- **Q6 — "+" của Sửa ngăn xếp có widget app** cùng cỡ ngăn xếp, đi qua luồng gắn / cấu hình sẵn có.
- **Q7 — Xoay vòng thông minh không đưa widget app lên:** widget app có điểm cố định thấp nhất (bằng mức nền thấp `BASE_LOW` của widget tự vẽ), nên chỉ bị xoay đi khi một widget tự vẽ có điểm CAO HƠN hẳn, không bao giờ được xoay tới.
- **Q8 — Nhấn giữ widget app trong ngăn xếp = menu ngăn xếp** (như con là widget tự vẽ).
- **Q9 — Dọn dẹp:** xóa ngăn xếp / xóa con / gỡ app cung cấp đều trả id host; gỡ app làm ngăn xếp còn 1 con thì giải tán (như thư mục D9), hết con thì xóa; app tạm vắng thì giữ con, trang đó hiện "không dùng được" (G3c D14).
- **Q10 — Chạm ngăn xếp khi Home / Today đang ở chế độ sửa thì mở "Sửa ngăn xếp"** (theo iOS; thay SS D11 "chạm không làm gì"). Chạm trúng dấu "−" vẫn là xóa. Chạm widget đơn ở chế độ sửa (mở tùy chọn widget như iOS): ngoài phạm vi, ghi backlog.

## Quyết định của Claude (chủ dự án xem khi đọc plan)

- **C1 — Khung ngăn xếp:** cỡ 2 × 2 / 4 × 2 giữ khung thẻ của widget tự vẽ (`widgetCardFrame`, thẻ vuông kiểu iOS); cỡ khác (chỉ widget app có) dùng cả vùng ô như `HomeAppWidgetCell`. Ngăn xếp trộn 2 × 2 thì widget app trong đó nằm trong thẻ vuông (có thể nhỏ hơn chút so với khi đứng riêng; anh dvha đang làm việc ép widget cùng cỡ ô).
- **C2 — Pager dựng sẵn mọi trang** khi ngăn xếp có widget app (`beyondViewportPageCount = số con`, tối đa 10): host view của mọi con được gắn và báo cỡ, nên ảnh chụp ở "Sửa ngăn xếp" luôn có và widget app không bị dựng lại mỗi lần vuốt.
- **C3 — App đã ẩn (P3-7):** con là widget app của app đang ẩn không được hiện ở bất cứ đâu: bỏ khỏi pager và "Sửa ngăn xếp" (không xóa hàng). Không còn con nào hiện được thì ô ngăn xếp ẩn tạm, giữ chỗ (như ô widget app đơn).
- **C4 — Thêm từ "+":** widget app mới vào CUỐI ngăn xếp và thành widget đang hiện (như thêm widget tự vẽ). Không thêm được (đủ 10, sai cỡ, ngăn xếp đã mất) thì trả id host.
- **C5 — Unit test:** thêm test JVM cho `StackPlanner` và `StackRelevance` (ngoại lệ test planner thuần, AGENTS.md).

## Thiết kế

### Dữ liệu

- `domain/model/PlacedItem.kt`: `sealed interface StackChild : PlacedWidgetBase`; `PlacedWidget` và `PlacedAppWidget` cài nó; `PlacedStack.children: List<StackChild>`.
- `StackPlanner`: thêm `Kind.APP_WIDGET`; `canStack`: nguồn ∈ {BUILTIN_WIDGET, APP_WIDGET}, đích ∈ {BUILTIN_WIDGET, APP_WIDGET, STACK}, cùng cỡ, đích chưa đủ 10.
- `StackRelevance.pick(children: List<Pair<Long, WidgetKind?>>, …)`: `null` = widget app, điểm `APP_WIDGET_SCORE` = `BASE_LOW`.
- Home (Room, không đổi schema): con của ngăn xếp = hàng `itemType = 3` với `container = stackId`, giữ `appWidgetId`, `spanX/Y` = cỡ ngăn xếp.
- Today (`today_widgets`): con của ngăn xếp `cid:kind` (widget tự vẽ, như cũ) hoặc `cid:app:<appWidgetId>:<package>:<class>:<userSerial>` (widget app; tên gói / lớp Java không chứa `:` `,` `|` `;`). Bản cũ đọc con widget app thì bỏ con đó (còn 1 con thì thành widget thường — có thể mất widget app khỏi Today ở bản cũ, chấp nhận vì app đang phát triển).

### Luồng

- Gộp (kéo thả): như SS, thêm widget app ở cả hai vai. Hover phóng kính `StackHoverCard` cho cả ô widget app.
- "+" của Sửa ngăn xếp: bảng chọn liệt kê app có widget đặt được đúng cỡ ngăn xếp → "Thêm" → `AppWidgetAddRequest(toStackId = id)` → luồng gắn / cấu hình → `HomeViewModel.onAddAppWidgetToStack` → Home: `LayoutReconciler.addAppWidgetToStack`; Today: `TodayWidgetsRepository.addAppWidgetToStack`.
- Chạm ở chế độ sửa (Q10): Home `homeGestures` (nhánh chạm nhanh), Today `todayGestures` (nhánh chạm nhanh) → `HomeViewModel.openStackEditorAt(stackId, anchor)`; bỏ qua nếu điểm chạm ở vùng dấu "−" (góc trên trái thẻ).

## Task

### Task 1: Mô hình, luật gộp, dữ liệu Home

**Files:** `domain/model/PlacedItem.kt`, `domain/layout/StackPlanner.kt`, `domain/layout/StackRelevance.kt`, `data/layout/LayoutRepositoryImpl.kt`, `data/layout/LayoutReconciler.kt`, các nơi dùng `children` kiểu `PlacedWidget` (`HomeViewModel`, `StackSmartRotator`, `HomeStackEditor`, `HomeStackCell`, `TodayGridModel.asPlacedStack`), test mới `StackPlannerTest`, `StackRelevanceTest`.

- [x] Step 1: `StackChild`, `PlacedStack.children: List<StackChild>`; sửa mọi nơi dùng.
- [x] Step 2: `StackPlanner` (Kind.APP_WIDGET, canStack), `StackRelevance` (kind null). Test JVM.
- [x] Step 3: `LayoutRepositoryImpl` dựng con `itemType = 3` của ngăn xếp (hàng lỗi bỏ qua như ô thường).
- [x] Step 4: `LayoutReconciler`: `toStackParticipant` map `itemType = 3`; `removeItem` trả id host của con; `removePackages` / `catchUp` giải tán ngăn xếp có con bị xóa; `addAppWidgetToStack(provider, appWidgetId, stackId)`.

### Task 2: Home — vẽ, kéo gộp, chạm ở chế độ sửa

**Files:** `ui/home/compose/HomeStackCell.kt`, `HomeAppWidgetCell.kt`, `HomeGridPage.kt`, `HomeDragState.kt`, `HomeDragGesture.kt`, `ui/home/HomeViewModel.kt`, `ui/home/HomeActivity.kt`, `ui/home/StackSmartRotator.kt`.

- [x] Step 1: `HomeStackCell`: trang là widget app vẽ bằng `HomeAppWidgetCell`; C1, C2, C3; ở chế độ sửa có lớp chặn chạm trên host view; `onChildClick` chỉ cho widget tự vẽ.
- [x] Step 2: Kéo gộp: `HomeDragState.stackTarget` nhận widget app ở hai vai; `HomeAppWidgetCell(stackHover)`; `HomeViewModel.onStackIntent` lạc quan cho widget app.
- [x] Step 3: Q10 Home: chạm ngăn xếp ở edit mode → `openStackEditorAt`.
- [x] Step 4: Xoay vòng (Q7): `StackSmartRotator` truyền loại null cho widget app.

### Task 3: Sửa ngăn xếp và "+"

**Files:** `ui/home/compose/HomeStackEditor.kt`, `HomeWidgetPicker.kt`, `ui/widget/host/AppWidgetFlowState.kt`, `ui/home/HomeActivity.kt`, `ui/home/HomeViewModel.kt`.

- [x] Step 1: Ô của widget app trong "Sửa ngăn xếp" vẽ bằng ảnh chụp (`HomeAppWidgetDragPreview`), C3.
- [x] Step 2: Bảng chọn `forStack` liệt kê app có widget đúng cỡ ngăn xếp (Home: `AppWidgetSizePlanner`; Today: 2 × 2 / 4 × 2 như `todayAppPages`); "Thêm" → `toStackId`.
- [x] Step 3: `onCommit` → `HomeViewModel.onAddAppWidgetToStack` (Home / Today theo dải id), C4.

### Task 4: Today

**Files:** `domain/today/TodayWidget.kt`, `data/today/TodayWidgetsStore.kt`, `ui/home/compose/today/TodayGridModel.kt`, `HomeToday.kt`, `data/layout/LayoutReconciler.kt` (`todayAppWidgetIds`).

- [x] Step 1: Kho: đọc / ghi con widget app; `stack()` nhận widget app; `addAppWidgetToStack`.
- [x] Step 2: `todayAppWidgetIds()` gồm id host của con trong ngăn xếp Today (không thì lượt quét xóa nhầm).
- [x] Step 3: `asParticipant` / `asPlacedStack` cho widget app; vẽ trong ô ngăn xếp Today; Q10 Today: chạm ngăn xếp ở chế độ sửa → Sửa ngăn xếp.

### Task 5: Tài liệu

- [x] `docs/config-schema.md` 4b (định dạng con), `docs/room-schema.md` (con `itemType = 3`), `docs/plans/SS-smart-stack.md` (ghi chú D3 / D11 đã thay bởi SA), `docs/lessons/widgets.md`, `docs/AGENTS.md` nếu có kinh nghiệm mới, `plans/BACKLOG.md` (B29 + mục backlog "chạm widget đơn ở chế độ sửa"), `plans/README.md`.

## Vòng sửa 1 (chủ dự án kiểm 2026-12-01)

| # | Hiện tượng | Chỗ gãy (đọc code) | Sửa |
|---|---|---|---|
| R1 | Kính phóng (đích gộp ngăn xếp) của widget không vuông lệch: hai bên dày hơn trên dưới | `StackHoverCard` phóng tấm kính THEO TỈ LỆ 1,1 cả hai chiều: phần dư mỗi phía = 5 % cạnh đó, thẻ 4 × 2 dư ngang gấp đôi dư dọc (có từ SS R1, lộ rõ với widget app cỡ dẹt) | Dư ĐỀU bốn phía: 0,05 × cạnh ngắn mỗi phía (thẻ vuông như cũ) |
| R2 | Widget app và ngăn xếp đứng cùng hàng lệch nhau (đáy, cạnh); widget app trong ngăn xếp nhỏ hơn khi đứng riêng | Hai luật khung: ngăn xếp 2 × 2 / 4 × 2 dùng `widgetCardFrame` (thẻ vuông kiểu iOS, neo trên), ô widget app phủ CẢ vùng ô (C1 chọn sai phía) | Mọi widget trên Home cùng khung `stackCardFrame`: 2 × 2 / 4 × 2 thẻ vuông kiểu iOS cả cho widget app; cỡ khác cả vùng ô. Đổi theo: ô widget app, ảnh kéo, `cardRectOf`, dấu "−" của widget app. Today không lệch (ô nào cũng phủ kín khối) |
| R3 | Kéo widget app: bóng (nền sau ảnh kéo) chưa khớp thẻ | `HomeDragLayer` chỉ tính khung bóng cho widget tự vẽ / ngăn xếp bằng `widgetCardFrame`; widget app rơi vào nhánh cả vùng ô (lệch sau R2), ngăn xếp cỡ lạ cũng lệch (C1) | Khung bóng của mọi widget = `stackCardFrame` (cùng hàm với ô, ảnh kéo, `cardRectOf`) |

## Kịch bản kiểm tay

| # | Thao tác | Kết quả đúng |
|---|---|---|
| T1 | Home: kéo widget app 2 × 2 thả vào giữa widget Đồng hồ 2 × 2 | Kính phóng như thư mục; thả thì thành ngăn xếp 2 con, đang hiện widget app |
| T2 | Kéo widget Lịch 2 × 2 thả vào giữa widget app 2 × 2 | Thành ngăn xếp |
| T3 | Hai widget app 4 × 1 (hoặc cỡ lạ cùng nhau) | Gộp được; khác cỡ thì chỉ đổi chỗ |
| T4 | Vuốt dọc trên ngăn xếp có widget app dạng danh sách | Chuyển trang ngăn xếp, danh sách bên trong không cuộn; bấm nút trong widget app vẫn chạy |
| T5 | Nhấn giữ ngăn xếp (đang hiện widget app) | Menu ngăn xếp |
| T6 | Edit mode Home: chạm ngăn xếp | Mở "Sửa ngăn xếp"; chạm dấu "−" của ngăn xếp vẫn hỏi xóa |
| T7 | "Sửa ngăn xếp": widget app hiện bằng ảnh đúng nội dung; kéo đổi thứ tự; xóa con widget app | Còn ≥ 2 con: ngăn xếp giữ; còn 1: giải tán, widget còn lại về đúng ô |
| T8 | "+" trong Sửa ngăn xếp → chọn widget app (có màn cấu hình, vd Thời tiết của app khác) | Widget vào cuối và đang hiện; hủy cấu hình thì không thêm gì |
| T9 | Xóa cả ngăn xếp có widget app; gỡ app cung cấp widget đang nằm trong ngăn xếp | Không lỗi; ngăn xếp còn 1 con thì giải tán. (Kiểm rò id: log `sweep … orphans=0` ở lần mở Home sau) |
| T10 | Ẩn app có widget trong ngăn xếp | Widget đó không hiện trong ngăn xếp / Sửa ngăn xếp; bỏ ẩn thì hiện lại |
| T11 | Today: lặp T1, T6, T7, T8 trên Today (2 × 2 / 4 × 2) | Như Home; khởi động lại máy / mở lại app: widget app trong ngăn xếp Today vẫn còn (không bị quét mất) |
| T12 | Ngăn xếp có Thời tiết + widget app, bật Xoay vòng, buổi sáng | Thời tiết được xoay lên; widget app không bao giờ tự được xoay tới |

## Nhật ký

| Ngày | Task | Việc | Ghi chú |
|---|---|---|---|
| 2026-12-01 | — | Viết plan theo Q1–Q10 đã chốt | Chủ dự án bảo làm luôn |
| 2026-12-01 | 1 | `StackChild` (sealed, `PlacedWidget` + `PlacedAppWidget`); `StackPlanner` Kind.APP_WIDGET; `StackRelevance` loại null = widget app (`APP_WIDGET_SCORE` = 1); `LayoutRepositoryImpl` dựng con `itemType = 3`; `LayoutReconciler`: `toStackParticipant`, `createStack` nhận đích widget app, `removeItem` trả id host của con, `deleteWidgetRows` giải tán ngăn xếp, `addAppWidgetToStack` | Test JVM mới `StackPlannerTest`, `StackRelevanceTest` |
| 2026-12-01 | 2 | `HomeStackCell` vẽ con widget app (`HomeAppWidgetCell` + lớp chặn chạm khi không bấm được), C1 `stackCardFrame`, C2 dựng sẵn mọi trang, C3 `withoutHidden`; `StackChildSnapshot` / `StackFramed` cho thẻ nổi menu, ảnh kéo; `HomeDragState.stackTarget` + `cardRectOf`; `HomeAppWidgetCell(stackHover)`; Q10 Home (`homeGestures` → `onStackEditTapped` → `openStackEditorAt`, bỏ qua vùng dấu "−" `inRemoveBadge`); rotator truyền loại null | |
| 2026-12-01 | 3 | "Sửa ngăn xếp" vẽ con bằng `StackChildSnapshot`, tên dưới thẻ `stackChildLabel` (nhãn provider); `AppWidgetSizePlanner.fits`; bảng chọn `forStack` có danh sách app (`stackRequest`, `stackAppPages`); `AppWidgetAddRequest.toStackId` → `onAddAppWidgetToStack`; `reorderStack` giữ con bị ẩn ở cuối | `AppWidgetSizePlannerTest` thêm 3 test `fits` |
| 2026-12-01 | 4 | Today: kho đọc / ghi con widget app (`cid:app:…`), `stack()` nhận widget app, `addAppWidgetToStack`; `todayAppWidgetIds` gồm con; `asParticipant` / `asPlacedStack`; Q10 Today (`todayGestures` → `onStackEditTap`, `inCornerBadge`) | |
| 2026-12-01 | 5 | Docs: `config-schema.md` 4b, `room-schema.md` (itemType 5), `SS-smart-stack.md` (D3, D11), `lessons/widgets.md`, BACKLOG (B29, B30, B31), README | Kiểm chứng trong VM: `kotlinc` + shim JUnit, `StackPlannerTest` + `StackRelevanceTest` + `AppWidgetSizePlannerTest` 20/20 pass. Phần UI / data chưa biên dịch được trong VM |
| 2026-12-01 | — | Chủ dự án build, kiểm trên máy: ổn. Báo 2 lỗi hiển thị → vòng sửa 1 (R1, R2) | Commit phần chính |
| 2026-12-01 | R1, R2 | R1: `StackHoverCard` dư đều `STACK_HOVER_MARGIN` (0,05 × cạnh ngắn) mỗi phía, thay tỉ lệ 1,1. R2: `HomeAppWidgetCell(gapXPx)` trên lưới Home đặt trong `StackFramed` (khung `stackCardFrame`), ảnh kéo widget app cùng khung, `cardRectOf(PlacedAppWidget)` theo `stackCardFrame`, dấu "−" của mọi widget theo `stackCardFrame` | Chủ dự án kiểm trên máy: ổn |
| 2026-12-01 | R3 | `HomeDragLayer`: khung bóng của mọi widget theo `stackCardFrame` | Rà lại: mọi khung widget trên lưới Home (ô, ảnh kéo, bóng, dấu "−", `cardRectOf`, neo menu) cùng `stackCardFrame`; chưa kiểm trên máy |
