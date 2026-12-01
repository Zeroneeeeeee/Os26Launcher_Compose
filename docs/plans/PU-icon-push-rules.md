# PU — Luật đẩy dồn icon nhất quán (theo iOS 18+ / 26) — Plan

**Mục backlog:** B28 (chủ dự án 2026-12-01). **Bắt đầu:** 2026-12-01. **Trạng thái:** Xong 2026-12-01 (chủ dự án kiểm trên máy).
**Đổi schema Room:** không. **Đổi định dạng DataStore:** không.

**Goal:** Một nguyên tắc duy nhất cho icon trên lưới chính: chỉ dịch icon khi buộc phải dịch, và dịch ít nhất có thể; khe trống là chỗ chặn dây chuyền đẩy. Hết cảnh "lúc trông như tự sort, lúc không".

## Hiện trạng (đọc code 2026-12-01)

Luật đang lẫn hai kiểu: giữ chỗ (kiểu iOS 18+) và dồn lại (kiểu iOS 17).

| Thao tác | Code | Hiện tại | Kiểu |
|---|---|---|---|
| Kéo icon đi | `GridInsertPlanner.plan` (gỡ item kéo) | Để lại ô trống | Giữ chỗ |
| Thả vào ô trống | `GridInsertPlanner.plan` | Nằm đúng ô | Giữ chỗ |
| Thả vào ô có icon | `GridInsertPlanner.plan`, nhánh icon | Icon ở ô đích + MỌI icon sau nó xếp sát từ ô kế: khe phía sau bị ăn hết | Tự sort |
| Icon tràn sang trang kế | `GridInsertPlanner.insertBlock` | Ô đầu trang kế có icon thì xếp sát lại CẢ trang kế | Tự sort mạnh |
| Ẩn app (`setHidden`), "Xóa khỏi Màn hình chính" (`removeFromHome`) | `removePlacementInTransaction` → `compactPageAfterRemoval` → `GridRemovePlanner` | Mọi icon sau nó lùi 1 ô tự do, nhảy qua khe, đổi hàng | Tự sort |
| Xóa item bằng dấu "−" đi đường `removeItem` | `LayoutReconciler.removeItem` | Để lại ô trống | Giữ chỗ |
| Gỡ cài đặt app | `deleteAndCompact` → `GridRemovePlanner` | Như ẩn | Tự sort |
| Lạc quan ở UI khi ẩn | `HomeViewModel.removeAndCompact` → `GridRemovePlanner` | Như ẩn | Tự sort |
| Gom nhóm từ Cài đặt (AG) | `groupIntoFolder` → `compactAfterBulkRemoval` | Như ẩn (AG QĐ 8 chọn dồn) | Tự sort (có chủ ý) |
| Thả app lên app / vào thư mục | `createFolder`, `addToFolder` | Ô cũ để trống | Giữ chỗ |
| App mới / bỏ ẩn | `NewAppPlacementPlanner` | Sau icon cuối trang cuối (C20) | Giữ chỗ |
| Thư mục giải tán | `dissolveFolderIfNeeded` | App về ô thư mục | Giữ chỗ |
| Đổi cỡ lưới | `GridReflowPlanner` | Sort toàn bộ | Có chủ ý |

Ví dụ (lưới 4 cột, `_` = ô trống), bố cục `A B _ C / D E F _ / G _ _ _`:
- Thả X vào ô B, hiện tại: `A X B C / D E F G / _ _ _ _` (khe (2,0) mất, G nhảy lên hàng 2).
- Ẩn A, hiện tại: `B _ C D / E F _ G / _ _ _ _` (D và G nhảy lên hàng trên).

## Tham khảo iOS (tra 2026-12-01)

- iOS 18+ đặt icon ở bất kỳ ô nào của lưới ẩn, giữ khe trống, hàng / cột trống (MacRumors, Macworld). Springboard vẫn coi icon là dãy theo thứ tự đọc.
- iOS 26: cách đặt app như iOS 18 (Engadget).
- Luật đẩy chính xác của iOS 26 **không có tài liệu**. R1 / R2 là suy luận hợp lý từ hai điều trên, **chưa đo trên máy iOS 26**.
- Gỡ app trên iOS 18: có báo cáo người dùng thấy app trượt lấp chỗ. Plan này chọn **để lỗ** (R3b) cho nhất quán tuyệt đối: lệch iOS có chủ ý, chủ dự án chốt.

## Quyết định đã chốt (chủ dự án 2026-12-01)

Mọi luật tính trên **dãy ô tự do S** của trang (ô không bị widget phủ, theo thứ tự đọc, `PageGeometry.freeIndices`), nên dây chuyền tự nhảy qua ô bị widget phủ. "Ô trống" = ô của S không có icon.

- **R1 — Thả vào ô có icon.** Gọi `k` là vị trí ô đích trong S (đã qua `resolveInsertSeq`), trang đã gỡ item đang kéo.
  1. `S[k]` trống: đặt item vào đó, xong.
  2. `f` = ô trống gần nhất SAU `k`, `b` = ô trống gần nhất TRƯỚC `k` (cùng trang).
  3. Có `f` và (không có `b` hoặc `f − k ≤ k − b`): icon ở `S[k .. f−1]` dịch +1. Ngược lại có `b`: icon ở `S[b+1 .. k]` dịch −1. Hai phía bằng nhau thì chọn phía sau. Item kéo vào `S[k]`.
  4. Không có `f` lẫn `b` (trang kín): icon ở `S[k .. cuối]` dịch +1, icon ở ô cuối của S tràn → R2.
  - Kéo icon trong cùng trang: ô cũ của nó là một ô trống như mọi ô trống khác, nên thường là phía gần nhất (cảm giác "đổi chỗ" của iOS).
- **R2 — Tràn trang.** Icon tràn vào `S[0]` của trang kế theo R1 (ở `k = 0` chỉ có phía sau); trang kế kín thì tràn tiếp; hết trang thì tạo trang mới ở cuối, icon ở ô (0,0). Không bao giờ xếp sát lại cả trang. Không bao giờ đẩy ngược về trang trước.
  - Mọi trang kín, kéo icon từ trang cuối lên ô đầu trang 1: mỗi trang dịch dây chuyền 1 bậc, lỗ ở trang cuối hút dây chuyền, không tạo trang mới; thứ tự tương đối giữ nguyên (chủ dự án chấp nhận).
  - Dữ liệu lệch (FX3: trang có nhiều icon hơn S vì trùng ô) có thể tràn nhiều icon: chèn lần lượt icon thứ `i` của khối vào `S[i]` trang kế theo R1 (chiều sau), không ném lỗi.
- **R3b — Item rời trang thì để lỗ.** Ẩn, "Xóa khỏi Màn hình chính", gỡ cài đặt app: chỉ xóa hàng, không dịch item nào (giống kéo icon đi). Trang hết item vẫn bị dọn (EP).
- **Không đổi:** toàn bộ luật widget (`planWidget`, đổi chỗ WS, ngăn xếp SS, neo widget, `WidgetPlacementPlanner`); thả vào ô trống; kéo đi để lỗ; app mới sau icon cuối (C20); đổi cỡ lưới (`GridReflowPlanner`); thư mục, dock; dọn trang trống (EP); thư mục giải tán về ô thư mục; xem trước chỉ trang đang xem (M7); hẹn giờ gộp / đẩy (`HOVER_ARM_MS`, `PUSH_ARM_MS`).

## Câu hỏi còn mở

- **Q1 — Gom nhóm từ Cài đặt (AG QĐ 8 chọn dồn).** Đề xuất **giữ dồn**: đó là thao tác sắp xếp hàng loạt chủ động (như đổi cỡ lưới), gom 20 app mà để 20 lỗ rải khắp trang thì xấu. Thả app lên app ở lưới không đi đường này (vốn để lỗ). Giữ dồn thì `GridRemovePlanner` chỉ còn AG dùng; bỏ dồn thì file này hết nơi dùng và Claude sẽ xin xóa.

## Task

### Task 1: R1 + R2 trong `GridInsertPlanner`

**Files:**
- Modify: `domain/layout/GridInsertPlanner.kt` — nhánh icon của `plan` (thay đoạn `toShift` / `capacity` bằng R1); hàm chèn tràn MỚI cho icon theo R2. `planWidget` giữ nguyên `insertBlock` cũ (không đổi luật widget). Sửa KDoc đầu object và KDoc `plan`.
- Modify (nếu cần helper): `domain/layout/PageGeometry.kt`.

Không phải sửa nơi gọi: `LayoutReconciler.moveItem` (ghi thật), `HomeViewModel` (lạc quan), `HomeDragState.applyGridPreview` (xem trước) dùng chung planner.

- [x] **Step 1:** R1 bước 1–3 (trang còn ô trống).
- [x] **Step 2:** R1 bước 4 + R2 (trang kín, tràn dây chuyền, tạo trang mới, khối tràn FX3).
- [x] **Step 3:** KDoc khớp code.
- [x] **Step 4:** Chủ dự án build `.\gradlew.bat :app:assembleDebug`, chạy `.\gradlew :app:testDebugUnitTest` (sửa `GridInsertPlannerTest`; 4 test `GridMetricsTest` hỏng từ trước, B9), kiểm tay T1–T7, T10, T11.

### Task 2: R3b — bỏ dồn khi item rời trang

**Files:**
- Modify: `data/layout/LayoutReconciler.kt`
  - `removePlacementInTransaction`: bỏ gọi `compactPageAfterRemoval`; xóa hàm `compactPageAfterRemoval` (hết nơi gọi).
  - `deleteAndCompact`: bỏ vòng dồn từng trang, giữ xóa hàng + `deleteEmptyPages`; đổi tên `deleteAndPrune` và sửa KDoc (cả KDoc `removeItem`, KDoc đầu file dòng ~59).
  - `groupIntoFolder` / `compactAfterBulkRemoval`: theo Q1.
- Modify: `ui/home/HomeViewModel.kt` — `removeAndCompact` chỉ gỡ item khỏi trang (đổi tên `removeFromPages`).
- Modify: `domain/layout/NewAppPlacementPlanner.kt` — KDoc dòng 6 (còn ghi "Gỡ app vẫn dồn ô").
- Modify: `domain/layout/GridRemovePlanner.kt` — KDoc ghi chỉ còn AG dùng (nếu Q1 = giữ dồn).

- [x] **Step 1:** Reconciler (ẩn, xóa khỏi Màn hình chính, gỡ cài đặt).
- [x] **Step 2:** ViewModel (lạc quan khớp đường ghi thật).
- [x] **Step 3:** KDoc, theo Q1.
- [x] **Step 4:** Chủ dự án build, kiểm tay T8, T9.

### Task 3: Tài liệu

- [x] `docs/lessons/drag-and-layout.md`: luật R1 / R2 / R3b, ví dụ.
- [x] Rà các chỗ mô tả luật dồn còn hiệu lực và sửa cho khớp: `docs/reference/Launcher-Features.md`, `docs/reference/room-schema.md`, `docs/reference/project_structure.md`, `docs/lessons/settings-and-data.md` (plan cũ trong `plans/`, `knowledgements/`, `report/` là lịch sử, không sửa).
- [x] `docs/AGENTS.md`: kinh nghiệm rút ra (nếu có).
- [x] `plans/BACKLOG.md` (B28 sang "Đã xong"), `plans/README.md`.

## Kịch bản kiểm tay (lưới 4 × 6)

Ký hiệu: hàng cách nhau bằng ` / `, `_` = ô trống; chỉ ghi các hàng liên quan.

| # | Bố cục đầu | Thao tác | Kết quả đúng |
|---|---|---|---|
| T1 | `A B _ C / D E F _ / G _ _ _` | Kéo X từ dock thả vào ô B | `A X B C / D E F _ / G _ _ _` |
| T2 | `A B _ C / D E F _` | Kéo A thả vào ô C | `_ B C A / D E F _` |
| T3 | `A B C D / E _ _ _` | Kéo X từ dock thả vào ô A | `X A B C / D E _ _` |
| T4 | `_ A _ _` | Kéo X từ dock thả vào ô A (hai phía cách bằng nhau) | `_ X A _` |
| T5 | 3 trang kín (24 / 24) | Kéo icon cuối trang 3 thả vào ô (0,0) trang 1 | Mỗi trang dịch 1 bậc (cuối trang 1 sang đầu trang 2, cuối trang 2 sang đầu trang 3); vẫn 3 trang; thứ tự tương đối giữ |
| T6 | Như T5 | Kéo một app từ dock thả vào ô (0,0) trang 1 | Như T5, thêm trang 4 có đúng 1 icon ở (0,0) |
| T7 | Trang 1 chỉ trống ô (0,0), trang 2 có icon | Kéo X từ dock thả vào ô (3,5) | Icon ô 1..23 lùi 1 bậc, X ở (3,5); trang 2 không đổi |
| T8 | `A B _ C / D E F _` | Ẩn A (dấu "−") | `_ B _ C / D E F _`; không icon nào khác dịch |
| T9 | Một trang chỉ có 1 app | Gỡ cài đặt app đó (từ Cài đặt hệ thống) | Trang đó bị xóa; các trang khác không đổi. Gỡ một app ở trang đông: chỉ để lỗ |
| T10 | Widget 4 × 2 ở hàng 1–2, `A B _ _` ở hàng 3 | Kéo X từ dock thả vào ô A | `X A B _` ở hàng 3; widget đứng yên |
| T11 | Như T1, T2 | Giữ ngón tay trên ô đích 500 ms (xem trước) rồi thả | Xem trước khớp đúng kết quả thả |

## Nhật ký

| Ngày | Task | Việc | Ghi chú |
|---|---|---|---|
| 2026-12-01 | — | Viết plan; chủ dự án duyệt, Q1 = giữ dồn ở AG | |
| 2026-12-01 | 1 | Code R1 / R2: `GridInsertPlanner.plan` nhánh icon + `chainInsert`; `planWidget` giữ `insertBlock` cũ | Harness tạm (kotlinc, ngoài repo) 14/14 ca: T1–T7, T10, thả về chỗ cũ, thả ô trống, khác trang, khe sau gần hơn, ô đích bị widget phủ, FX3 trùng ô. Chờ chủ dự án build + kiểm tay |
| 2026-12-01 | 2 | Code R3b: `removePlacementInTransaction` thôi dồn (xóa `compactPageAfterRemoval`); `deleteAndCompact` → `deleteAndPrune` (chỉ xóa hàng + dọn trang trống); bỏ tham số `grid` thừa ở `removePlacementInTransaction`, `deleteAppsAndFixFolders`; `HomeViewModel.removeAndCompact` → `removeFromPages`; KDoc `GridRemovePlanner` (chỉ còn AG dùng, Q1), `NewAppPlacementPlanner` | Rà diff tay (không build được trong máy ảo). Chờ chủ dự án build + kiểm T8, T9 |
| 2026-12-01 | 1 | Sửa ruling "không test": AGENTS cho phép unit test `domain/layout` và đã có `GridInsertPlannerTest`. Đổi tên 4 test mô tả luật cũ, thêm 5 test PU; kết quả `plan` để item đang kéo đứng đầu như trước PU | `kotlinc` + shim JUnit ngoài repo (Maven bị chặn): 60/60 pass (GridInsert, GridRemove, GridReflow, NewAppPlacement, PageGeometry); 4 test PU FAIL trên planner cũ `4e28791` |
| 2026-12-01 | 3 | Docs: `lessons/drag-and-layout.md` mục PU, `AGENTS.md`, `Launcher-Features.md` (mục 8), `room-schema.md` (Q8) | |
| 2026-12-01 | — | Chủ dự án build, kiểm trên máy: ổn. Đóng plan, B28 sang "Đã xong" | |
