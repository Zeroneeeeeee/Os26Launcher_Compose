# Sơ đồ config: lựa chọn của người dùng nằm ở đâu

Trạng thái: **đang dùng** — tạo 2026-11-17 ở plan [CF](../plans/CF-config-refactor.md). Cột "Ai đọc hôm nay" đối chiếu code lúc chốt CF (2026-11-17, sau commit `06df467`): "—" = chưa nơi nào ngoài `domain/config`, `data/config` đọc trường đó.

File này là **nguồn chân lý** cho mọi lựa chọn người dùng của launcher: trường nào, lưu ở kho nào, khóa gì, kiểu gì, mặc định gì, màn nào sửa, theme có ghi không. **Thêm, đổi, bỏ một khóa phải sửa file này trong cùng commit.**

Bố cục màn hình chính (trang, ô, thư mục, widget) không phải config: xem [room-schema.md](room-schema.md). Bảng Room `app_overrides` (tùy chỉnh theo từng app) có ở cả hai file: ở đây chỉ liệt kê, chi tiết cột và quy tắc ở `room-schema.md` mục 4.

## 1. Quy tắc

- **Đặt khóa:** chữ thường, gạch dưới, tiền tố theo nhóm: `appearance_`, `general_`, `home_`, `search_`, `motion_`, `apps_`, `weather_`. Khóa có trước CF (`icon_style`, `grid_preset`, `show_labels`, `glass_*`, `home_toggle_*`, `first_run_done`, …) **giữ nguyên tên**: đổi tên khóa = mất lựa chọn của người dùng.
- **Mặc định:** khóa vắng = giá trị mặc định ở bảng. Mặc định của trường mới phải bằng **hành vi hiện tại** của app (thêm khóa không được đổi gì trên màn hình).
- **Ghi:** mỗi nhóm có một repository với `config: Flow<X>` và `update { }`. Một lần `update` = một `DataStore.edit`, chỉ ghi khóa có giá trị đổi (nhờ vậy khóa chưa từng chỉnh vẫn vắng).
- **Đọc:** enum lạ hoặc null → mặc định, không crash; số ngoài khoảng → kẹp vào khoảng.
- **Trường chưa có tính năng:** vẫn khai đủ ở đây và trong model; cột "Ai đọc hôm nay" ghi "—". Tính năng làm sau tự nối, không đổi khóa.
- **Theme:** TR (2026-11-26): preset theme và màn 1.1 đã bỏ (mục 6), không còn đường áp theme. Cột "Theme" chỉ còn ghi lại preset CŨ có ghi đè trường đó hay không; trường chỉ theme ghi (như `surfaceTone`) giờ chỉ còn giá trị mặc định.

## 2. Bản đồ kho

| Kho | Vị trí trên máy | Nội dung | Sao lưu (Auto Backup) |
|---|---|---|---|
| DataStore `launcher_settings` | `files/datastore/launcher_settings.preferences_pb` | Mọi cài đặt dạng giá trị (mục 3) | Có |
| DataStore `control_center` | `files/datastore/control_center.preferences_pb` | Trung tâm điều khiển (mục 4) | Có |
| DataStore `today_widgets` | `files/datastore/today_widgets.preferences_pb` | Danh sách widget của Today View (mục 4b, TV-3) | Có |
| DataStore `clock_cities` | `files/datastore/clock_cities.preferences_pb` | CK (2026-12-02): thành phố của từng widget Đồng hồ "Thành phố" / "Giờ quốc tế" (mục 4c) | Có |
| SharedPreferences `permission_denials` | `shared_prefs/permission_denials.xml` | PM (2026-11-26): cờ Boolean `location`, `contacts`, `notifications` (PG 2026-11-27, API 33+), `photos` = người dùng đã từ chối rõ ràng quyền đó (quyền đặc biệt `usage` của ST không bao giờ ghi) (để biết khi nào Android không hỏi nữa và hiện hộp "Cấp quyền"). Đọc đồng bộ lúc bấm nên không dùng DataStore. Cấp quyền thì xóa cờ. Chỉ `core/permission/PermissionRequester` đọc/ghi | Có |
| Room `launcher.db`, bảng `app_overrides` | `databases/launcher.db` | Tùy chỉnh theo app: ẩn, tên, icon (mục 5) | Có |
| File `backdrop_image` | `files/backdrop_image` | Ảnh nền người dùng chọn (dùng khi `appearance_wallpaper_kind` = PHOTO, hoặc AUTO và file có) | Có |
| File `control_center_background.jpg` | `files/` | Ảnh nền riêng của Trung tâm điều khiển | Có |
| File `weather_places.json` | `noBackupFilesDir/` | Địa điểm theo dõi (tối đa 3), chế độ vị trí Tự động/Thủ công, địa điểm của từng widget | Không (tọa độ là dữ liệu cá nhân) |
| ~~File `photo_widgets.json` + ảnh~~ | `noBackupFilesDir/` | **Bỏ ở UF U3 (2026-12-03):** ảnh riêng của từng widget Ảnh (màn chọn + cắt G3b). Widget Ảnh lấy ảnh ngẫu nhiên từ thư viện, không lưu gì; `PhotoWidgetHub` xóa thư mục `photo_widgets/` + file này còn sót lúc khởi động | — |
| Hệ thống | `AppCompatDelegate.setApplicationLocales` (API 33+: `LocaleManager` của hệ thống; API < 33: file riêng của AppCompat nhờ `AppLocalesMetadataHolderService` `autoStoreLocales`) | Ngôn ngữ app (màn 1.3, chip Onboarding 0.1; LG). Danh sách rỗng = Theo hệ thống | Do hệ thống |
| SharedPreferences `app_list_diag` (khóa `fault`) | `shared_prefs/app_list_diag.xml` | ST Task 6 (2026-11-30): CHỈ BẢN DEBUG — lỗi giả lập `throw` / `empty` cho lần nạp danh sách app kế tiếp (ghi bởi `debug/AppListDiagReceiver`, đọc và xóa bởi `data/apps/AppListDiag.consumeFault`). Bản release không đọc | Có |
| SharedPreferences `app_locale` (khóa `tag`) | `shared_prefs/app_locale.xml` | **Bản sao** tag ngôn ngữ đã chọn (LG Task 4), vắng = Theo hệ thống. Chỉ đọc ở API < 33 để bọc context không phải Activity (`core/locale/AppLocaleContext`); ghi đồng bộ ở `AppLanguages.apply` trước `setApplicationLocales`. Không phải nguồn chân lý: màn 1.3 đọc `AppCompatDelegate.getApplicationLocales()` | Có |

**Không phải config** (xóa đi không mất lựa chọn nào): `weather.json` (cache thời tiết), `search_recent_apps.txt` (lịch sử tìm kiếm), cache icon và cache nhãn app.

## 3. DataStore `launcher_settings`

Khóa **đậm** là khóa mới từ CF. Màn theo số màn Figma v3 (`Figma-Draft.md` mục 3).

### 3.1 `AppearanceConfig` — `AppearanceRepository`

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `wallpaperKind` | **`appearance_wallpaper_kind`** | `WallpaperKind` (AUTO, PHOTO, COLOR, PRESET) | AUTO (ảnh đã chọn nếu có, không thì ảnh mặc định). PRESET = ảnh cài sẵn `wallpaperPreset` (WI) | 2.2, 0.3 | giữ (WI) | Nền Home |
| `wallpaperColor` | **`appearance_wallpaper_color`** | Int ARGB | `0xFF000000` | 2.2, 0.3 | giữ (WI) | Nền Home |
| `wallpaperPreset` | **`appearance_wallpaper_preset`** | String? (id trong `WallpaperPresets`: `wp_coral` (mặc định), `wp_twilight`, `wp_tropical`, `wp_ocean`, `wp_crystal`, `wp_glass`, `wp_ice`, `wp_lilac`, `wp_aurora`, `wp_forest`; id cũ không còn trong danh sách đọc thành `wp_coral`) | null | 2.2, 0.3 | giữ | Nền Home khi `wallpaperKind` = PRESET (WI) |
| `iconStyle` | `icon_style` | `IconStyle` (DEFAULT, TINTED, THREE_D, GLASS) | DEFAULT | 2.3, 0.2 (TR) | ghi | Icon. TRANSPARENT (Trong suốt) bỏ 2026-11-26 (chủ dự án: icon lỗi, lẫn vào nền): giá trị cũ đọc ra DEFAULT |
| `iconTint` | `icon_tint` | `IconTint` (BLUE, PINK, GREEN, ORANGE, GRAPHITE) | BLUE | 2.3 | ghi | Icon |
| `iconPack` | `icon_pack` | String? (package) | null | 2.3 | **không** | Icon |
| `iconShape` | **`appearance_icon_shape`** | `IconShapeKind` (SQUIRCLE, CIRCLE, SQUARE, TEARDROP) | SQUIRCLE | 2.3 | ghi | — |
| `iconCorner` | **`appearance_icon_corner`** | Int 0..100 | 62 | 2.3 | ghi | — |
| `iconSize` | **`appearance_icon_size`** | Int 0..100 | 50 | 2.3 | ghi | — |
| `showLabels` | `show_labels` | Boolean | true | 1.2 | ghi | Lưới Home |
| `glassLevel` | `glass_level_override` | `GlassLevelOverride` (AUTO, FORCE_LOW, FORCE_HIGH, CUSTOM) | AUTO | 2.1 | ghi | Kính |
| `glassCustom` | `glass_custom_dock`, `glass_custom_panels`, `glass_custom_search_bar`, `glass_custom_pill`, `glass_custom_icon_menu` | `GlassCustom` (5 Boolean) | false hết | 2.1 | **không** | Kính (chỉ khi `glassLevel` = CUSTOM) |
| `glassLook` | `glass_look_refraction`, `glass_look_gloss`, `glass_look_blur`, `glass_look_corner` | `GlassLook` (4 Int 0..100) | 0 / 50 / 50 / 50 | 2.1 | ghi | Kính, bo góc bề mặt v3 |
| `glassTransparency` | **`appearance_glass_transparency`** | Int 0..100 | 70 | 2.1 | ghi | — |
| `glassTint` | **`appearance_glass_tint`** | Int ARGB, 0 = không tô | 0 | 2.1 | ghi | — |
| `surfaceTone` | **`appearance_surface_tone`** | `SurfaceTone` (LIGHT, DARK) | LIGHT | (theme) | ghi | — |

**PG1 F4 (2026-11-23): `glassLevel` và `glassCustom` không còn UI trong bản Compose** (màn 2.1 ẩn hàng "Mức kính" và khối công tắc; kính Compose không đọc hai trường này, JX Q3). Khóa, giá trị mặc định, preset theme và code đọc/ghi giữ nguyên để nối lại sau nếu cần, không cần migration.

`glassCustomSaved` (đọc kèm): true khi có ít nhất một khóa `glass_custom_*` trong file. Chuyển sang mức CUSTOM lần đầu (chưa lưu) thì gieo công tắc theo mức cũ (GS D8).

### 3.2 `GeneralConfig` — `GeneralConfigRepository`

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `gridPreset` | `grid_preset` | `GridPreset` (P4X5, P4X6, P5X6) | P4X6 | 1.2 | không | Lưới Home |
| `navBarHidden` | **`general_nav_bar_hidden`** | Boolean | false | 1.2 | không | Home ẩn thanh điều hướng (PB, 2026-11-18) |
| `autoArrange` | **`general_auto_arrange`** | Boolean | true | 1.2 | không | — |
| `blurEffect` | **`general_blur_effect`** | Boolean | true | 1.2 | không | — (trùng nghĩa với mức kính, map khi làm màn 1.2) |
| `textFollowSystem` | **`general_text_follow_system`** | Boolean | true | 1.2 | không | — |
| `textScale` | **`general_text_scale`** | Int % 80..130 | 100 | 1.2 | không | — |
| `hiddenAppsLock` | **`apps_hidden_lock`** | Boolean | false | 5.1 | không | — |

### 3.3 `HomeScreenConfig` — `HomeScreenConfigRepository`

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `pageDots` | `home_toggle_page_dots` | Boolean | true | 3.1 | không | Chấm trang |
| `swipeDownSearch` | `home_toggle_swipe_down_search` | Boolean | true | 3.3 | không | Cử chỉ Home |
| `searchPill` | `home_toggle_search_pill` | Boolean | true | 3.3 | không | Nút tìm kiếm trên dock |
| `pageTransition` | **`home_page_transition`** | `PageTransition` (DEFAULT, CUBE, STACK, FLIP, ZOOM, ROTATE) | DEFAULT | 3.1 | không | — |
| `libraryEnabled` | **`home_library_enabled`** | Boolean | true | 3.2 | không | Home: mở App Library (LO) |
| `libraryStyle` | **`home_library_style`** | `LibraryStyle` (FOLDERS, ALPHABETICAL) | FOLDERS | 3.2 | không | App Library: thư mục / A–Z (LO) |
| `libraryAutoCategorize` | **`home_library_auto_categorize`** | Boolean | true | 3.2 | không | — (LO: công tắc tạm ẩn, Home bỏ qua) |
| `librarySuggestions` | **`home_library_suggestions`** | Boolean | false | 3.2 | không | — (LO: công tắc tạm ẩn, Home bỏ qua) |
| `newAppPlacement` | **`home_new_app_placement`** | `NewAppPlacement` (HOME, LIBRARY_ONLY) | HOME | 3.2 | không | — |
| `badgesEnabled` | **`home_badges_enabled`** | Boolean | false | 3.4 | không | Huy hiệu icon Home |
| `badgeStyle` | **`home_badge_style`** | `BadgeStyle` (NUMBER, DOT) | NUMBER | 3.4 | không | Huy hiệu icon Home |
| `badgeDisabledApps` | **`home_badge_disabled_apps`** | Set\<String\> (`gói#serialUser`) | rỗng | 3.4 | không | Huy hiệu icon Home |
| `todayEnabled` | **`home_today_enabled`** | Boolean | true | 3.1 | không | TV: Home mở màn widget (Today) khi vuốt phải ở trang 1; tắt thì đóng màn đang mở |

### 3.4 `SearchConfig` — `SearchConfigRepository`

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `systemSettings` | `search_system_settings` | Boolean | true | 3.3 | không | Tìm kiếm |
| `shortcuts` | `search_shortcuts` | Boolean | true | 3.3 | không | Tìm kiếm |
| `suggestions` | `search_suggestions` | Boolean | true | 3.3 | không | Tìm kiếm (tắt thì xóa lịch sử) |
| `contacts` | `search_contacts` | Boolean | true | 3.3 | không | Tìm kiếm |
| `files` | **`search_files`** | Boolean | false | 3.3 | không | — |
| `webSuggestions` | **`search_web_suggestions`** | Boolean | false | 3.3 | không | — |
| `webEngine` | **`search_web_engine`** | String? (package), null = mặc định hệ thống | null | 3.3 | không | — |

Trạng thái (không phải lựa chọn): `search_contacts_asked` (Boolean, false: đã từng hỏi quyền Danh bạ). Khóa cũ chỉ để dọn: `search_recent_apps` (bản đầu lưu lịch sử ở DataStore; giờ ở file noBackup).

### 3.5 `MotionConfig` — `MotionConfigRepository`

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `transitionStyle` | **`motion_transition_style`** | `TransitionStyle` (SMOOTH, FADE, SLIDE, ZOOM, NONE) | SMOOTH | 4.1 | không | `TransitionMotion` (TR) |
| `transitionSpeed` | **`motion_transition_speed`** | `MotionSpeed` (SLOW, MEDIUM, FAST) | MEDIUM | 4.1 | không | `TransitionMotion` (TR) |
| `reduceMotion` | **`motion_reduce`** | Boolean | false | 4.1 | không | `TransitionMotion` (TR) |
| `appOpenEffect` | **`motion_app_open_effect`** | `AppOpenEffect` (ZOOM_FROM_ICON, FADE, SLIDE_UP, BOUNCE) | ZOOM_FROM_ICON | 4.2 | không | — |
| `appOpenSpeed` | **`motion_app_open_speed`** | Int 0..100 | 55 | 4.2 | không | — |
| `pressShrink` | **`motion_press_shrink`** | Boolean | false | 4.2 | không | — |
| `hapticOnOpen` | **`motion_haptic_on_open`** | Boolean | false | 4.2 | không | — |

### 3.6 Thời tiết — `WeatherPreferencesRepository` (giữ nguyên)

| Trường | Khóa | Kiểu | Mặc định | Màn | Theme | Ai đọc hôm nay |
|---|---|---|---|---|---|---|
| `unit` | `weather_temperature_unit` | `TemperatureUnit` (CELSIUS, FAHRENHEIT) | CELSIUS | 1.4 | không | Widget, sheet, thông báo |
| `refreshInterval` | **`weather_refresh_interval`** | `WeatherRefreshInterval` (H1, H3, H6, H9, H12, D1) | D1 (1 ngày, chủ dự án 2026-11-27) | 1.4 "Làm mới sau" | không | `WeatherRepositoryImpl` (hạn tự làm mới sau lần thành công, mốc "cũ" = chu kỳ + 1 giờ), `CurrentLocationUpdater` (khoảng tối thiểu giữa hai lần lấy vị trí im lặng). WR |
| thông báo hằng ngày | `weather_notify_daily` | Boolean | false | 1.4 | không | Lịch thông báo |
| thông báo ngày mai | `weather_notify_tomorrow` | Boolean | false | 1.4 | không | Lịch thông báo |

Trạng thái: `weather_notify_shown_daily`, `weather_notify_shown_tomorrow` (String `yyyy-MM-dd` của lần đăng gần nhất).

### 3.7 `AppState` — `AppStateRepository` (cờ nội bộ)

| Trường | Khóa | Kiểu | Mặc định | Ý nghĩa |
|---|---|---|---|---|
| `onboardingDone` | `first_run_done` | Boolean | false | Đã xong (hoặc bỏ qua) onboarding. Ghi: `OnboardingViewModel` (Bỏ qua / Về màn hình chính); đọc: `HomeActivity` lần dựng đầu (OB) |
| `todaySeeded` | `today_seeded` | Boolean | false | TV (bản Compose cũ): đã tạo widget mặc định cho màn Today (hàng Room `container = TODAY`). Từ 2026-11-21 không ai ghi: chỉ còn là đầu vào một lần của `LayoutReconciler.migrateLegacyToday` (cờ bật mà không còn hàng cũ = người dùng đã gỡ hết, ghi danh sách rỗng vào `today_widgets`). Khóa `default_launcher_prompt_shown` đã bỏ (REF cb07222) |

## 4. DataStore `control_center` — `ControlCenterPrefsRepository` (G3d, giữ nguyên)

| Trường | Khóa | Kiểu | Mặc định |
|---|---|---|---|
| `enabled` | `enabled` | Boolean | false |
| `edge.position` | `edge_position` | `EdgePosition` | TOP_RIGHT |
| `edge.lengthFraction` | `edge_length` | Float 0.15..0.6 | 0.35 |
| `edge.thicknessDp` | `edge_thickness_dp` | Int 12..40 | 22 |
| `edge.offsetFraction` | `edge_offset` | Float | 0.1 |
| `edge.color` | `edge_color` | Int ARGB | `0x59FFFFFF` |
| `background` | `background` | `BackgroundMode` | NONE (CG 2026-11-20; trước là WALLPAPER) |
| `blurBackground` | `blur` | Boolean | true |
| `vibrateOnOpen` | `vibrate` | Boolean | true |
| `tiles` | `tiles` | chuỗi `b:<TYPE>;a:<pkg>/<cls>/<user>;…` | `DEFAULT_TILES` (TF 2026-11-23: thêm `NOTES`, `SCREEN_MIRROR` ở cuối, 10 ô) |
| `recorderPackage` | `recorder_package` | String (rỗng = chưa chọn) | rỗng |
| `nightShift.enabled` | `night_shift` | Boolean | false |
| `nightShift.warmth` | `night_shift_warmth` | Float 0..1 | 0.5 |
| `nightShift.scheduled` | `night_shift_scheduled` | Boolean | false |
| `nightShift.fromMinutes` | `night_shift_from` | Int phút trong ngày | 1320 (22:00) |
| `nightShift.toMinutes` | `night_shift_to` | Int phút trong ngày | 420 (07:00) |

Kho này ghi cả 16 khóa mỗi lần `update` (khác quy tắc "chỉ ghi khóa đổi" của `launcher_settings`; không ảnh hưởng vì không có ý nghĩa "khóa vắng").

## 4b. DataStore `today_widgets` — `TodayWidgetsRepository` (TV-3, REF 3ab9c20; bản Compose 2026-11-21)

| Trường | Khóa | Kiểu | Mặc định |
|---|---|---|---|
| danh sách widget theo thứ tự hiện | `widgets` | chuỗi `<id>|<kind>|<w, n hoặc l>;…` (`kind` = `WidgetKind.id` hoặc `recents`; `w` = 4 × 2, `n` = 2 × 2, `l` = 4 × 4 từ ST4) | khóa vắng = `TodayWidget.DEFAULT` (app gần đây 4 × 2, Thời tiết 2 × 2, Lịch 2 × 2, Ảnh 4 × 2 id `2^40 + 5` — WC W5 2026-12-02; trước đó Giờ quốc tế 4 × 2 id `2^40 + 4`, trước CK 2026-12-02 là Đồng hồ số 4 × 2); chuỗi rỗng = không còn widget nào |
| id cấp cho widget thêm mới kế tiếp | `next_id` | Long | `TodayWidget.FIRST_FREE_ID` (2^40 + 100) |

SS Task 6 (2026-11-27): thêm phần tử **ngăn xếp widget** `<id>|s|<w hoặc n>|<cid>:<kind>,<cid>:<kind>,…` (tối đa 10 con, mọi con là widget tự vẽ cùng cỡ với ngăn xếp; từ SS vòng sửa 5, 2026-12-02, gồm cả `recents`). `id` của ngăn xếp và `cid` của con đều cấp từ `next_id`. Phần tử widget thường giữ nguyên dạng 3 trường nên chuỗi cũ đọc như trước; bản cũ đọc chuỗi mới thì bỏ qua mục ngăn xếp (4 trường). Khi đọc: con hỏng / loại lạ bị bỏ; còn 1 con thì đọc thành widget thường ở chỗ ngăn xếp; không còn con thì bỏ mục. SA (2026-12-01): con còn có thể là **widget app** `<cid>:app:<appWidgetId>:<package>:<class>:<userSerial>` (tên gói / lớp Java không chứa `:` `,` `|` `;`); bản trước SA đọc gặp con này thì bỏ con đó (ngăn xếp còn 1 con thì thành widget thường). Id host của con widget app được giữ khi quét mồ côi (`LayoutReconciler.todayAppWidgetIds`) và trả khi xóa (`RemoveTodayWidgetUseCase`). Widget đang hiện và Xoay vòng thông minh của ngăn xếp nằm ở Room `widget_stacks` (khóa `stackId` = id ngăn xếp Today, xem [room-schema.md](room-schema.md) mục 4b).

ST4 (2026-12-02): mã cỡ **`l` = 4 × 4** (rộng cả hàng, cao 2 khối + khe dọc) cho widget thường và ngăn xếp (`<id>|s|l|…`, mọi con cùng 4 × 4). Chỉ widget tự vẽ có cỡ 4 × 4 (`WidgetKind.allows(4, 4)`, hiện là `screen_time`); mục `l` của loại khác (kể cả `app`) bị bỏ khi đọc. Bản trước ST4 đọc `l` như `n` (2 × 2): widget vẫn hiện, nhỏ lại.

CK (2026-12-02): `kind` của widget Today nhận thêm `clock_digital`, `clock_city`, `clock_world` (Đồng hồ kiểu iOS); CM: `calendar_month`. Bản trước bỏ mục có mã lạ khi đọc.

## 4c. DataStore `clock_cities` — `ClockCitiesRepository` (CK, 2026-12-02)

| Trường | Khóa | Kiểu | Mặc định |
|---|---|---|---|
| thành phố của từng widget | `cities` | chuỗi `<id widget>|<zone>,<zone>;…` (zone id IANA, vd `Asia/Tokyo`; Thành phố 1 zone, Giờ quốc tế tối đa 4, theo thứ tự hiện) | khóa vắng / widget không có mục = mặc định của `ClockCitiesHub`: Thành phố = múi giờ máy; Giờ quốc tế = máy + Tokyo, London, New York (máy trùng thì thay bằng Sydney) |

Id widget như địa điểm thời tiết: Home = id hàng `launcher_items`, Today = dải id Today. Chỉ ghi khi người dùng chọn thành phố (chạm widget). Xóa widget thì `RemoveWidgetUseCase` / `RemoveTodayWidgetUseCase` dọn mục. Zone id máy không biết: giữ trong kho, hub bỏ qua lúc vẽ.

Id của widget Today nằm trong dải >= 2^40 (`TodayWidget.ID_BASE`), không có hàng `launcher_items`. Địa điểm thời tiết (`weather_places.json`) và ảnh (`photo_widgets.json`, bỏ ở UF U3 2026-12-03) của chúng đánh theo id này như widget trên Home; quét mồ côi của widget Ảnh bỏ qua dải này, xóa widget trên Today thì `RemoveTodayWidgetUseCase` dọn.

Chuyển dữ liệu (bản Compose 2026-11-21): bản Compose trước lưu Today thành hàng Room `container = -102`. `LayoutReconciler.migrateLegacyToday` (mỗi lần nạp bố cục, idempotent) chép widget tự vẽ của các hàng đó (theo `rank`, rộng = spanX >= 4) vào `widgets` nếu khóa còn vắng, rồi xóa các hàng. Mất: widget app trên Today cũ (id host được giải phóng; REF không cho widget app ở Today) và địa điểm thời tiết / ảnh riêng của widget Today cũ (khóa theo id hàng cũ).

## 5. Room `app_overrides` (từ Room v2, CF)

Một hàng cho mỗi app (khóa `packageName` + `className` + `userSerial`) có ít nhất một tùy chỉnh:

| Cột | Kiểu | Mặc định | Màn |
|---|---|---|---|
| `hidden` | Boolean | false | 5.1 (ẩn từ menu nhấn giữ icon) |
| `customLabel` | String? | null | 5.3 |
| `customIconPath` | String? (file trong `files/custom_icons/`) | null | 5.2 (chưa làm) |

Gỡ app thật hoặc xóa hồ sơ công việc → xóa cả hàng. Chi tiết: [room-schema.md](room-schema.md) mục 4.

## 6. Preset theme (đã bỏ)

TR (2026-11-26, chủ dự án): bỏ màn 1.1 "Màn hình chính mặc định", `ThemeId`, `ThemePresets`, `ApplyThemeUseCase`, `ObserveThemeStateUseCase`, khóa `appearance_theme_id` và cờ `appearance_icon_bevel` (lớp nổi 3D chỉ theme bật được, trùng hiệu ứng của kiểu 3D). Giá trị cũ của hai khóa trong máy bị bỏ qua khi đọc. Onboarding 0.2 nay chọn `iconStyle`. Bảng bộ số của 4 preset cũ: xem lịch sử git của file này (trước TR) hoặc `plans/CF-config-refactor.md`.

