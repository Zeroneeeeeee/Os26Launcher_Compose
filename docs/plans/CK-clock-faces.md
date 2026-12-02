# CK — Đồng hồ kiểu iOS: Đồng hồ III, Đồng hồ số 2 × 2, Thành phố, Giờ quốc tế — Plan

**Mục backlog:** B35 (chủ dự án 2026-12-02). **Bắt đầu:** 2026-12-02. **Trạng thái:** Xong 2026-12-02 (chủ dự án kiểm 15:33). **Plan duyệt:** 2026-12-02 14:29 (bỏ kim giây).
**Đổi schema Room:** không (kiểu mới = `WidgetKind` mới, `className` mới). **Đổi định dạng DataStore:** có (kho mới `clock_cities`; `today_widgets` nhận các mã loại mới).

**Goal:** Bộ widget Đồng hồ giống màn "Thêm tiện ích → Đồng hồ" của iOS 26 (ảnh mẫu `docs/sample_widgets/`, không commit), theo nền thẻ kính + chữ trắng: mặt kim 2 × 2 đổi thành Đồng hồ III, thêm Đồng hồ số 2 × 2, Thành phố (1 thành phố, mặt kim), Giờ quốc tế (4 thành phố, 2 × 2 và 4 × 2); không kim giây (cập nhật mỗi phút như cũ); chạm widget Thành phố / Giờ quốc tế mở bảng chọn thành phố; trang chi tiết bảng chọn xếp theo kiểu × cỡ.
**Architecture:** Mỗi kiểu là một `WidgetKind` (id ổn định), nhóm "Đồng hồ" gom các kiểu cho bảng chọn. Thành phố của từng widget lưu theo id widget ở DataStore `clock_cities` (như địa điểm thời tiết), đọc qua `ClockCitiesHub` (như `WeatherWidgetHub`). Tên thành phố lấy offline từ ICU (`android.icu.text.TimeZoneNames`, đúng ngôn ngữ máy). Nhịp vẽ: `WidgetTicker` mỗi phút như mọi widget đồng hồ.
**Tech Stack:** Kotlin, Compose, Canvas `WidgetRenderer`, DataStore, `java.time`, ICU4J của Android (API 24+, `minSdk = 26`).
**Spec:** khảo sát widget iOS + chủ dự án 2026-12-02: 10:39 (kiểu đồng hồ, Đồng hồ III), 10:46 (III thay mặt cũ, chọn thành phố từ danh sách offline), 14:18–14:30 (kim giây khi widget hiện; chạm widget mở bảng chọn thành phố; thành phố mặc định).

## Ảnh mẫu (iOS 26)

| Ảnh | Kiểu | Đặc điểm |
|---|---|---|
| `c492a31a` | Đồng hồ III, 2 × 2 | Mặt vuông bo gần kín thẻ; số 12 / 3 / 6 / 9 to; vạch phút quanh mép, vạch dài ở mốc 5 phút; kim giờ / phút đen, kim giây cam (bỏ: không kim giây) |
| `dfe9407e` | Đồng hồ số, 2 × 2 | Giờ số rất to ở giữa, vòng vạch phút quanh mép |
| `d66c51b1` | Thành phố I, 2 × 2 | Mặt tối, đủ 12 số, mã thành phố "CUP" trên tâm, lệch giờ "−15" dưới tâm, kim giây cam |
| `ceb4801c` | Giờ quốc tế, 2 × 2 | 4 mặt kim nhỏ 2 × 2, mã thành phố trên mỗi mặt |
| `4bc2aae5` | Giờ quốc tế, 4 × 2 | 4 mặt kim một hàng; dưới mỗi mặt: tên thành phố, "Hôm nay / Hôm qua", "+2 GIỜ" |

## Hiện trạng (đọc code 2026-12-02)

- `WidgetKind.CLOCK`: 2 × 2 = `ClockAnalogRenderer` (mặt tròn, 12 vạch, không số, không kim giây), 4 × 2 = `ClockDigitalRenderer`. Nhịp: `WidgetTicker` mỗi phút (G2c D4 / quyết định 13: không kim giây).
- Chạm widget Đồng hồ: `HomeViewModel.onWidgetTapped` → `appRepository.openClock()`. Thời tiết: `HomeActivity.onWidgetClick` mở `WeatherSheetController`.
- Cấu hình theo id widget: `WeatherPlacesRepository.forgetWidget`, `PhotoWidgetRepository.forget`, dọn ở `RemoveWidgetUseCase` (Home, cả con của ngăn xếp) và `RemoveTodayWidgetUseCase` (Today).
- `WidgetRenderer.bindItem(itemId)` gọi trước mỗi `prepare` (ô Home, Today, ngăn xếp).
- Bảng chọn: `DetailSource.Builtin(kind, startIndex)` → mỗi cỡ một trang; bảng của ngăn xếp liệt kê `WidgetKind.entries` cho phép cỡ ngăn xếp. `when (kind)` đầy đủ ở: `WidgetRenderers.create`, `StackRelevance.score`, `HomeViewModel.onWidgetTapped`, `HomeWidgetPicker` (tiêu đề, mô tả, tên, `Preview`).

## Quyết định đã chốt (chủ dự án 2026-12-02)

- Đồng hồ III **thay** mặt kim 2 × 2 hiện tại (widget đã đặt tự đổi mặt). Đồng hồ số 4 × 2 giữ nguyên.
- Thêm Đồng hồ số 2 × 2, Thành phố (1 thành phố, mặt kim tối kiểu "Thành phố I"), Giờ quốc tế 2 × 2 + 4 × 2.
- **Kim giây CÓ** (chủ dự án 15:01, chốt lại sau 14:29 "bỏ"): kim cam ở Đồng hồ III, Thành phố, Giờ quốc tế; vẽ lại mỗi giây CHỈ khi màn đang hiện (STARTED), cả bản xem trước. Đồng hồ số không có giây. Lối nhanh: bố cục chỉ dựng lại khi phút / cỡ / ngôn ngữ / thành phố đổi.
- **Nền đặc như ảnh mẫu, không theo thẻ kính** (chủ dự án 14:59): Đồng hồ III / Đồng hồ số (cả 4 × 2) thẻ trắng chữ đen; Thành phố / Giờ quốc tế thẻ xám đen `#3A3A3C`, mặt tròn `#2C2C2E`, số trắng; mặt nhỏ Giờ quốc tế trắng số đen ban ngày, tối số trắng ban đêm. Màu đo từ ảnh. `WidgetRenderer.cardColor()` thay thẻ kính ở ô widget và bản xem trước. Đây là ngoại lệ của luật "widget tự vẽ nền thẻ kính" (2026-11-18), chỉ cho nhóm Đồng hồ.
- **Đổi thành phố: chạm widget** (ngoài chế độ sửa) mở bảng chọn thành phố. Đồng hồ III / Đồng hồ số chạm vẫn mở app Đồng hồ của máy.
- **Thành phố mặc định:** Thành phố = nơi của múi giờ máy; Giờ quốc tế = máy + Tokyo, London, New York (máy đã là một trong ba thì thay bằng Sydney). Chỉ ghi kho khi người dùng đổi.
- Chấm tâm + kim giây cam (`#FF9500`).

## Thiết kế

### Dữ liệu

- `WidgetKind` thêm `CLOCK_DIGITAL("clock_digital", 2×2)`, `CLOCK_CITY("clock_city", 2×2)`, `CLOCK_WORLD("clock_world", 2×2, 4×2)`; `CLOCK` giữ id `clock`. Hàm `WidgetKind.family` (CLOCK cho cả bốn; các loại khác là chính nó) cho bảng chọn.
- `domain/clock/ClockCities.kt`: `ClockCitiesRepository { val cities: StateFlow<Map<Long, List<String>>>; suspend fun set(widgetId, zoneIds); suspend fun forget(widgetId) }`. Kho `data/clock/ClockCitiesStore` (DataStore `clock_cities`, một chuỗi `id|zone,zone;…`, zone id IANA).
- `ClockZones` (data): danh sách thành phố chọn được = `ZoneId.getAvailableZoneIds()` dạng `Vùng/Thành_phố` (Africa, America, Antarctica, Asia, Atlantic, Australia, Europe, Indian, Pacific), tên địa phương `TimeZoneNames.getExemplarLocationName` theo ngôn ngữ máy (thiếu thì tên tiếng Anh), bỏ trùng tên; tìm không dấu.
- Nhãn: mã 3 chữ từ tên tiếng Anh (≥ 3 từ: chữ đầu mỗi từ, "Ho Chi Minh City" → "HCM"; còn lại 3 chữ cái đầu, "Tokyo" → "TOK"); lệch giờ so với máy theo giờ ("−15", "+2", "+5:30"); "Hôm nay / Hôm qua / Ngày mai" theo ngày tại thành phố.
- `ClockCitiesHub` (`ui/widget`, như `WeatherWidgetHub`): giữ map từ repository, `zonesOf(itemId, kind)` trả cấu hình hoặc mặc định; đổi thì `WidgetTicker.tickNow()`.
- Dọn: `RemoveWidgetUseCase`, `RemoveTodayWidgetUseCase` gọi `forget`.

### Vẽ (Canvas, theo cạnh ngắn)

- `ClockFaceIIIRenderer` (thay `ClockAnalogRenderer` cho `CLOCK` 2 × 2): mặt vuông bo theo thẻ; 60 vạch, vạch dài + dày ở mốc 5 phút; số 12 / 3 / 6 / 9; kim giờ, phút trắng; chấm tâm cam.
- `ClockDigitalSmallRenderer` (`CLOCK_DIGITAL`): "HH:mm" (12 / 24 giờ theo máy) to nhất vừa thẻ, vòng 60 vạch quanh mép.
- `ClockCityRenderer` (`CLOCK_CITY`): mặt tròn đủ 12 số, mã thành phố trên tâm, lệch giờ dưới tâm, kim theo giờ thành phố, chấm tâm cam.
- `ClockWorldRenderer` (`CLOCK_WORLD`): 2 × 2 = lưới 2 × 2 mặt nhỏ có mã thành phố; 4 × 2 = 4 mặt một hàng, dưới mỗi mặt: tên thành phố, ngày tương đối, lệch giờ.

### Bảng chọn

- `DetailSource.Builtin(family, startKind, startSize)`: trang = mọi (kiểu, cỡ) của nhóm, thứ tự: Đồng hồ số 2 × 2, Đồng hồ III 2 × 2, Thành phố 2 × 2 (15:20: bỏ Đồng hồ số 4 × 2), Giờ quốc tế 2 × 2, Giờ quốc tế 4 × 2. Ô gợi ý "Đồng hồ" mở đúng trang Đồng hồ III. Tiêu đề / mô tả mới (9 ngôn ngữ). Bảng của ngăn xếp: mỗi nhóm một ô, trang lọc theo cỡ ngăn xếp.
- Thêm / kéo ra lưới: dùng `WidgetKind` của trang.

### Bảng chọn thành phố

- Bảng dưới (cùng kiểu `DsBottomSheetLayer` với bảng chọn widget): Thành phố = ô tìm + danh sách, chạm là chọn và đóng. Giờ quốc tế = 4 dòng thành phố hiện tại; chạm một dòng mở ô tìm + danh sách để thay dòng đó.
- Mở từ `HomeActivity.onWidgetClick` (Home, Today, con của ngăn xếp) với `itemId`.

## Task

- [x] **Task 1 — Loại mới + nhóm + `when` đầy đủ.** `WidgetKind`, `StackRelevance` (BASE_LOW cho đồng hồ mới như CLOCK), `onWidgetTapped`, `widgetKindNameRes` (cả nhóm là "Đồng hồ"), tiêu đề / mô tả từng kiểu (9 ngôn ngữ). Cập nhật `StackRelevanceTest` nếu luật đổi.
- [x] **Task 2 — Thành phố: kho, ICU, nhãn, hub, dọn.** `ClockCitiesRepository` + store + Hilt; `ClockZones`; `ClockCitiesHub` (init ở `LauncherApp`); `forget` ở hai use case.
- [x] **Task 3 — Renderer: Đồng hồ III, số 2 × 2, Thành phố, Giờ quốc tế.**
- [x] **Task 4 — Bảng chọn theo nhóm (kiểu × cỡ).**
- [x] **Task 5 — Bảng chọn thành phố + chạm widget (Home, Today, ngăn xếp).**
- [x] **Task 6 — Tài liệu + kiểm.** `config-schema.md` (`clock_cities`, mã loại mới trong `today_widgets`), `room-schema.md` (`className` mới), `lessons/widgets.md`, Launcher-Features, BACKLOG. Kịch bản: thêm từng kiểu ở Home / Today / ngăn xếp; kim nhảy đúng phút; đổi thành phố, đổi ngôn ngữ máy (tên thành phố đổi theo); xóa widget thì cấu hình bị dọn; widget Đồng hồ kim cũ tự hiện mặt III.

## Rủi ro

- Tên ICU thiếu / lạ ở một số múi giờ: lùi về tên tiếng Anh, rồi tới phần sau dấu `/` của zone id.
- Bản cũ đọc `today_widgets` có mã loại mới: `isKnownKind` của bản cũ bỏ mục (widget biến mất khi hạ cấp) — chấp nhận như các loại mới trước.

## Nhật ký

| Ngày | Task | Việc | Commit | Kiểm |
|---|---|---|---|---|
| 2026-12-02 | Plan | Viết plan, chờ duyệt | | |
| 2026-12-02 | Plan | Chủ dự án duyệt 14:29, bỏ kim giây; làm một mạch | | |
| 2026-12-02 | 1–6 | Code xong (chưa commit): 3 `WidgetKind` mới + `family`; `ClockCitiesRepository` / `ClockCitiesStore` (DataStore `clock_cities`), `ClockZones` (ICU, mã 3 chữ, lệch giờ), `ClockCitiesHub`, dọn khi xóa; `ClockFaceIIIRenderer` (thay mặt kim cũ), `ClockDigitalSmallRenderer`, `ClockCityRenderer`, `ClockWorldRenderer`; bảng chọn theo nhóm; `ClockCityPicker` + chạm widget; chuỗi 9 ngôn ngữ; docs. Kiểm ở VM: `domain/layout` 127/127; nhãn thành phố qua harness (ICU giả): HCM, TOK, +2, −15, +5:30. UI chưa biên dịch | | Chờ chủ dự án build, kiểm |
| 2026-12-02 | Sửa | Lint `NonObservableLocale` ở `ClockCityPicker` (dự phòng `Locale.getDefault()` → `Locale.ROOT`). Chủ dự án 14:53: số của mặt kim (III, Thành phố) còn 70 % cỡ, đặt sát đầu trong vạch (khe 2 % / 1,5 % cạnh ngắn, tính theo bề ngang / cao thật của chữ) để kim ít đè | | Đã kiểm, đổi tiếp |
| 2026-12-02 | Sửa | Chủ dự án 14:59: vẽ lại theo ảnh mẫu, nền đặc trắng / xám đen (không kính) cho mọi đồng hồ, cả bản xem trước (`WidgetRenderer.cardColor`); mặt nhỏ Giờ quốc tế đủ 12 số. 15:01: thêm lại kim giây (`ticksEverySecond`, vòng giây khi STARTED ở ô widget + bản xem trước, lối nhanh `LayoutKey`) | | Đã kiểm, chỉnh tiếp |
| 2026-12-02 | Sửa | Chủ dự án 15:12: quầng mờ quanh chữ số = bóng chữ của `newWidgetTextPaint` (để chữ trắng đọc được trên kính); thêm tham số `shadow`, mọi chữ của đồng hồ nền đặc tắt bóng. Đồng hồ số 4 × 2 thêm vòng 60 vạch quanh thẻ (`buildRectTicks`, cách đều theo chu vi), chữ lùi vào trong | | Đã kiểm, chỉnh tiếp |
| 2026-12-02 | Sửa | Chủ dự án 15:20: vòng vạch quanh Đồng hồ số 4 × 2 xấu hơn → bỏ vòng và bỏ hẳn kiểu Đồng hồ số 4 × 2 khỏi bảng chọn (widget đã đặt vẫn hiện, `CLOCK` giữ cỡ 4 × 2 hợp lệ); mặc định Today đổi Đồng hồ 4 × 2 → Giờ quốc tế 4 × 2. Screen Time (mọi cỡ) cũng bỏ kính: nền trắng, chữ đen / xám, không bóng, lưới app nền `#F2F2F7` như ảnh mẫu | | Chủ dự án kiểm ổn 15:33 |
