# ST — Nút cuối Onboarding về Home, widget Screen Time, chẩn đoán mất danh sách app — Implementation Plan

> Làm theo `docs/AGENTS.md`. Làm trên `master` (chủ dự án 2026-11-30). Code từng Task, báo cáo, chờ xác nhận mới tick. Không viết test, trừ một test JVM
> cho hàm hình học thuần ở `core/ui` (ngoại lệ đã có của AGENTS.md, như `GridMetricsTest`). Lệnh cho PowerShell.

**Goal:** (1) Nút cuối Onboarding 0.5 về lưới Home như thiết kế gốc; (3) widget tự vẽ Screen Time 2 × 2 và 4 × 2; (4) đặt log chẩn đoán + script adb để xem hành vi khi danh
sách app rỗng / lỗi / thiếu, rồi mới quyết cách sửa.
**Architecture:** (1) `HomeEntry.open(context)` (có màn "Xin chào"). (3) `UsageStatsManager` → `ScreenTimeRepository` → `ScreenTimeWidgetHub` (như `BatteryWidgetHub`) → `ScreenTimeWidgetRenderer`
(Canvas, như các widget tự vẽ khác); quyền truy cập đặc biệt đi qua `PermissionRequester` (luật PA). (4) Log tag `AppListDiag` + lỗi giả lập chỉ ở
bản debug, bật bằng `adb shell am broadcast`; script `tools/debug/app-list-diag.ps1`.
**Tech Stack:** Kotlin, Compose, Hilt, Room, DataStore, `UsageStatsManager`, `AppOpsManager`, PowerShell + adb.
**Spec:** chủ dự án 2026-11-30 (chat): audit 11:25, trả lời 11:43 và 11:47; ảnh mẫu Screen Time 11:59; sửa Task 1 13:40, 13:54; bỏ phần cùng cỡ widget (Y2, anh dvha đang làm) 14:13.
**Trạng thái:** Xong 2026-11-30 (chủ dự án kiểm 15:54). Task 1 `bb26eee`, Task 3–5 `6223499`; bản Screen Time 4 × 4 → backlog B26.

## Yêu cầu (chủ dự án)

| # | Yêu cầu |
|---|---|
| Y1 | Nút cuối Onboarding: "Vào Cài đặt" → "Về màn hình chính", về lưới Home như thiết kế ban đầu (anh lead), CÓ màn "Xin chào" (lần đầu mở app; sửa 13:40). Phụ đề 0.5 giữ nguyên. Back ở lưới Home đã bị chặn: đúng, không sửa |
| Y3 | Widget tự vẽ Screen Time kiểu iOS, cỡ 2 × 2 và 4 × 2 (= nửa trên ảnh mẫu 4 × 4 chủ dự án gửi 2026-11-30 11:59). Bản 4 × 4 có lưới 6 app làm sau, khi phần widget của anh dvha vào `master` (chủ dự án 14:24, 14:34; backlog B26) |
| Y4 | Mất danh sách app sau khi máy khởi động lại (máy sếp, chưa tái hiện): chỉ đặt log + viết script test để xem hành vi qua các chẩn đoán A–D của audit, chưa sửa |

## Ruling (Claude tự quyết)

| # | Ruling | Vì sao | Sai thì tốn |
|---|---|---|---|
| R5 | Screen Time đếm thời gian app ở tiền cảnh trong ngày (00:00 giờ máy → bây giờ) từ `queryEvents`: `ACTIVITY_RESUMED` mở, `ACTIVITY_PAUSED`/`STOPPED`, `SCREEN_NON_INTERACTIVE`, `DEVICE_SHUTDOWN` đóng; app đang mở lúc 00:00 tính từ 00:00 (đọc sự kiện từ 00:00 − 6 giờ rồi cắt); đang mở lúc đọc thì đóng ở `now`. Không đếm chính launcher | Gần với Digital Wellbeing; `queryUsageStats` theo ngày gộp sai khung | Đổi nguồn |
| R6 | Màu theo hạng nhóm (như iOS: 3 nhóm dùng nhiều nhất có màu, còn lại xám): hạng 1 xanh dương `#0A84FF`, hạng 2 xanh ngọc `#30B0C7`, hạng 3 cam `#FF9F0A`, khác xám `#8E8E93`. Nhóm = `AppCategoryGrouper.groupOf`, nhãn = chuỗi nhóm của Thư viện (`library_page_group_*`) | Dùng lại phân nhóm có sẵn | Đổi bảng màu |
| R7 | App ẩn (`hidden_apps`): cộng vào tổng và vào phần xám, không bao giờ hiện tên / icon / màu nhóm | Luật "app ẩn không lộ dấu vết ở màn nào khác" (2026-11-20) | — |
| R8 | Bấm widget khi chưa có quyền → `PermissionRequester(USAGE_ACCESS)`; có quyền → mở Digital Wellbeing nếu `getLaunchIntentForPackage("com.google.android.apps.wellbeing")` có, không thì không làm gì | Android không có intent chung cho màn thời gian sử dụng; gói ColorOS chưa rõ nên không đoán | Thêm gói khi biết |
| R9 | Hub đọc lại tối đa 1 lần / 60 giây khi có widget hiện, và khi Activity resume (vừa cấp quyền về) | `queryEvents` cả ngày tốn vài chục ms | Đổi nhịp |
| R11 | Theo ảnh mẫu nhưng nền vẫn là thẻ kính + chữ trắng như mọi widget tự vẽ (ảnh là nền trắng mặc định của iOS); phần danh sách app là một lớp phủ sáng hơn trong thẻ (như vùng xám nhạt của ảnh). Vòng tròn chữ cái tên người dùng ở ảnh → vòng tròn icon đồng hồ cát (app không có tên người dùng) | Luật "widget nền thẻ kính như các widget khác" (2026-11-18) | Đổi nền sang trắng |
| R10 | Lỗi giả lập chỉ bật ở `BuildConfig.DEBUG`, dùng một lần rồi tự xóa; mã release không đọc | Không lọt vào bản phát hành | — |

## Vùng file

**Tạo:** `domain/screentime/ScreenTime.kt`,
`data/screentime/ScreenTimeRepositoryImpl.kt`, `ui/widget/ScreenTimeWidgetHub.kt`, `ui/widget/ScreenTimeWidgetRenderer.kt`,
`data/apps/AppListDiag.kt`, `app/src/debug/.../debug/AppListDiagReceiver.kt`, `tools/debug/app-list-diag.ps1`.
**Sửa:** `ui/home/HomeEntry.kt` (KDoc), `ui/onboarding/OnboardingActivity.kt`, `OnboardingStep.kt`, `ui/home/compose/HomeWidgetCell.kt`,
`HomeWidgetPicker.kt`, `domain/model/WidgetKind.kt`,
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

1. Thu hồi quyền truy cập dữ liệu sử dụng khi widget đang hiện: widget chuyển sang trạng thái mời, không crash (Task 5 kiểm tay 4).
2. App mở xuyên nửa đêm, tắt màn hình giữa lúc dùng: không có khoảng âm, không đếm lúc màn tắt (Task 4 kiểm tay 2).
3. App ẩn đứng đầu thời gian dùng: không hiện trong danh sách app hay màu nhóm của Screen Time (Task 5 kiểm tay 5).

---

### Task 1: Nút cuối Onboarding về Home (Y1) ✅ (chủ dự án kiểm 2026-11-30 14:02)

**Files:** Sửa `ui/home/HomeEntry.kt`, `ui/onboarding/OnboardingActivity.kt` (sự kiện `Close`, dòng ~113–121), `ui/onboarding/OnboardingStep.kt:23`, `strings.xml` × 9.

**Interfaces:** Consumes `HomeEntry.open(context: Context)` (có sẵn, Hero Card dùng; chỉ sửa KDoc).

- [x] **Step 1:** KDoc `HomeEntry` nhắc thêm nút cuối Onboarding.
- [x] **Step 2:** `OnboardingActivity` `Close` → `HomeEntry.open(this)` rồi `finish()` (có màn "Xin chào"); sửa comment WI thành ST (chủ dự án 2026-11-30, quay lại thiết kế gốc OB).
- [x] **Step 2b (lỗi chủ dự án báo 13:46):** Home mở từ nút cuối nằm trên nền tối tới sau khi viết xong "hello" (ảnh nền hiện cùng hộp "Đặt làm mặc định"). Nguyên nhân: đường icon app không qua `SettingsActivity.onResume` nên không làm nóng Home (HW). Sửa: `OnboardingActivity` inject `HomeWarmup`, gọi `warmAfterNextFrame(this)` khi bước thành `DONE`.
- [x] **Step 3:** `OnboardingStep.DONE` dùng chuỗi mới `onboarding_go_home` (vi "Về màn hình chính", en "Go to Home Screen", 7 ngôn ngữ còn lại dịch); xóa `onboarding_go_settings` khỏi 9 file. `onboarding_done_subtitle` giữ nguyên.
- [x] **Step 4: Kiểm tay (Live 4):** xóa dữ liệu app → mở từ icon → Onboarding 0.1 → 0.5 (bỏ qua bước đặt mặc định) → "Về màn hình chính" → màn "Xin chào" rồi lưới Home; Back ở lưới bị chặn (đúng, không về Cài đặt). Lặp lại, đặt mặc định ở 0.4 → 0.5 → nút → Home của máy.

### Task 3: Quyền truy cập dữ liệu sử dụng trong `PermissionRequester` ✅ (build 14:24, kiểm cùng Task 5)

**Files:** Sửa `core/permission/PermissionRequester.kt`, `AndroidManifest.xml`, `strings.xml` × 9.

**Interfaces:** Produces `PermissionKind.USAGE_ACCESS` (quyền `Manifest.permission.PACKAGE_USAGE_STATS`, khóa `"usage"`, `special = true`); `PermissionKind` thêm `val special: Boolean = false`. `PermissionRequester(activity, PermissionKind.USAGE_ACCESS).isGranted()` / `.request(onOpenSettings, onResult)` như các quyền khác.

- [x] **Step 1:** Manifest: `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" tools:ignore="ProtectedPermissions" />`.
- [x] **Step 2:** `isGranted()` cho `special`: `AppOpsManager.OPSTR_GET_USAGE_STATS` theo uid / package của app (`unsafeCheckOpNoThrow` từ API 29, `checkOpNoThrow` dưới đó); `MODE_ALLOWED` = có; `MODE_DEFAULT` thì theo `checkSelfPermission`. `isBlocked()` luôn false cho `special`.
- [x] **Step 3:** `request` cho `special`: vẫn hộp của app (`blocked = false`, luật PA); "Cấp quyền" → `Settings.ACTION_USAGE_ACCESS_SETTINGS` kèm `Uri.fromParts("package", packageName, null)`, `ActivityNotFoundException` thì thử lại không kèm data; mở được → `onSystemUi()` + `onOpenSettings()`; `onResult(false)` khi hộp đóng (người gọi đọc lại ở `onResume`). Không gọi `launcher.launch`.
- [x] **Step 4:** Chuỗi `perm_blocked_usage_title` (vi "Cần quyền truy cập dữ liệu sử dụng", en "Usage access needed"), `perm_blocked_usage_message` (vi "Để hiện thời gian bạn dùng máy hôm nay. Dữ liệu chỉ ở trên máy.", en "Shows how long you used your phone today. Data stays on this phone.") × 9.
- **Nhật ký Task 3 (2026-11-30):** code xong, chưa build (VM không có Android SDK). Chưa có chỗ gọi nên kiểm tay cùng Task 5 (bấm widget Screen Time). `PermissionKind` đã có thêm `PHOTOS` + `partial` (anh dvha) trước khi làm; `special` thêm sau `partial`. Ruling: lớp vẫn đăng ký launcher `RequestMultiplePermissions` cho quyền đặc biệt nhưng không bao giờ `launch` — giữ một đường dựng chung, chi phí không đáng kể.

### Task 4: Nguồn dữ liệu Screen Time ✅ (chủ dự án kiểm 2026-11-30 15:09)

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
- [x] **Step 1:** `ScreenTimeRepositoryImpl` (@Singleton, `@Binds` trong `RepositoryModule`): `hasAccess` cùng phép kiểm Task 3 Step 2 (tách hàm dùng chung `usageAccessGranted(context): Boolean` trong `core/permission/PermissionRequester.kt`). `today()` theo R5: đếm từng package, chia khoảng theo giờ (khoảng vắt qua ranh giới giờ thì cắt), bỏ package của launcher.
- [x] **Step 2:** Ghép package → app: app đầu tiên của package trong `AppRepository.apps.first { it.isNotEmpty() }` (user chính); nhóm = `AppCategoryGrouper.groupOf(app.category, app.isSystem)`; package không có app khởi động: chỉ cộng tổng và "khác"; app ẩn (`LayoutRepository.hiddenApps` / bảng `hidden_apps`): như R7.
- [x] **Step 3: Kiểm tay (Oppo):** bản debug log một dòng `ScreenTime total=<phút> apps=<n>` (không tên app) mỗi lần đọc; so tổng với Digital Wellbeing của máy, lệch ≤ 10 phút. (2) Mở một app qua 00:00 hoặc tắt màn hình 10 phút giữa lúc dùng: không có khoảng âm, thời gian tắt màn không được cộng. Xong thì gỡ dòng log.
- **Nhật ký Task 4 (2026-11-30):** code xong, chưa build. Tách phần cộng thời gian thành hàm thuần `data/screentime/ScreenTimeAggregator.perAppHourly` (theo dõi theo lớp activity, tắt màn / tắt máy đóng hết, cắt trước 00:00, chia giờ); kiểm cục bộ bằng `kotlinc` 11 ca (đơn giản, qua nửa đêm, tắt màn, chuyển activity cùng app, chia giờ, còn mở lúc đọc, bỏ launcher, pause mồ côi, sự kiện toàn hôm qua, tắt máy, giờ 23): 11/11 PASS. Không đưa test vào repo (luật không test).
  - Ruling: tổng chỉ tính package có biểu tượng khởi động của user chính (kể cả app ẩn), không tính SystemUI / launcher khác / dịch vụ nền — plan ghi "package không có app khởi động: cộng tổng" sẽ đếm cả thời gian ở launcher của hãng; sai thì tổng thấp hơn Digital Wellbeing.
  - Ruling: giờ chia theo khoảng 60 phút tính từ 00:00 (ngày đổi giờ mùa hè dồn vào ô 23); VN không đổi giờ.
  - Kiểm tay Step 3 làm cùng Task 5 (cần widget để có chỗ gọi).

### Task 5: Widget Screen Time 2 × 2 và 4 × 2 (Y3) ✅ (chủ dự án kiểm 2026-11-30 15:09)

**Files:** Tạo `ui/widget/ScreenTimeWidgetHub.kt`, `ui/widget/ScreenTimeWidgetRenderer.kt`. Sửa `domain/model/WidgetKind.kt`, `ui/widget/WidgetRenderer.kt`,
`domain/layout/StackRelevance.kt`, `ui/home/compose/HomeWidgetCell.kt`, `HomeWidgetPicker.kt`, `ui/home/HomeActivity.kt`, `ui/home/HomeViewModel.kt`,
`LauncherApp.kt`, `colors.xml`, `strings.xml` × 9.

**Interfaces:**
- Consumes `ScreenTimeRepository` (Task 4), `PermissionKind.USAGE_ACCESS` (Task 3).
- Produces `WidgetKind.SCREEN_TIME("screen_time", listOf(WidgetSize(2, 2), WidgetSize(4, 2)))`; `internal object ScreenTimeWidgetHub { fun init(repository, scope); fun acquire(); fun release(); fun refreshIfStale(); fun refresh(force: Boolean = true); val state: State; val version }`, `State` = `NoAccess` | `Loading` | `Ready(snapshot)`.

- [x] **Step 1:** `WidgetKind.SCREEN_TIME`; nhánh mới ở mọi `when` (`WidgetRenderers.create`, `StackRelevance` = `BASE_LOW`, picker tiêu đề / mô tả / tên, mục nổi bật 4 × 2 sau "App gần đây", `HomeActivity`, `HomeViewModel`).
- [x] **Step 2:** Hub nối ở `LauncherApp` (như `PhotoWidgetHub`); `HomeWidgetCell` gọi `acquire`/`release` cạnh chỗ Pin; renderer gọi `refreshIfStale` mỗi `prepare` (R9); `HomeActivity.onResume` gọi `refresh(force = true)`.
- [x] **Step 3:** Renderer (R11: thẻ kính, chữ trắng, font SF Pro Display của widget; thời lượng "1g 2ph" / "53ph" / "24gi", en "1h 2m" / "53m" / "24s"):
  - **4 × 2 (nửa trên ảnh mẫu):** (a) vòng tròn đồng hồ cát + tổng hôm nay; (b) biểu đồ 24 cột xếp chồng 4 màu R6, cao theo phút trong giờ (0–60), 3 đường lưới 0 / 30ph / 60ph nhãn mép phải, vạch dọc nét đứt 00 / 06 / 12 / 18 giờ nhãn dưới; (c) chú thích 3 cột: tên nhóm tô màu + thời gian dưới.
  - **2 × 2:** (a) + biểu đồ không lưới chữ (một đường đáy), nhãn 00 / 12 giờ; dòng cuối nhóm hạng 1 (tên màu + thời gian).
  - **NoAccess:** vòng tròn + "Thời gian sử dụng" + "Chạm để cho phép truy cập dữ liệu sử dụng"; **Loading:** vòng tròn + "–".
  - Bảng chọn `sample = true`: số mẫu cố định theo ảnh (1g 2ph; Mạng xã hội 53ph, Tiện ích 2ph, Năng suất 1ph). Chủ dự án duyệt hình qua bảng chọn sau khi build.
- [x] **Step 4:** Bấm widget (Home và Today): chưa có quyền → `usagePermission.request()`; có quyền → R8 (Digital Wellbeing của Google nếu có).
- [x] **Step 5:** Chuỗi × 9: `widget_screen_time_name`, `wp_screen_time_small/wide_title`, `wp_screen_time_small/wide_desc`, `widget_screen_time_description`, `st_no_access`, `st_dur_hm` / `st_dur_m` / `st_dur_s`, `st_axis_hour`; nhãn nhóm dùng `library_page_group_*`. Màu `st_rank_1..3`, `st_other`, `st_grid`, `st_icon_bg`.
- [x] **Step 6: Kiểm tay (Oppo + Live 4):** (0) xem trước 2 × 2 và 4 × 2 trong bảng chọn đúng bố cục Step 3; (1) thêm cả hai cỡ lên Home (và Today), chưa có quyền thì trạng thái mời; (2) chạm → hộp của app → "Cấp quyền" → màn "Truy cập dữ liệu sử dụng" → bật → Back: widget tự hiện số liệu; (3) so tổng với Digital Wellbeing (Task 4 Step 3); (4) thu hồi quyền rồi về Home: trạng thái mời, không crash; (5) ẩn app dùng nhiều nhất: tổng không đổi, nhóm của nó không còn tính cho app đó; (6) để qua 1–2 phút: số tự cập nhật.
- **Nhật ký Task 5 (2026-11-30):** code xong, chưa build. Ruling: hub không giữ `StateFlow` mà giữ `state` + `version` như `BatteryWidgetHub` (renderer đọc khi `prepare`, ô vẽ lại theo `WidgetTicker.tickNow`). Ruling: bỏ lọc cỡ của bảng chọn Today (R4 cũ) vì không còn 4 × 4.
  - Kiểm vòng 1 (chủ dự án 14:57): (4) tổng lệch Digital Wellbeing ~45 phút (2 giờ so với 1 giờ 15) → thêm log debug `ScreenTimeDiag` (so từng package với `queryAndAggregateUsageStats`: `totalTimeInForeground` / `totalTimeVisible`, đếm loại sự kiện), chờ log. (6) ẩn app mà biểu đồ ~1 phút sau mới đổi (chờ nhịp R9) → sửa: `ScreenTimeRepository.invalidations` (danh sách app ẩn đổi) làm hub đọc lại ngay; lệnh đọc ép trong lúc đang đọc thì đọc lại thêm một lần. Còn lại đạt.
  - Kiểm vòng 2 (chủ dự án 15:07): tổng còn lệch Digital Wellbeing 2 phút. Lệch 45 phút trước đó trùng với hàng của chính launcher (~40+ phút) mà Digital Wellbeing từng đếm, nay không còn hiện (suy luận: Digital Wellbeing bỏ app Home mặc định khỏi thời gian dùng). Ruling: giữ việc bỏ chính launcher khỏi tổng — người dùng thật luôn đặt launcher này làm mặc định; khi chưa đặt mặc định, Digital Wellbeing có thể đếm cả launcher nên tổng widget thấp hơn.
  - Chốt (15:09): gỡ log debug (`ScreenTime total=…` của Task 4, `ScreenTimeDiag` của vòng 1); giữ `Log.w` khi `queryEvents` lỗi.

### Task 6: Log chẩn đoán + lỗi giả lập cho danh sách app (Y4)

**Files:** Tạo `data/apps/AppListDiag.kt`, `app/src/debug/java/gambi/global/os26launcher/debug/AppListDiagReceiver.kt`. Sửa `data/apps/LauncherAppsDataSource.kt`
(`loadApps`, `isPackageInstalled`), `data/apps/AppRepositoryImpl.kt` (`loadBase`), `data/layout/LayoutRepositoryImpl.kt` (`layout`, `assemble`),
`data/layout/LayoutReconciler.kt` (`catchUp`), `app/src/debug/AndroidManifest.xml`.

**Interfaces:** Produces `object AppListDiag { const val TAG = "AppListDiag"; fun log(event: String); fun consumeFault(context: Context): Fault?; enum class Fault { THROW, EMPTY } }`; SharedPreferences `app_list_diag`, khóa `fault`.

- [x] **Step 1:** Dòng log (Log.i, tag `AppListDiag`, mỗi dòng kèm `up=<SystemClock.elapsedRealtime() ms>` và `unlocked=<UserManager.isUserUnlocked>`):
  - `loadApps start profiles=<n>` / `loadApps done count=<n> ms=<n>` / `loadApps error <tên lớp lỗi>` (mọi loại lỗi, log rồi ném lại như cũ; chưa đổi hành vi);
  - `loadBase emit count=<n>` (`AppRepositoryImpl`);
  - `layout wait firstApps` / `layout got firstApps count=<n>` (`LayoutRepositoryImpl.layout`);
  - `assemble rows=<n> skipped=<n> pkgs=<≤5 package>` khi `skipped > 0` (hàng app / widget không có app sống);
  - `catchUp gone=<n> pkgs=<≤5>`; `isPackageInstalled false pkg=<p> reason=noUser|notFound|notInstalled`.
- [x] **Step 2:** `loadApps` đầu hàm: `if (BuildConfig.DEBUG) AppListDiag.consumeFault(context)` → `THROW`: ném `IllegalStateException("AppListDiag fault")`; `EMPTY`: trả `emptyList()`. Dùng một lần rồi xóa khóa (R10).
- [x] **Step 3:** `AppListDiagReceiver` (debug, cùng bảo vệ `exported="true"` + `android:permission="android.permission.DUMP"` như CP): action `gambi.global.os26launcher.AL_FAULT`, `--es mode throw|empty|off` ghi / xóa khóa `fault`.

- **Nhật ký Task 6 (2026-11-30):** code xong, chưa build. Thêm so với Step 1 (chủ dự án: "đặt log kỹ"): `process start` (pid, `LauncherApp.onCreate`), số activity mỗi hồ sơ, `packageEvent` / `reloadTrigger`, `apps flow start` / `apps flow end cause=` (luồng danh sách app chết = ca A), `layout … failed retry=`, `remove rows` (xóa hàng do gỡ thật), `seed: DB empty` (bố cục bị dựng lại = dữ liệu Home mất thật), `assemble` mỗi lần đổi (bỏ dòng trùng): số app, số hàng, `missing` + package, số ô hiện trên Home / dock. Log ở mọi bản (Log.i, chỉ số lượng + tên package); lỗi giả lập chỉ bản debug.

### Task 7: Script `tools/debug/app-list-diag.ps1`

**Files:** Tạo `tools/debug/app-list-diag.ps1`; sửa `.gitignore` (thêm `tools/debug/out/`).

**Interfaces:** Consumes action `AL_FAULT` và tag `AppListDiag` (Task 6). Khung `<# .SYNOPSIS .DESCRIPTION .EXAMPLE #>` như `folder-blur.ps1`.

- [x] **Step 1:** Tham số `-Scenario throw|empty|disable|suspend|reboot`, `-Package <pkg>` (cho disable / suspend), `-Count <n>` (reboot, mặc định 1), `-WaitSec <n>` (mặc định 15). Mỗi kịch bản: `adb logcat -c` → làm → chờ → `adb logcat -d -v threadtime -s AppListDiag:I LayoutRepository:* AppRepository:*` → lưu `tools/debug/out/app-list-diag-<scenario>-<yyyyMMdd-HHmmss>.txt` → in tóm tắt (số dòng `error`, `count=0`, `skipped`) + câu hỏi cho người kiểm ("Home có trống không?").
  - `throw` / `empty` (ca A / B): gửi `AL_FAULT`, `am force-stop`, `am start -a android.intent.action.MAIN -c android.intent.category.HOME`; sau đó (chỉ `empty`) `pm disable-user` rồi `pm enable` `-Package` để bắn sự kiện package, xem danh sách có về không; cuối cùng `AL_FAULT off`.
  - `disable` (ca C): `pm disable-user --user 0 <pkg>` → chờ → `pm enable <pkg>`.
  - `suspend` (ca C): `pm suspend <pkg>` → chờ → `pm unsuspend <pkg>`.
  - `reboot`: lặp `-Count` lần: `adb reboot`, `adb wait-for-device`, chờ `getprop sys.boot_completed` = 1, nhắc mở khóa ngay, chờ phím Enter, dump log.
- [x] **Step 2: Chạy (Live 4; Oppo chưa chạy):** chủ dự án chạy lần lượt `throw`, `empty`, `disable -Package com.google.android.calculator` (hoặc app vô hại khác), `suspend`, `reboot -Count 5`; gửi file `out/` cho Claude. Claude đọc, đối chiếu chẩn đoán A–D, đề xuất cách sửa (plan riêng hoặc Task bổ sung).
- **Nhật ký Task 7 (2026-11-30):** chủ dự án muốn chạy một lượt thu dữ liệu: thêm `-Scenario all` (baseline → disable → suspend → empty → throw → reboot), mỗi bước lưu log + hỏi người kiểm nhìn màn hình, ghi vào `summary.md`; hỏi chọn app thử nếu thiếu `-Package`; `finally` tắt lỗi giả lập, bật lại / bỏ tạm khóa app thử. Không kiểm được cú pháp bằng PowerShell trên VM: chủ dự án chạy kiểm cú pháp trước (lệnh trong báo cáo).

- **Kết quả chạy (chủ dự án 2026-11-30, Live 4 API 30, launcher mặc định; `out/app-list-diag-20261130-153047`, `…-154050`):**
  - baseline: 82 app, 91 hàng, `missing=0`, Home 53 + dock 4.
  - C: `disable` → `missing=1`, ô giữ chỗ, bật lại về đúng ô; `suspend` → app vẫn trong danh sách, icon không đổi. Đúng thiết kế.
  - B: `empty` → Home / Thư viện trống, kẹt `layout wait firstApps` tới sự kiện package rồi hồi. **Tái hiện.**
  - A: `throw` → `apps flow end cause=IllegalStateException` + `AppScope: uncaught`; sự kiện package không nạp lại; chỉ hồi sau force-stop. **Tái hiện, khớp triệu chứng "mất hết".**
  - D: không ca nào có `gone > 0` / `remove rows` / `seed: DB empty`.
  - reboot × 3 (lượt 2, log ghi liên tục): tiến trình chạy ~28 s sau khi máy bật, đã mở khóa, `loadApps` 222–487 ms, đủ 82 app, không lỗi. Không bắt được lỗi thật trên Live 4.
  - Script sửa trong lúc chạy: lỗi cú pháp PowerShell 5.1 (`$x = try {…}` → `$(try {…})`; `"$Package:"` → `"${Package}:"`); log reboot rỗng ở lượt 1 vì bộ đệm logcat nhỏ bị đẩy mất lúc khởi động → ghi logcat liên tục từ lúc có adb; `cmd role get-role-holders` không có trên Android 11 → `cmd package resolve-activity … HOME`.

### Task 6b: Sửa ca A và B (chủ dự án duyệt 2026-11-30 15:47) ✅ (kiểm 15:54: tự hồi sau ~0,5 s)

**Files:** Sửa `data/apps/AppRepositoryImpl.kt`, `tools/debug/app-list-diag.ps1` (câu hỏi ca throw / empty).

- [x] **Step 1 (A):** luồng `loaded` thêm `retryWhen`: lỗi khác `CancellationException` / `Error` thì chạy lại cả luồng (đăng ký lại callback, nạp lại) sau 0,5 / 1 / 2 / 4 / 5 s…, log `apps flow retry #n`.
- [x] **Step 2 (B):** `loadNonEmpty()`: danh sách rỗng thì đọc lại với cùng độ trễ, tối đa 8 lần (~30 s), log `loadApps empty, retry #n`; hết lượt vẫn rỗng thì phát rỗng như cũ.
- [x] **Step 3: Kiểm (Live 4):** `.\tools\debug\app-list-diag.ps1 -Scenario throw -Package <app thử>` và `-Scenario empty`: Home / Thư viện tự hiện đủ trong vài giây, không cần force-stop; log có `apps flow retry #1` / `loadApps empty, retry #1` rồi `loadBase emit count=82`.

### Task 8: Docs (sau khi chủ dự án kiểm đạt) ✅

- [x] **Step 1:** Bài học vào `lessons/widgets.md` (Screen Time), `lessons/permissions-and-device-testing.md` (quyền đặc biệt, script chẩn đoán, PowerShell 5.1), `lessons/icons-and-app-list.md` (kết quả chẩn đoán + cách đọc log); `config-schema.md` (`app_list_diag`, `photos`); `plans/README.md`, `BACKLOG.md` (B27); `Figma-Draft.md` đã sửa ở Task 1.
- [x] **Step 2:** Soạn commit message cho từng Task; chủ dự án commit.
