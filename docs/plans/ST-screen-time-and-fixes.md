# ST — Nút cuối Onboarding về Home, luật thẻ widget kiểu iOS, widget Screen Time, chẩn đoán mất danh sách app — Implementation Plan

> Làm theo `docs/AGENTS.md`. Làm trên `master` (chủ dự án 2026-11-30). Code từng Task, báo cáo, chờ xác nhận mới tick. Không viết test, trừ một test JVM
> cho hàm hình học thuần ở `core/ui` (ngoại lệ đã có của AGENTS.md, như `GridMetricsTest`). Lệnh cho PowerShell.

**Goal:** (1) Nút cuối Onboarding 0.5 về lưới Home như thiết kế gốc; (2) mọi widget trên lưới Home, tự vẽ hay của app khác, cùng cỡ ô thì cùng
kích thước thẻ (luật thẻ iOS tổng quát); (3) widget tự vẽ Screen Time 2 × 2 và 4 × 4; (4) đặt log chẩn đoán + script adb để xem hành vi khi danh
sách app rỗng / lỗi / thiếu, rồi mới quyết cách sửa.
**Architecture:** (1) `HomeEntry.open(context)` (có màn "Xin chào"). (2) Hàm thuần `widgetCardFrame` tổng quát theo spanX × spanY, dùng chung cho widget tự vẽ và
`HomeAppWidgetCell`. (3) `UsageStatsManager` → `ScreenTimeRepository` → `ScreenTimeWidgetHub` (như `BatteryWidgetHub`) → `ScreenTimeWidgetRenderer`
(Canvas, như các widget tự vẽ khác); quyền truy cập đặc biệt đi qua `PermissionRequester` (luật PA). (4) Log tag `AppListDiag` + lỗi giả lập chỉ ở
bản debug, bật bằng `adb shell am broadcast`; script `tools/debug/app-list-diag.ps1`.
**Tech Stack:** Kotlin, Compose, Hilt, Room, DataStore, `UsageStatsManager`, `AppOpsManager`, PowerShell + adb.
**Spec:** chủ dự án 2026-11-30 (chat): audit 11:25, trả lời 11:43 và 11:47; ảnh mẫu Screen Time 11:59; sửa Task 1 13:40, 13:54.
**Trạng thái:** Task 1 xong 2026-11-30; đang Task 2.

## Yêu cầu (chủ dự án)

| # | Yêu cầu |
|---|---|
| Y1 | Nút cuối Onboarding: "Vào Cài đặt" → "Về màn hình chính", về lưới Home như thiết kế ban đầu (anh lead), CÓ màn "Xin chào" (lần đầu mở app; sửa 13:40). Phụ đề 0.5 giữ nguyên. Back ở lưới Home đã bị chặn: đúng, không sửa |
| Y2 | Widget cùng cỡ phải cùng kích thước trên Home; dùng luật thẻ iOS tổng quát cho mọi cỡ (kể cả cỡ chỉ widget app mới có) |
| Y3 | Widget tự vẽ Screen Time kiểu iOS, cỡ 2 × 2 và 4 × 4. Mẫu 4 × 4: ảnh chủ dự án gửi 2026-11-30 11:59 (đã bỏ file; bố cục ghi ở Task 5 Step 3) |
| Y4 | Mất danh sách app sau khi máy khởi động lại (máy sếp, chưa tái hiện): chỉ đặt log + viết script test để xem hành vi qua các chẩn đoán A–D của audit, chưa sửa |

## Ruling (Claude tự quyết)

| # | Ruling | Vì sao | Sai thì tốn |
|---|---|---|---|
| R1 | Luật thẻ: `s2` = cạnh thẻ 2 × 2 = min(2·cellW + gapX, 2·cellH + gapY); "ô thẻ" `u = (s2 − gapX) / 2`; thẻ spanX × spanY rộng `spanX·u + (spanX−1)·gapX`, cao `spanY·u + (spanY−1)·gapX`, kẹp trong vùng ô; căn giữa ngang, neo trên (như PW) | Cho đúng y kích thước PW hiện có với 2 × 2 và 4 × 2; 4 × 4 = 2 thẻ nhỏ + khe như iOS; cỡ lẻ theo nửa đơn vị | Sửa một hàm |
| R2 | Bo góc thẻ = `min(w, h, s2) × 0,12` (trước: `min(w, h) × 0,12`) | Thẻ 4 × 4 không bo gấp đôi thẻ nhỏ (iOS cùng bo) | Bỏ tham số |
| R3 | Widget app: cỡ báo lúc gắn (`spanDp`) giữ nguyên; `onSized` tự báo lại cỡ thẻ thật | `onSized` đã chạy mỗi lần đổi cỡ; B13 lo thu nhỏ khi tràn | Đổi `spanDp` sang cỡ thẻ |
| R4 | Today giữ nguyên (ô Today đã là khung thẻ); bảng chọn của Today chỉ cho cỡ cao 2 ô (Screen Time ở Today chỉ 2 × 2) | Today chỉ có 2 × 2 / 4 × 2 (`TodayWidget.wide`) | Thêm 4 × 4 cho Today |
| R5 | Screen Time đếm thời gian app ở tiền cảnh trong ngày (00:00 giờ máy → bây giờ) từ `queryEvents`: `ACTIVITY_RESUMED` mở, `ACTIVITY_PAUSED`/`STOPPED`, `SCREEN_NON_INTERACTIVE`, `DEVICE_SHUTDOWN` đóng; app đang mở lúc 00:00 tính từ 00:00 (đọc sự kiện từ 00:00 − 6 giờ rồi cắt); đang mở lúc đọc thì đóng ở `now`. Không đếm chính launcher | Gần với Digital Wellbeing; `queryUsageStats` theo ngày gộp sai khung | Đổi nguồn |
| R6 | Màu theo hạng nhóm (như iOS: 3 nhóm dùng nhiều nhất có màu, còn lại xám): hạng 1 xanh dương `#0A84FF`, hạng 2 xanh ngọc `#30B0C7`, hạng 3 cam `#FF9F0A`, khác xám `#8E8E93`. Nhóm = `AppCategoryGrouper.groupOf`, nhãn = chuỗi nhóm của Thư viện (`library_page_group_*`) | Dùng lại phân nhóm có sẵn | Đổi bảng màu |
| R7 | App ẩn (`hidden_apps`): cộng vào tổng và vào phần xám, không bao giờ hiện tên / icon / màu nhóm | Luật "app ẩn không lộ dấu vết ở màn nào khác" (2026-11-20) | — |
| R8 | Bấm widget khi chưa có quyền → `PermissionRequester(USAGE_ACCESS)`; có quyền → mở Digital Wellbeing nếu `getLaunchIntentForPackage("com.google.android.apps.wellbeing")` có, không thì không làm gì | Android không có intent chung cho màn thời gian sử dụng; gói ColorOS chưa rõ nên không đoán | Thêm gói khi biết |
| R9 | Hub đọc lại tối đa 1 lần / 60 giây khi có widget hiện, và khi Activity resume (vừa cấp quyền về) | `queryEvents` cả ngày tốn vài chục ms | Đổi nhịp |
| R11 | Theo ảnh mẫu nhưng nền vẫn là thẻ kính + chữ trắng như mọi widget tự vẽ (ảnh là nền trắng mặc định của iOS); phần danh sách app là một lớp phủ sáng hơn trong thẻ (như vùng xám nhạt của ảnh). Vòng tròn chữ cái tên người dùng ở ảnh → vòng tròn icon đồng hồ cát (app không có tên người dùng) | Luật "widget nền thẻ kính như các widget khác" (2026-11-18) | Đổi nền sang trắng |
| R10 | Lỗi giả lập chỉ bật ở `BuildConfig.DEBUG`, dùng một lần rồi tự xóa; mã release không đọc | Không lọt vào bản phát hành | — |

## Vùng file

**Tạo:** `core/ui/WidgetCardGeometry.kt`, `app/src/test/.../core/ui/WidgetCardGeometryTest.kt`, `domain/screentime/ScreenTime.kt`,
`data/screentime/ScreenTimeRepositoryImpl.kt`, `ui/widget/ScreenTimeWidgetHub.kt`, `ui/widget/ScreenTimeWidgetRenderer.kt`,
`data/apps/AppListDiag.kt`, `app/src/debug/.../debug/AppListDiagReceiver.kt`, `tools/debug/app-list-diag.ps1`.
**Sửa:** `ui/home/HomeEntry.kt` (KDoc), `ui/onboarding/OnboardingActivity.kt`, `OnboardingStep.kt`, `ui/home/compose/HomeWidgetCell.kt`, `HomeAppWidgetCell.kt`,
`HomeGridPage.kt`, `HomeDragLayer.kt`, `HomeStackCell.kt`, `HomeDragState.kt`, `HomeWidgetPicker.kt`, `domain/model/WidgetKind.kt`,
`domain/layout/StackRelevance.kt`, `ui/widget/WidgetRenderer.kt`, `ui/home/HomeActivity.kt`, `ui/home/HomeViewModel.kt`, `core/permission/PermissionRequester.kt`,
`di/RepositoryModule.kt`, `data/apps/LauncherAppsDataSource.kt`, `data/apps/AppRepositoryImpl.kt`, `data/layout/LayoutRepositoryImpl.kt`,
`data/layout/LayoutReconciler.kt`, `AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`, `strings.xml` × 9, `colors.xml`, `.gitignore`.

## Global Constraints

- Chuỗi mới / sửa: đủ 9 file `strings.xml`; kiểm `gradlew.bat lintDebug` không có `MissingTranslation`.
- Không log tên app, nhãn, dữ liệu sử dụng; log chẩn đoán chỉ số lượng, tên package (package không phải dữ liệu cá nhân của người dùng) và thời gian.
- Không thêm dependency. Không đổi schema Room.
- Commit message tiếng Anh không dấu, dòng đầu `<type>: ...` ≤ 72 ký tự, có dòng attribution; chủ dự án tự commit trên Windows.
- Máy kiểm: Oppo PKD130 (Android 14) và Vsmart Live 4 (Android 11).

## Review Focus

1. Widget app cỡ lẻ hoặc cao hơn 2 hàng (1 × 1, 3 × 2, 4 × 3, 4 × 4) trên lưới tắt nhãn và lưới 4 × 5: thẻ không tràn vùng ô, căn giữa ngang, neo trên (Task 2 Step 1, ca thử 3–5).
2. Widget tự vẽ 2 × 2 / 4 × 2 sẵn có không đổi kích thước một pixel so với PW (Task 2 Step 1, ca thử 1–2).
3. Thu hồi quyền truy cập dữ liệu sử dụng khi widget đang hiện: widget chuyển sang trạng thái mời, không crash (Task 5 kiểm tay 4).
4. App mở xuyên nửa đêm, tắt màn hình giữa lúc dùng: không có khoảng âm, không đếm lúc màn tắt (Task 4 kiểm tay 2).
5. App ẩn đứng đầu thời gian dùng: không hiện trong danh sách app hay màu nhóm của Screen Time (Task 5 kiểm tay 5).

---

### Task 1: Nút cuối Onboarding về Home (Y1) ✅ (chủ dự án kiểm 2026-11-30 14:02)

**Files:** Sửa `ui/home/HomeEntry.kt`, `ui/onboarding/OnboardingActivity.kt` (sự kiện `Close`, dòng ~113–121), `ui/onboarding/OnboardingStep.kt:23`, `strings.xml` × 9.

**Interfaces:** Consumes `HomeEntry.open(context: Context)` (có sẵn, Hero Card dùng; chỉ sửa KDoc).

- [x] **Step 1:** KDoc `HomeEntry` nhắc thêm nút cuối Onboarding.
- [x] **Step 2:** `OnboardingActivity` `Close` → `HomeEntry.open(this)` rồi `finish()` (có màn "Xin chào"); sửa comment WI thành ST (chủ dự án 2026-11-30, quay lại thiết kế gốc OB).
- [x] **Step 2b (lỗi chủ dự án báo 13:46):** Home mở từ nút cuối nằm trên nền tối tới sau khi viết xong "hello" (ảnh nền hiện cùng hộp "Đặt làm mặc định"). Nguyên nhân: đường icon app không qua `SettingsActivity.onResume` nên không làm nóng Home (HW). Sửa: `OnboardingActivity` inject `HomeWarmup`, gọi `warmAfterNextFrame(this)` khi bước thành `DONE`.
- [x] **Step 3:** `OnboardingStep.DONE` dùng chuỗi mới `onboarding_go_home` (vi "Về màn hình chính", en "Go to Home Screen", 7 ngôn ngữ còn lại dịch); xóa `onboarding_go_settings` khỏi 9 file. `onboarding_done_subtitle` giữ nguyên.
- [x] **Step 4: Kiểm tay (Live 4):** xóa dữ liệu app → mở từ icon → Onboarding 0.1 → 0.5 (bỏ qua bước đặt mặc định) → "Về màn hình chính" → màn "Xin chào" rồi lưới Home; Back ở lưới bị chặn (đúng, không về Cài đặt). Lặp lại, đặt mặc định ở 0.4 → 0.5 → nút → Home của máy.

### Task 2: Luật thẻ iOS cho mọi widget trên Home (Y2)

**Files:** Tạo `core/ui/WidgetCardGeometry.kt`, `app/src/test/java/gambi/global/os26launcher/core/ui/WidgetCardGeometryTest.kt`. Sửa `ui/home/compose/HomeWidgetCell.kt`
(xóa `widgetCardFrame` cũ ở dòng ~138–146, sửa `widgetRadius` dòng ~273), `HomeAppWidgetCell.kt`, `HomeGridPage.kt:278–296`, `HomeDragLayer.kt:42–45`,
`HomeStackCell.kt:136`, `HomeDragState.kt:863–869`.

**Interfaces:**
- Produces `internal fun widgetCardFrame(widthPx: Int, heightPx: Int, spanX: Int, spanY: Int, gapXPx: Int, gapYPx: Int): IntRect` (vùng ô → khung thẻ trong vùng đó, R1) và `internal fun widgetCardSmallSidePx(widthPx: Int, heightPx: Int, spanX: Int, spanY: Int, gapXPx: Int, gapYPx: Int): Int` (= `s2`), cả hai trong `WidgetCardGeometry.kt`, tính bằng Float rồi làm tròn để 2 × 2 ra đúng `s2`.
- Produces `internal fun widgetRadius(width: Dp, height: Dp, smallSide: Dp? = null): Dp` (R2; `null` = như cũ, Today dùng).
- Produces `HomeAppWidgetCell(widget: PlacedAppWidget, gapXPx: Int? = null, gapYPx: Int? = null)`: có gap thì vẽ thẻ + host view trong khung thẻ như `HomeWidgetCell`; `null` (Today) phủ kín như cũ.
- `HomeWidgetCell(..., gapXPx: Int? = null, gapYPx: Int? = null, ...)` và `HomeStackCell` nhận thêm `gapYPx`.

- [x] **Step 1: Viết test** `WidgetCardGeometryTest` (cellW 160, cellH 200, gapX 40, gapY 28, vùng = span × cell + (span − 1) × gap):
  1. `twoByTwoMatchesPw`: vùng 2 × 2 (360 × 428) → `IntRect(0, 0, 360, 360)` (s2 = min(360, 428)).
  2. `fourByTwoMatchesPw`: vùng 4 × 2 (760 × 428) → `IntRect(0, 0, 760, 360)`.
  3. `fourByFourIsTwoSmallPlusGap`: vùng 4 × 4 (760 × 884) → rộng 760, cao 760 (2·360 + 40), `top = 0`.
  4. `oneByOneIsHalfUnit`: vùng 1 × 1 (160 × 200) → rộng = cao = 160 (u = (360 − 40) / 2), `left = 0`.
  5. `labelsOffWideArea`: cellW 200, cellH 150, gapX 40, gapY 28, vùng 2 × 2 (440 × 328) → s2 = 328, rộng = cao = 328, `left = 56`.
  6. `neverExceedsArea`: vùng 4 × 3 với cellH nhỏ (cellW 160, cellH 120, 760 × 416) → `bottom <= 416`, `right <= 760`.
- [x] **Step 2:** Chạy `.\gradlew :app:testDebugUnitTest --tests "*WidgetCardGeometryTest"` → FAIL (hàm chưa có).
- [x] **Step 3:** Viết `WidgetCardGeometry.kt` theo R1; chạy lại → PASS.
- [x] **Step 4:** Đổi mọi chỗ gọi sang hàm mới, truyền `cells.gutterY` / `c.gutterY`: `HomeWidgetCell`, `HomeStackCell`, `HomeDragState.cardRect`, `HomeDragLayer` (bóng: thêm `PlacedAppWidget` vào `takeIf`), dấu "−" trong `HomeGridPage` (thêm `PlacedAppWidget`); `HomeGridPage` truyền gap cho `HomeAppWidgetCell`; ảnh kéo `HomeAppWidgetDragPreview` vẽ trong khung thẻ khi có gap. Bo góc ở Home truyền `smallSide` = `widgetCardSmallSidePx`.
- [ ] **Step 5: Kiểm tay (Oppo):** (1) widget tự vẽ 2 × 2 / 4 × 2 không đổi so với trước (chụp so); (2) một widget app 2 × 2 (vd Google Search hoặc Đồng hồ) cạnh widget Đồng hồ tự vẽ 2 × 2: cùng cạnh, cùng bo; (3) widget app 4 × 2 cạnh Thời tiết 4 × 2; (4) widget app 4 × 3 hoặc 4 × 4 và 1 × 1 (nếu provider cho): không tràn, nội dung thu nhỏ đúng (B13); (5) tắt nhãn ứng dụng, đổi lưới 4 × 5 / 4 × 6: lặp (2)–(4); (6) kéo widget app: bóng và ảnh kéo bằng thẻ; dấu "−" ở góc thẻ.
- **Nhật ký Task 2 (2026-11-30):**
  - Step 1–3: VM không có Android SDK nên Gradle không chạy được; test chạy bằng `kotlinc` 2.1.0 trong container với `IntRect` / JUnit giả (cùng file test): RED (thiếu hàm) → GREEN 7/7. So hàm mới với hàm PW cũ trên 106 530 cỡ lưới (2 × 2, 4 × 2): 0 khác biệt. Chủ dự án chạy lại bằng Gradle: `.\gradlew :app:testDebugUnitTest --tests "*WidgetCardGeometryTest"`.
  - Ruling: bo góc dùng `LocalWidgetCardSide` (CompositionLocal, cạnh thẻ 2 × 2) thay vì truyền tham số tới từng chỗ gọi — `RendererWidgetCell` và widget con của ngăn xếp không biết lưới; `HomeGridPage` cấp cho mọi ô widget, `WidgetCardBox` cấp cho ảnh kéo — sai thì bo góc thẻ 4 × 4 to gấp đôi.
  - Ruling: `HomeStackCell` thêm tham số bắt buộc `gapYPx` (Today truyền 0, không dùng vì `cardFrame = false`).
  - Ruling: điều kiện `privacyHidden` (P3-7) chuyển lên đầu nhánh widget — tương đương vì chỉ đúng với widget app.
  - Step 5 (kiểm tay) chờ chủ dự án.

### Task 3: Quyền truy cập dữ liệu sử dụng trong `PermissionRequester`

**Files:** Sửa `core/permission/PermissionRequester.kt`, `AndroidManifest.xml`, `strings.xml` × 9.

**Interfaces:** Produces `PermissionKind.USAGE_ACCESS` (quyền `Manifest.permission.PACKAGE_USAGE_STATS`, khóa `"usage"`, `special = true`); `PermissionKind` thêm `val special: Boolean = false`. `PermissionRequester(activity, PermissionKind.USAGE_ACCESS).isGranted()` / `.request(onOpenSettings, onResult)` như các quyền khác.

- [ ] **Step 1:** Manifest: `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" tools:ignore="ProtectedPermissions" />`.
- [ ] **Step 2:** `isGranted()` cho `special`: `AppOpsManager.OPSTR_GET_USAGE_STATS` theo uid / package của app (`unsafeCheckOpNoThrow` từ API 29, `checkOpNoThrow` dưới đó); `MODE_ALLOWED` = có; `MODE_DEFAULT` thì theo `checkSelfPermission`. `isBlocked()` luôn false cho `special`.
- [ ] **Step 3:** `request` cho `special`: vẫn hộp của app (`blocked = false`, luật PA); "Cấp quyền" → `Settings.ACTION_USAGE_ACCESS_SETTINGS` kèm `Uri.fromParts("package", packageName, null)`, `ActivityNotFoundException` thì thử lại không kèm data; mở được → `onSystemUi()` + `onOpenSettings()`; `onResult(false)` khi hộp đóng (người gọi đọc lại ở `onResume`). Không gọi `launcher.launch`.
- [ ] **Step 4:** Chuỗi `perm_blocked_usage_title` (vi "Cần quyền truy cập dữ liệu sử dụng", en "Usage access needed"), `perm_blocked_usage_message` (vi "Để hiện thời gian bạn dùng máy hôm nay. Dữ liệu chỉ ở trên máy.", en "Shows how long you used your phone today. Data stays on this phone.") × 9.

### Task 4: Nguồn dữ liệu Screen Time

**Files:** Tạo `domain/screentime/ScreenTime.kt`, `data/screentime/ScreenTimeRepositoryImpl.kt`. Sửa `di/RepositoryModule.kt`.

**Interfaces (Produces):**
```kotlin
data class AppUsage(val key: ComponentKey, val label: String, val ms: Long)
data class ScreenTimeSnapshot(
    val totalMs: Long,
    val topGroups: List<Pair<CategoryGroup, Long>>, // ≤ 3, giảm dần, không tính app ẩn (R7)
    val hourly: List<LongArray>,                    // 24 phần tử; mỗi mảng cỡ 4: [hạng 1, hạng 2, hạng 3, khác] ms
    val topApps: List<AppUsage>,                     // ≤ 6, chỉ app có trong AppRepository.apps và không ẩn
    val updatedAtMillis: Long
)
interface ScreenTimeRepository {
    fun hasAccess(): Boolean
    suspend fun today(): ScreenTimeSnapshot?        // null = chưa có quyền; luồng IO
}
```
- [ ] **Step 1:** `ScreenTimeRepositoryImpl` (@Singleton, `@Binds` trong `RepositoryModule`): `hasAccess` cùng phép kiểm Task 3 Step 2 (tách hàm dùng chung `usageAccessGranted(context): Boolean` trong `core/permission/PermissionRequester.kt`). `today()` theo R5: đếm từng package, chia khoảng theo giờ (khoảng vắt qua ranh giới giờ thì cắt), bỏ package của launcher.
- [ ] **Step 2:** Ghép package → app: app đầu tiên của package trong `AppRepository.apps.first { it.isNotEmpty() }` (user chính); nhóm = `AppCategoryGrouper.groupOf(app.category, app.isSystem)`; package không có app khởi động: chỉ cộng tổng và "khác"; app ẩn (`LayoutRepository.hiddenApps` / bảng `hidden_apps`): như R7.
- [ ] **Step 3: Kiểm tay (Oppo):** bản debug log một dòng `ScreenTime total=<phút> apps=<n>` (không tên app) mỗi lần đọc; so tổng với Digital Wellbeing của máy, lệch ≤ 10 phút. (2) Mở một app qua 00:00 hoặc tắt màn hình 10 phút giữa lúc dùng: không có khoảng âm, thời gian tắt màn không được cộng. Xong thì gỡ dòng log.

### Task 5: Widget Screen Time 2 × 2 và 4 × 4 (Y3)

**Files:** Tạo `ui/widget/ScreenTimeWidgetHub.kt`, `ui/widget/ScreenTimeWidgetRenderer.kt`. Sửa `domain/model/WidgetKind.kt`, `ui/widget/WidgetRenderer.kt:63`,
`domain/layout/StackRelevance.kt:38`, `ui/home/compose/HomeWidgetCell.kt:169`, `HomeWidgetPicker.kt` (dòng 306, 409, 464, 808, 820, 834, 877),
`ui/home/HomeActivity.kt:1209`, `ui/home/HomeViewModel.kt:1057`, `colors.xml`, `strings.xml` × 9.

**Interfaces:**
- Consumes `ScreenTimeRepository` (Task 4), `PermissionKind.USAGE_ACCESS` (Task 3), `widgetCardFrame` 4 × 4 (Task 2).
- Produces `WidgetKind.SCREEN_TIME("screen_time", listOf(WidgetSize(2, 2), WidgetSize(4, 4)))`; `object ScreenTimeWidgetHub { fun acquire(context: Context); fun release(); val state: StateFlow<ScreenTimeWidgetHub.State>; fun refresh(force: Boolean = false) }` với `State` = `NoAccess` | `Loading` | `Ready(snapshot: ScreenTimeSnapshot, icons: Map<ComponentKey, Bitmap>)`; hub lấy repository và icon (`AppRepository.icon`) qua Hilt `@EntryPoint` như `FakeContactsModeReceiver.Access`.

- [ ] **Step 1:** `WidgetKind.SCREEN_TIME`; nhánh mới ở mọi `when` (`WidgetRenderer`, `StackRelevance` = độ liên quan thấp nhất như Pin, picker tiêu đề / mô tả / tên / mục nổi bật, `HomeActivity`, `HomeViewModel`). Bảng chọn của Today lọc `spanY == 2` (R4, dòng 306 và 464).
- [ ] **Step 2:** Hub: `acquire`/`release` đếm số widget đang hiện (như `BatteryWidgetHub`), đọc theo R9; `HomeWidgetCell` gọi `acquire`/`release` cho `SCREEN_TIME` cạnh chỗ Pin (dòng 169); `HomeActivity.onResume` gọi `ScreenTimeWidgetHub.refresh(force = true)`.
- [ ] **Step 3:** Renderer theo ảnh mẫu (R11), font Inter, chữ trắng, thời lượng dạng ngắn (vi "1g 2ph" / "53ph" / "24gi", en "1h 2m" / "53m" / "24s"):
  - **4 × 4 (ảnh mẫu, từ trên xuống):** (a) vòng tròn icon đồng hồ cát + tổng hôm nay cỡ lớn cạnh nó; (b) biểu đồ 24 cột theo giờ, mỗi cột xếp chồng 4 màu R6, chiều cao = phút trong giờ (trục 0–60 phút); 3 đường lưới ngang 0 / 30ph / 60ph có nhãn ở MÉP PHẢI; 4 vạch dọc nét đứt ở 00 / 06 / 12 / 18 giờ, nhãn "00 giờ"… dưới trục; (c) chú thích 3 cột: tên nhóm tô đúng màu hạng + thời gian dưới; (d) lớp phủ sáng hơn ở đáy thẻ, lưới 2 cột × 3 hàng, tối đa 6 app: icon bo tròn, tên (trắng), thời gian (trắng 60 %).
  - **2 × 2:** (a) + (b) thu gọn: tổng hôm nay, biểu đồ 24 cột không lưới chữ, nhãn trục 00 / 12 giờ; chú thích 1 dòng nhóm hạng 1 (tên màu + thời gian).
  - **NoAccess:** vòng tròn icon + "Thời gian sử dụng" + "Chạm để cho phép truy cập dữ liệu sử dụng".
  - Bảng chọn dùng `sample = true` → dữ liệu mẫu cố định (không đọc máy).
  - Kiểm hình trước: dựng xong renderer thì gửi ảnh chụp 2 × 2 và 4 × 4 (dữ liệu mẫu) cho chủ dự án duyệt rồi mới làm Step 4.
- [ ] **Step 4:** Bấm widget (`HomeActivity.onWidgetClick`, cả Home và Today): `!PermissionRequester(USAGE_ACCESS).isGranted()` → `request`; có quyền → R8.
- [ ] **Step 5:** Chuỗi × 9: `widget_screen_time_name` (vi "Thời gian sử dụng", en "Screen Time"), `wp_screen_time_title`, `wp_screen_time_desc` (vi "Thời gian dùng máy hôm nay theo giờ và nhóm ứng dụng."), `st_updated_at` ("Cập nhật %1$s"), `st_no_access` ("Chạm để cho phép truy cập dữ liệu sử dụng"), `st_dur_hm` (vi "%1$dg %2$dph", en "%1$dh %2$dm"), `st_dur_m` ("%1$dph" / "%1$dm"), `st_dur_s` ("%1$dgi" / "%1$ds"), `st_axis_hour` (vi "%1$02d giờ", en "%1$02d:00"), `widget_screen_time_description` (đọc cho TalkBack: "Thời gian sử dụng, %1$s"). Màu `st_rank_1..3`, `st_other` (R6).
- [ ] **Step 6: Kiểm tay (Oppo + Live 4):** (0) 4 × 4 đủ các phần (a)–(d) của Step 3, đúng thứ tự; (1) thêm 2 × 2 và 4 × 4 từ bảng chọn, trạng thái mời khi chưa có quyền; (2) chạm → hộp của app → Cài đặt → bật → Back: widget tự hiện số liệu; (3) Today: chỉ thêm được 2 × 2; (4) thu hồi quyền trong Cài đặt rồi về Home: trạng thái mời, không crash; (5) ẩn app dùng nhiều nhất: không còn trong danh sách / màu, tổng không đổi; (6) 4 × 4 cạnh widget app 4 × 4: cùng cỡ (Task 2).

### Task 6: Log chẩn đoán + lỗi giả lập cho danh sách app (Y4)

**Files:** Tạo `data/apps/AppListDiag.kt`, `app/src/debug/java/gambi/global/os26launcher/debug/AppListDiagReceiver.kt`. Sửa `data/apps/LauncherAppsDataSource.kt`
(`loadApps`, `isPackageInstalled`), `data/apps/AppRepositoryImpl.kt` (`loadBase`), `data/layout/LayoutRepositoryImpl.kt` (`layout`, `assemble`),
`data/layout/LayoutReconciler.kt` (`catchUp`), `app/src/debug/AndroidManifest.xml`.

**Interfaces:** Produces `object AppListDiag { const val TAG = "AppListDiag"; fun log(event: String); fun consumeFault(context: Context): Fault?; enum class Fault { THROW, EMPTY } }`; SharedPreferences `app_list_diag`, khóa `fault`.

- [ ] **Step 1:** Dòng log (Log.i, tag `AppListDiag`, mỗi dòng kèm `up=<SystemClock.elapsedRealtime() ms>` và `unlocked=<UserManager.isUserUnlocked>`):
  - `loadApps start profiles=<n>` / `loadApps done count=<n> ms=<n>` / `loadApps error <tên lớp lỗi>` (mọi loại lỗi, log rồi ném lại như cũ; chưa đổi hành vi);
  - `loadBase emit count=<n>` (`AppRepositoryImpl`);
  - `layout wait firstApps` / `layout got firstApps count=<n>` (`LayoutRepositoryImpl.layout`);
  - `assemble rows=<n> skipped=<n> pkgs=<≤5 package>` khi `skipped > 0` (hàng app / widget không có app sống);
  - `catchUp gone=<n> pkgs=<≤5>`; `isPackageInstalled false pkg=<p> reason=noUser|notFound|notInstalled`.
- [ ] **Step 2:** `loadApps` đầu hàm: `if (BuildConfig.DEBUG) AppListDiag.consumeFault(context)` → `THROW`: ném `IllegalStateException("AppListDiag fault")`; `EMPTY`: trả `emptyList()`. Dùng một lần rồi xóa khóa (R10).
- [ ] **Step 3:** `AppListDiagReceiver` (debug, cùng bảo vệ `exported="true"` + `android:permission="android.permission.DUMP"` như CP): action `gambi.global.os26launcher.AL_FAULT`, `--es mode throw|empty|off` ghi / xóa khóa `fault`.

### Task 7: Script `tools/debug/app-list-diag.ps1`

**Files:** Tạo `tools/debug/app-list-diag.ps1`; sửa `.gitignore` (thêm `tools/debug/out/`).

**Interfaces:** Consumes action `AL_FAULT` và tag `AppListDiag` (Task 6). Khung `<# .SYNOPSIS .DESCRIPTION .EXAMPLE #>` như `folder-blur.ps1`.

- [ ] **Step 1:** Tham số `-Scenario throw|empty|disable|suspend|reboot`, `-Package <pkg>` (cho disable / suspend), `-Count <n>` (reboot, mặc định 1), `-WaitSec <n>` (mặc định 15). Mỗi kịch bản: `adb logcat -c` → làm → chờ → `adb logcat -d -v threadtime -s AppListDiag:I LayoutRepository:* AppRepository:*` → lưu `tools/debug/out/app-list-diag-<scenario>-<yyyyMMdd-HHmmss>.txt` → in tóm tắt (số dòng `error`, `count=0`, `skipped`) + câu hỏi cho người kiểm ("Home có trống không?").
  - `throw` / `empty` (ca A / B): gửi `AL_FAULT`, `am force-stop`, `am start -a android.intent.action.MAIN -c android.intent.category.HOME`; sau đó (chỉ `empty`) `pm disable-user` rồi `pm enable` `-Package` để bắn sự kiện package, xem danh sách có về không; cuối cùng `AL_FAULT off`.
  - `disable` (ca C): `pm disable-user --user 0 <pkg>` → chờ → `pm enable <pkg>`.
  - `suspend` (ca C): `pm suspend <pkg>` → chờ → `pm unsuspend <pkg>`.
  - `reboot`: lặp `-Count` lần: `adb reboot`, `adb wait-for-device`, chờ `getprop sys.boot_completed` = 1, nhắc mở khóa ngay, chờ phím Enter, dump log.
- [ ] **Step 2: Chạy (Oppo, rồi Live 4):** chủ dự án chạy lần lượt `throw`, `empty`, `disable -Package com.google.android.calculator` (hoặc app vô hại khác), `suspend`, `reboot -Count 5`; gửi file `out/` cho Claude. Claude đọc, đối chiếu chẩn đoán A–D, đề xuất cách sửa (plan riêng hoặc Task bổ sung).

### Task 8: Docs (sau khi chủ dự án kiểm đạt)

- [ ] **Step 1:** Bài học vào `lessons/widgets.md` (luật thẻ, Screen Time), `lessons/permissions-and-device-testing.md` (quyền đặc biệt, script chẩn đoán), `lessons/icons-and-app-list.md` (kết quả chẩn đoán); `plans/README.md`, `BACKLOG.md`; `Figma-Draft.md` mục Onboarding (nút 0.5).
- [ ] **Step 2:** Soạn commit message cho từng Task; chủ dự án commit.
