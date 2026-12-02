# SS — Ngăn xếp widget (Smart Stack) trên Home và Today — Plan

**Mục backlog:** B25 (chủ dự án 2026-11-27; đổi từ B24 khi merge 2026-11-30 vì PA đã dùng B24). **Bắt đầu:** 2026-11-27. **Trạng thái:** chờ duyệt plan.
**Đổi schema Room:** có (v3 → v4, bảng mới `widget_stacks`). **Đổi định dạng DataStore:** có (`today_widgets`, thêm phần tử ngăn xếp).

**Goal:** Kéo một widget tự vẽ thả vào GIỮA một widget tự vẽ khác cùng cỡ thì gộp thành một ngăn xếp (như Smart Stack của iOS): một ô chiếm chỗ bằng một widget, vuốt dọc để chuyển giữa các widget (tối đa 10), có chấm chỉ báo dọc, màn "Sửa ngăn xếp", và "Xoay vòng thông minh" tự đưa widget đang đáng xem lên trên. Làm cả Home và Today.

## Tham khảo iOS (tra 2026-11-27)

- Chỉ gộp widget cùng cỡ; tối đa 10 widget một ngăn xếp; có ở cả Home và Today View.
- Vuốt lên / xuống trên ngăn xếp để chuyển từng widget; chấm dọc ở cạnh phải ngăn xếp, hiện khi vuốt và khi lướt tới trang có ngăn xếp, rồi tự ẩn.
- Sửa ngăn xếp: đổi thứ tự, xóa widget khỏi ngăn xếp, kéo một widget ra Home, công tắc Xoay vòng thông minh.
- Xoay vòng thông minh: widget gửi "điểm liên quan + khoảng thời gian"; tới lúc đó hệ thống có thể xoay widget lên trên. iOS còn học thói quen trên máy (ta không có phần này).

## Hiện trạng (đọc code 2026-11-27)

- **Home:** bảng phẳng `launcher_items` (Room v3). Thư mục = hàng `itemType = 1`, con có `container = id thư mục`, thứ tự `rank`. Widget tự vẽ = `itemType = 4` (`className` = mã loại). Cấu hình riêng của widget (địa điểm thời tiết, ảnh) khóa theo `launcher_items.id` (ngoài Room).
- **Kéo widget:** `HomeDragState.desiredGrid` / `drop`: widget không bao giờ gộp; chồng đúng một widget cùng trang thì đổi chỗ (WS, `widgetSwapAnchor` + `GridInsertPlanner`), xem trước sau `PUSH_ARM_MS` 500 ms. Gộp app vào thư mục dùng `FolderPlanner.isInCenterZone` (vùng giữa có trễ vào / ra) và hiệu ứng phóng 1,12 lần bằng lò xo (`HomeGridPage`, `HomeFolderPlate`).
- **Today:** danh sách widget lưu ở DataStore `today_widgets` (`TodayWidgetsStore`), chuỗi `<id>|<kind>|<w/n>;…`, id dải riêng ≥ 2^40. Vẽ / kéo đổi thứ tự ở `ui/home/compose/today/` (`HomeToday`, `TodayGridModel`).
- **Xung đột cử chỉ:** vuốt xuống giữa Home mở Spotlight; Today là danh sách cuộn dọc. Ngăn xếp vuốt dọc phải thắng trong phạm vi thẻ của nó.

## Quyết định đã chốt (chủ dự án 2026-11-27)

- **D1 — Gộp hay đổi chỗ:** kéo widget đè lên widget khác, điểm kéo ở VÙNG GIỮA thẻ đích và hai widget CÙNG CỠ → gộp. Gần viền, hoặc khác cỡ → đổi chỗ như WS. Lúc sắp gộp, thẻ đích chỉ còn lớp kính (kính thật hoặc kính mờ tự vẽ tùy phiên bản Android, như `dsGlass(CARD)`) phóng to bằng lò xo, như khi kéo app đè app để tạo thư mục.
- **D2 — Vuốt dọc**, tối đa 10 widget; chấm dọc không cao quá chiều cao ngăn xếp.
- **D3 — Chỉ widget tự vẽ** ở bản này (**đã thay bởi SA 2026-12-01**: widget app gộp được, xem `SA-stack-app-widgets.md`) (đồng hồ, lịch, thời tiết, ảnh, app gần đây, pin). Widget của app khác (`itemType = 3`) giữ luật cũ (chỉ đổi chỗ); nghiên cứu sau.
- **D4 — Theo iOS:** có ở Home và Today, cùng một plan.
- **D5 — Lưu theo hướng B:** ngăn xếp là một hàng trong `launcher_items` (như thư mục), con giữ hàng của mình; thêm bảng `widget_stacks` lưu trạng thái ngăn xếp (Room v4).
- **D6 — Xoay vòng thông minh** nằm trong plan này, theo luật đã chốt (mục "Xoay vòng thông minh").
- **D7 — Vùng giữa 60 %** mỗi chiều của thẻ đích (Q4).
- **D8 — Chấm hiện thường trực trong chế độ sửa Home** (Q5); ngoài chế độ sửa vẫn hiện khi vuốt / khi trang hiện ra rồi tự ẩn.
- **D9 — Chế độ "Sửa ngăn xếp" riêng** (tham khảo ảnh iOS chủ dự án gửi 2026-11-27): vào bằng một mục riêng trong menu nhấn giữ (shortcut) của ngăn xếp, TÁCH HẲN với chế độ sửa của Home. Hoạt ảnh vào: ngăn xếp phóng từ chỗ của nó ra giữa màn như mở thư mục, rồi các widget rung. Dấu "+" ở chế độ này mở thẳng bảng chọn widget. Chi tiết ở mục "Chế độ Sửa ngăn xếp".
- **D11 — Ngăn xếp trong chế độ sửa Home** (chủ dự án 2026-11-27): rung, dấu "−" (xóa cả ngăn xếp, hỏi xác nhận), nhấn giữ rồi kéo = di chuyển cả ngăn xếp (đổi chỗ WS, sang trang), nhận gộp widget cùng cỡ thả vào vùng giữa, chấm thường trực. Vuốt dọc VẪN chuyển widget (kéo dọc trước khi giữ đủ lâu là vuốt; giữ đủ lâu rồi kéo là di chuyển). Chạm không làm gì (**SA Q10, 2026-12-01: chạm mở "Sửa ngăn xếp" như iOS**). Nhấn giữ trong chế độ sửa thì kéo luôn, không mở menu.
- **D10 — Q1–Q3 theo đề xuất** (chủ dự án không đổi): kéo dọc trong thẻ luôn là vuốt ngăn xếp; hết widget cuối thì nảy lại, không vòng; kéo widget từ chế độ sửa ra Home để sau.

## Thiết kế

### Dữ liệu

**Home (Room v4):**
- `launcher_items`: `itemType = 5` STACK. Hàng ngăn xếp có `container = HOME`, `pageId`, `gridX/gridY`, `spanX/spanY` (cỡ chung của mọi con). Con = hàng `itemType = 4` có sẵn, đổi `container = id ngăn xếp`, `pageId = 0`, thứ tự `rank`, giữ `spanX/spanY`. Con giữ `id` nên địa điểm thời tiết / ảnh không mất.
- Bảng mới `widget_stacks`: `stackId` (khóa chính; id hàng ngăn xếp trên Home, hoặc id ngăn xếp Today ≥ 2^40), `currentChildId` (widget đang hiện; theo id chứ không theo chỉ số để đổi thứ tự không lệch), `smartRotate` (mặc định 1), `manualAt` (ms lần cuối người dùng tự vuốt; 0 = chưa). Không khóa ngoại (Today không nằm trong Room); dọn hàng thừa khi xóa ngăn xếp và lúc nạp.
- `MIGRATION_3_4`: `CREATE TABLE widget_stacks`. Không đụng bảng cũ.

**Today (DataStore `today_widgets`):** thêm phần tử ngăn xếp `<id>|s|<w/n>|<cid>:<kind>,<cid>:<kind>,…`. Phần tử widget cũ giữ nguyên dạng, nên chuỗi cũ đọc được như trước. Con có id riêng (dải Today) để cấu hình theo id dùng được như trên Home.

**Luật chung (cả hai nơi):**
- Gộp được khi: nguồn và đích đều là widget tự vẽ (hoặc đích là ngăn xếp), cùng `spanX × spanY`, đích chưa đủ 10, nguồn khác đích. Nguồn là ngăn xếp thì không gộp vào ngăn xếp khác (chỉ đổi chỗ).
- Giải tán như thư mục, chạy trong cùng transaction với thao tác làm giảm số con: còn 1 con thì con về đúng ô của ngăn xếp (Today: đúng vị trí trong danh sách) và xóa ngăn xếp + hàng `widget_stacks`; hết con thì xóa ngăn xếp.
- Xóa ngăn xếp (dấu "−" trên Home / Today): hỏi xác nhận như xóa widget, xóa ngăn xếp cùng mọi con và cấu hình của con (đi qua đường xóa widget sẵn có cho từng con).

### Kéo thả (Home và Today, chế độ sửa)

- Vùng giữa: hình chữ nhật ở giữa thẻ đích, mỗi chiều 60 % thẻ khi vào, 70 % khi đã ở trong (trễ như `FolderPlanner`, D7). Hàm thuần `StackPlanner.isInCenterZone` + `StackPlanner.canStack` để Home và Today dùng chung.
- Hover gộp bật sau cùng độ trễ của gộp thư mục; trong lúc hover: nội dung thẻ đích mờ đi, chỉ còn lớp kính phóng to (khoảng 1,06 lần, lò xo HOVER). Rời vùng giữa: thu về, rơi về luật đổi chỗ WS.
- Thả khi đang hover gộp: ghi gộp, widget kéo co vào thẻ đích (như app co vào ô thư mục), ngăn xếp hiện widget vừa thả.
- Kéo cả ngăn xếp: như kéo widget (đổi chỗ, sang trang), không gộp.
- Thêm từ bảng chọn widget: kéo thẻ thả vào giữa ngăn xếp / widget cùng cỡ cũng gộp (iOS cho phép).

### Hiển thị

- `StackCell`: pager dọc trong khung thẻ (`widgetCardFrame`), cắt theo bo góc; mỗi trang vẽ nội dung widget con bằng renderer sẵn có. Chỉ giữ renderer của trang đang hiện và hai trang kề (pin, đồng hồ có nhịp cập nhật).
- Chấm dọc ở mép phải: ngoài thẻ, trong khe giữa các ô; thẻ chạm mép màn (4 × 2) thì nằm sát mép trong của thẻ. Cỡ chấm cố định, khoảng cách co lại để cả cột không cao hơn ngăn xếp. Ngoài chế độ sửa: hiện khi vuốt và khi trang có ngăn xếp vừa hiện ra, ẩn sau khoảng 1,5 giây. Trong chế độ sửa Home: hiện thường trực (D8).
- Cử chỉ: kéo dọc bắt đầu trong thẻ thuộc về ngăn xếp (Spotlight / cuộn Today không nhận); kéo ngang vẫn lật trang Home. Hết đầu / cuối thì nảy lại, không vòng.
- Chạm: như chạm widget con đang hiện (mở app Đồng hồ / Lịch, bảng Thời tiết...). Nhấn giữ: menu (shortcut) có mục riêng "Sửa ngăn xếp", cùng "Sửa màn hình chính", "Xóa ngăn xếp".

### Chế độ Sửa ngăn xếp (D9)

Một lớp phủ riêng trong cửa sổ Home (như bảng thư mục), dùng chung cho Home và Today. KHÔNG phải chế độ sửa của Home: icon Home không rung, không có dấu "−" trên lưới, thoát là về đúng trạng thái trước đó.

- **Vào:** chọn "Sửa ngăn xếp" trong menu nhấn giữ. Nền Home mờ đi (kính mờ như nền bảng thư mục: thật từ API 31, ảnh mờ tĩnh dưới API 31); ngăn xếp phóng từ đúng khung của nó ra giữa màn (lò xo như mở thư mục), xong thì các widget bắt đầu rung.
- **Bố cục (theo ảnh iOS):** khung kính bo góc lớn ở giữa màn, bên trong là danh sách dọc các widget con ở cỡ thật, widget đang chọn ở giữa, widget trên / dưới ló một phần; vuốt dọc để cuộn. Mỗi widget có dấu "−" ở góc trên trái và tên loại bên dưới. Chấm dọc bên phải khung, theo widget đang ở giữa.
- **Thanh trên:** "+" (trái) mở thẳng bảng chọn widget; chọn widget tự vẽ ở cỡ của ngăn xếp thì thêm vào cuối ngăn xếp (đủ 10 thì nút "+" mờ). "Xong" (phải) thoát.
- **Thanh dưới:** nút tròn "Xoay vòng thông minh" kèm trạng thái Bật / Tắt, chạm để đổi. Không có "Gợi ý widget" của iOS (ta không có dữ liệu thói quen).
- **Thao tác:** "−" xóa widget khỏi ngăn xếp (xóa hẳn widget đó, hỏi xác nhận bằng thẻ xác nhận chung); nhấn giữ rồi kéo một widget trong danh sách để đổi thứ tự. Còn 1 widget thì thoát chế độ và giải tán ngăn xếp (con về đúng ô). Kéo widget ra Home: để sau (D10).
- **Thoát:** "Xong", Back, nút Home, chạm vùng nền ngoài khung: widget hết rung, ngăn xếp thu về đúng khung trên lưới (hoạt ảnh ngược), hiện widget đang ở giữa lúc thoát.

### Xoay vòng thông minh

- Mỗi loại widget tính một điểm từ dữ liệu sẵn có trên máy (hàm thuần `StackRelevance`, test được bằng tay):
  - Thời tiết: sáng sớm (6–9 giờ); có mưa / giông trong vài giờ tới; nhiệt độ cực đoan.
  - Pin: ≤ 20 % hoặc đang sạc.
  - Lịch: đầu ngày (widget chỉ hiện ngày tháng, không đọc sự kiện).
  - Đồng hồ, Ảnh, App gần đây: điểm nền thấp, không chủ động giành lên đầu.
- Chỉ xoay khi ngăn xếp KHÔNG trước mắt người dùng: lúc Home quay lại tiền cảnh, lúc lật tới trang có ngăn xếp, lúc mở Today. Không nhảy khi đang nhìn.
- Người dùng vừa tự vuốt (`manualAt`) thì không tự xoay trong 1 giờ. Công tắc theo từng ngăn xếp, mặc định bật.

## Bản đồ file và giao diện (để các task khớp nhau)

- `domain/layout/StackPlanner.kt` (Task 2): `MAX_ITEMS = 10`; `enum Kind { BUILTIN_WIDGET, STACK, OTHER }`; `data class Participant(kind, spanX, spanY, count = 1)`; `canStack(dragged, target): Boolean`; `isInCenterZone(dx, dy, cardW, cardH, wasInside): Boolean` (60 % vào / 70 % ra).
- `domain/model/PlacedItem.kt` (Task 1): `PlacedStack(itemId, position, children: List<PlacedWidget>) : PlacedWidgetBase`.
- `domain/model/StackState.kt` + `domain/repository/WidgetStackRepository.kt` (Task 1): `StackState(stackId, currentChildId, smartRotate, manualAt)`; `states: Flow<Map<Long, StackState>>`, `setCurrent(stackId, childId, manual)`, `setSmartRotate(stackId, enabled)`, `forget(stackIds)`. Trạng thái KHÔNG nằm trong luồng bố cục (vuốt không dựng lại bố cục).
- `LayoutRepository` (Task 1): `createStack(draggedId, targetId): Long?`, `addToStack(itemId, stackId): Boolean`, `addWidgetToStack(kind, stackId): Long?`, `reorderStack(stackId, orderedChildIds): Boolean`, `removeFromStack(childId): Boolean`; `removeItem(itemId): List<Long>` trả id các widget tự vẽ đã xóa (để dọn cấu hình).
- Room v4: `widget_stacks` (`WidgetStackEntity`, `WidgetStackDao`), `launcher_items.itemType = 5`.

## Task (mỗi task một commit, báo cáo xong từng task)

- [x] **Task 1 — Dữ liệu Home.** `WidgetStackEntity` + DAO, `MIGRATION_3_4`, `itemType = 5`; domain `PlacedStack(itemId, position, children, currentChildId, smartRotate)`; `LayoutRepository` + `LayoutReconciler`: tạo ngăn xếp, thêm vào ngăn xếp, đổi thứ tự, xóa con (giải tán), xóa ngăn xếp, đặt widget đang hiện, công tắc. Rà MỌI chỗ đang hiểu "`container > 0` là thư mục" và mọi `when` trên `PlacedItem` / guard `PlacedWidgetBase` (bài học G2c); liệt kê trong Nhật ký. Cập nhật `docs/reference/room-schema.md`.
- [x] **Task 2 — `StackPlanner`** (vùng giữa, `canStack`, giới hạn 10) dùng chung Home / Today.
- [x] **Task 3 — Kéo thả Home.** `HomeDragState`: hover gộp widget (vùng giữa, cùng cỡ) tách khỏi đổi chỗ WS; hiệu ứng lớp kính phóng to; thả ghi gộp; thả thẻ từ bảng chọn vào ngăn xếp.
- [x] **Task 4 — Hiển thị Home.** `StackCell` (pager dọc, cắt khung thẻ, chấm, cử chỉ thắng Spotlight), chạm / nhấn giữ / menu, dấu "−" xóa ngăn xếp, ảnh kéo của ngăn xếp.
- [x] **Task 5 — Chế độ Sửa ngăn xếp** (D9): mục "Sửa ngăn xếp" trong menu nhấn giữ; lớp phủ riêng (nền mờ, phóng ra giữa như mở thư mục, rung); danh sách dọc có "−", tên, chấm; "+" mở thẳng bảng chọn widget và thêm vào ngăn xếp; "Xong"; nút Xoay vòng thông minh; đổi thứ tự bằng kéo; thoát thu về đúng khung. Chuỗi hiển thị đủ 9 file `strings.xml`.
- [x] **Task 6 — Today.** Định dạng DataStore mới (đọc được chuỗi cũ, ghi `docs/reference/config-schema.md`), gộp khi kéo trong chế độ sửa Today, vẽ ngăn xếp trong lưới Today, cử chỉ thắng cuộn Today, dùng lại chế độ Sửa ngăn xếp (vào từ menu nhấn giữ trên Today).
- [x] **Task 7 — Xoay vòng thông minh.** `StackRelevance`, kích hoạt (Home resume, lật tới trang, mở Today), chặn khi vừa vuốt tay, lưu `currentChildId` / `manualAt`.
- [x] **Task 8 — Kiểm trên máy và tài liệu.** Live 4 (API 30, kính mờ tĩnh) và Oppo (API 34, kính thật); bài học `docs/lessons/widgets.md`, `drag-and-layout.md`; đánh dấu Xong khi chủ dự án kiểm ổn.

## Câu hỏi đã chốt

Q1–Q3 theo đề xuất (D10), Q4 = 60 % (D7), Q5 = hiện thường trực (D8), thêm chế độ Sửa ngăn xếp riêng (D9). Chủ dự án 2026-11-27.

## Rủi ro

- Rà chỗ hiểu "`container > 0` là thư mục": bỏ sót thì con của ngăn xếp có thể bị coi là app trong thư mục (đếm thư mục, giải tán, dọn hàng mồ côi). Task 1 liệt kê mọi chỗ trước khi sửa.
- Migration v4 không đảo được: số phiên bản Room chỉ được tăng (bài học 2026-11-23).
- Kính: thẻ ngăn xếp là một bề mặt kính như một widget; nhiều renderer sống cùng lúc có thể làm giật trang. Chỉ giữ trang đang hiện ± 1, đo trên Live 4.

## Vòng sửa 1 (chủ dự án kiểm máy 2026-11-30) — đã duyệt 2026-11-30 (R3: chụp cả Today; R5: chủ dự án chọn icon `f7:rectangle-stack` của Framework7 Icons qua Iconify thay cho SF Symbols)

Mỗi mục một commit, báo cáo sau từng mục.

- [x] **R1 — Kính phóng khi sắp gộp, học theo kính thư mục.** Hiện tại `StackHoverCard` làm MỜ nội dung widget đích rồi vẽ một tấm kính cùng cỡ đè lên, nên widget đích bị che. Sửa: widget đích vẫn hiện nguyên; tấm kính nằm SAU widget, lớn hơn thẻ (khoảng 1,1 lần), phóng từ 0,6 lên 1 bằng lò xo HOVER (900 / 0.6) và hiện dần, cùng kiểu kính với tấm sau app đích khi sắp tạo thư mục (`dsFrosted(GlassRole.FOLDER_CELL)`, bo góc theo thẻ). Dùng chung cho Home và Today.
- [x] **R2 — Vuốt ngăn xếp bị khựng: ngăn xếp nhận cử chỉ trước.** Đọc lại luồng: pager dọc của ngăn xếp chỉ nhận kéo khi đã vượt touch slop theo trục dọc, trong khi pager ngang của Home (và khung cuộn Today) cũng đang dò slop trên cùng chuỗi chạm. Ngón tay hơi lệch ngang là pager ngang thắng trước, hoặc hai bên giành nhau ở mấy khung đầu → khựng. Sửa: ngăn xếp tự bắt cử chỉ ở pass `Initial` (trước pager Home, khung cuộn Today và ô widget): vượt slop mà trục dọc trội thì ngăn xếp nhận và tiêu thụ cả chuỗi, tự cuộn pager (`dispatchRawDelta`) rồi dừng trang theo vận tốc; trục ngang trội thì nhả cho Home lật trang. Tắt cử chỉ có sẵn của pager dọc (`userScrollEnabled = false`), bỏ `NestedScrollConnection` vá ở Task 6. Nhấn giữ (vào edit mode, kéo ngăn xếp) vẫn do cử chỉ gốc như cũ. Nếu sửa xong vẫn khựng thì nguyên nhân còn lại là hiệu năng (hai lớp kính thật trượt cùng lúc): đặt log thời gian khung để anh đo.
- [x] **R3 — Lớp phủ mờ của chế độ Sửa ngăn xếp như thư mục.** Home: API 31+ đã làm mờ lớp Home bằng `Modifier.blur`; dưới API 31 chỉ tối. Sửa: dưới API 31 dùng đúng đường của thư mục (chụp lớp Home, làm mờ nền, hiện dần đè lên + tối), bật cả khi chế độ Sửa ngăn xếp mở. Today: API 31+ làm mờ trang Today khi chế độ Sửa ngăn xếp / menu ngăn xếp mở; dưới API 31 tối đậm hơn (chưa có ảnh chụp lớp Today; nếu anh muốn đúng như thư mục thì làm thêm chụp lớp Today).
- [x] **R4 — Khung chế độ Sửa ngăn xếp rộng hơn, kính theo API.** Đệm quanh widget tăng (ngang 24 dp, dọc 20 dp) để dấu "−" không bị cắt; thẻ 4 × 2 không còn đủ chỗ thì THU NHỎ widget trong chế độ này (vẽ cỡ thật rồi scale) chứ không bóp đệm như bây giờ. Khung, nút "+" và "Xong": kính thật từ API 31, kính mờ tĩnh dưới API 31 (lấy mẫu ảnh chụp mờ của R3, như bảng thư mục).
- [x] **R5 — Icon "Sửa ngăn xếp".** Icon thật của iOS là SF Symbols, giấy phép của Apple chỉ cho dùng trong app chạy trên nền tảng Apple → KHÔNG dùng được trên Android. Đề xuất: `stacks` (hoặc `stack`) của Material Symbols (Apache 2.0), kiểu Rounded cho hợp iOS, tải SVG từ repo `google/material-design-icons` rồi chuyển thành vector drawable `ic_shortcut_menu_edit_stack.xml`, tô màu như các icon menu khác.

## Vòng sửa 5 — "App gần đây" gộp được trên Today (chủ dự án duyệt 2026-12-02)

**Vì sao trước đây Today không gộp:** không phải quyết định sản phẩm. D3 liệt kê "app gần đây" trong nhóm gộp được, và Home gộp được từ WF (`WidgetKind.RECENTS`, `StackRelevance` = `BASE_LOW`). Nguồn gốc: WF cho `TodayWidget.builtin` bỏ RECENTS để Today vẽ thẻ này theo nhánh riêng `isRecents`. Task 6 lại dựa vào `builtin` để xét gộp (`asParticipant`, `TodayWidgetsStore.stack`, `readStack`), nên thẻ "App gần đây" của Today thành `Kind.OTHER`. Sau đó comment và `config-schema.md` ghi hiện trạng này thành luật. iOS cho widget gợi ý app (Siri Suggestions) vào Smart Stack.

**Lỗi kèm theo:** "+" của chế độ Sửa ngăn xếp Today có ô "App gần đây" (bảng chọn lọc theo cỡ, gồm RECENTS). `addToStack` ghi con `cid:recents` nhưng `readStack` bỏ con này khi đọc, nên widget vừa thêm biến mất.

- [x] **S1 — Loại dùng cho ngăn xếp.** Thêm `TodayWidget.stackKind: WidgetKind?` (`WidgetKind.fromId(kindId)`, GỒM RECENTS). `builtin` giữ nguyên (nhánh vẽ thường của Today). Dùng `stackKind` ở `TodayGridModel.asParticipant` (→ `BUILTIN_WIDGET`), `asPlacedStack` (con recents → `PlacedWidget(kind = RECENTS)`, vẽ qua `HomeWidgetCell` → `HomeRecentsWidget` như Home), `TodayWidgetsStore.stack` (nguồn và đích). `readStack` bỏ điều kiện `!= RECENTS`. Ghi chuỗi không đổi (`cid:recents`). Ngăn xếp giải tán còn con recents thì con về thành thẻ "App gần đây" thường.
- [x] **S2 — Tài liệu.** `config-schema.md` (bỏ "không có `recents`"), comment SS ở `TodayGridModel`, `TodayWidget`, `TodayWidgetsStore`; bài học "đừng ghi hiện trạng code thành luật" vào `docs/lessons/widgets.md`.

Không đổi planner (`StackPlanner.canStack` đã nhận `BUILTIN_WIDGET`), nên không thêm unit test. Kịch bản kiểm trên máy: (1) Today chế độ sửa: kéo "App gần đây" 4 × 2 vào giữa widget 4 × 2 khác → gộp; kéo widget 4 × 2 vào giữa "App gần đây" → gộp. (2) Vuốt dọc ngăn xếp tới trang "App gần đây": bấm icon mở app; chế độ sửa không mở app. (3) Chế độ Sửa ngăn xếp Today: tên "App gần đây"; "+" → "App gần đây" thêm được và còn sau khi đóng / mở lại Today. (4) Xóa bớt còn 1 con là "App gần đây" → thành thẻ thường đúng chỗ. (5) Home không đổi.

## Nhật ký

| Ngày | Task | Việc | Commit | Kiểm |
|---|---|---|---|---|
| 2026-11-27 | Plan | Viết plan, chờ duyệt | | |
| 2026-11-27 | Plan | Chốt Q1–Q5; thêm chế độ Sửa ngăn xếp riêng theo ảnh iOS (D9), bỏ bảng sửa dạng sheet | | |
| 2026-11-27 | 2 | `StackPlanner` (vùng giữa 60 % vào / 70 % ra, cùng cỡ, tối đa 10). Làm trước Task 1 (Task 1 dùng nó) | 381538c | Chưa build |
| 2026-11-27 | 1 | Room v4 `widget_stacks`, `itemType = 5`, `PlacedStack`, `WidgetStackRepository`; tạo / thêm / xóa con / giải tán trong `LayoutReconciler`. Gộp `removeFromStack` vào `removeItem` (trả id widget đã xóa). Rà `container > 0`: `assemble` (mồ côi), `removeItem`, `dissolveFolderIfNeeded` (chỉ xét FOLDER). `4.json` do bản build của chủ dự án sinh ra, cần commit | f031309 | Chưa build |
| 2026-11-27 | 3 | Hover gộp ở vùng giữa (trước luật đổi chỗ WS), lớp kính phóng; thả = gộp, ảnh kéo co vào thẻ; thẻ từ bảng chọn cũng gộp | 4550920 | Chưa build |
| 2026-11-27 | 4 | `HomeStackCell` (pager dọc, chấm, cắt thẻ), vuốt xuống không mở tìm kiếm trên ngăn xếp, menu nhấn giữ riêng, "−" xóa cả ngăn xếp (câu riêng), ảnh kéo; chuỗi 9 ngôn ngữ | 9462d9d | Chưa build |
| 2026-11-27 | 5 | Chế độ Sửa ngăn xếp (lớp phủ riêng, phóng ra giữa, rung, "−", tên, chấm, "+" mở bảng chọn lọc theo cỡ, "Xong", Xoay vòng thông minh, kéo đổi thứ tự) | f431ebb, 692c57d | Chưa build |
| 2026-11-27 | 6 | Today: định dạng `id|s|w|cid:kind,...` (config-schema mục 4b), gộp khi kéo, vẽ ngăn xếp, kéo dọc không cuộn Today, menu + chế độ Sửa ngăn xếp vẽ trên Today | 4e492ee | Chưa build |
| 2026-11-27 | 7 | `StackRelevance` + `StackSmartRotator`: xoay lúc Home resume, trang có ngăn xếp dừng, Today mở hẳn; nghỉ 1 giờ sau khi tự vuốt | 0bc6d85 | Chưa build |
| 2026-11-29 | Sửa build | `TodayEntry` không có `state` (4b81807); `return@key` trong `key {}` làm D8 từ chối `HomeStackEditorKt` (e7ec2d1) | | Chủ dự án build |
| 2026-11-30 | R1–R4 | Kính sau widget đích (fe17ab4); ngăn xếp bắt cử chỉ ở pass Initial (3d9381e); nền mờ chế độ Sửa ngăn xếp Home + Today, dưới API 31 chụp lớp (d57d16a); đệm 24/20 dp, thu nhỏ thẻ rộng, kính theo API (4daa371) | | Chủ dự án kiểm |
| 2026-11-30 | Vòng sửa 2 | Dấu "−" bị cắt ở widget kề / khi vuốt (lớp alpha < 1 cắt phần tràn: nới khung item); hoạt ảnh thêm / xóa trong chế độ Sửa ngăn xếp (6fae5c8). R5: icon `f7:rectangle-stack` (f4fcb49) | | Chủ dự án kiểm |
| 2026-11-30 | Vòng sửa 3 | Hoạt ảnh thêm / xóa chậm lại, chờ thẻ xác nhận / bảng chọn đóng (0f97599); Today: dấu "−" lệch vào giữa thẻ (từ R1) và ngăn xếp biến mất sau khi thoát chế độ Sửa (`graphicsLayer` không chạy lại) (ebb63d5) | | Chủ dự án kiểm |
| 2026-11-30 | Vòng sửa 4 | Today không gộp được (widget đích đổi chỗ ngay khi ngón tay vào khung): Today theo nhịp tạo thư mục của Home (gộp sau 100 ms ở vùng giữa, đổi chỗ đích gộp được chỉ khi ngón dừng 500 ms), ảnh kéo co vào đích khi thả (8a08759). Home đã dùng sẵn nhịp này | | Chờ kiểm |
| 2026-11-30 | Sửa Today | Kéo thả Today (chủ dự án kiểm): 2 × 2 thả vào nửa hàng trống / dưới cùng bị bật về; 4 × 2 chỉ đẩy một widget của hàng (và vào hàng chỉ có một 2 × 2); đổi qua đổi lại khi bố cục chảy lại; nháy ô cũ và đứng ~750 ms lúc thả (lambda `offset` không đọc `pos`). Thêm widget 2 × 2 lấp nửa trống đầu tiên, cuộn tới rồi phình ra | | Chủ dự án kiểm |
| 2026-11-30 | Xong | Chủ dự án kiểm ổn ("tốt rồi đấy"), đánh dấu xong Task 1–8 và R1–R5 | | |
| 2026-12-02 | Vòng sửa 5 | S1 `TodayWidget.stackKind` (gồm RECENTS) cho `asParticipant`, `asPlacedStack`, `TodayWidgetsStore.stack`; `readStack` nhận `cid:recents`. S2 config-schema, bài học `widgets.md`. Kiểm ở VM: `TodayWidget.kt` biên dịch kotlinc 2.0.21 + kiểm `stackKind` / `builtin` | | Chủ dự án kiểm ổn 2026-12-02 |
| 2026-11-27 | 8 | Bài học `drag-and-layout.md`, `widgets.md`, AGENTS.md (CRLF khi `git add` ở VM). Chờ chủ dự án build, kiểm Live 4 + Oppo rồi mới đánh dấu Xong | | |
