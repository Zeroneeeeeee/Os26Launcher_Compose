# Bài học: Widget

Nằm trong bộ bài học của dự án (mục lục: [README.md](README.md); quy ước chung: [../AGENTS.md](../AGENTS.md)). Nội dung: Widget Đồng hồ/Lịch và widget trên lưới.
Mỗi mục giữ nguyên ngày, nhãn nguồn (đo được / đọc code / đọc tài liệu / suy luận chưa kiểm chứng) và thẻ mốc như lúc ghi; xếp theo thứ tự thời gian. Plan và knowledgement gốc của mốc nằm ở [../plans/](../plans) và [../knowledgements/](../knowledgements) (tên file bắt đầu bằng thẻ mốc, vd `GL-glass-pass.md`). Bài học mới: điều phối thêm vào cuối file này.

## G2c — widget trên lưới: bài học (2026-11-05, Vsmart Live 4 + Oppo A3x)

- **Thêm một loại item vào bảng phẳng: rà MỌI `as PlacedApp`, `when` trên `PlacedItem` và guard `spanX > 1`.** Có chỗ thoát sớm toàn lưới (`reflow`, `deleteAndCompact`) che lỗi tới khi có item nhiều ô. Bảng "đường bố cục gặp item nhiều ô" trong plan G2c là mẫu rà soát.
- **Hàm thuần cho phép chứng minh không hồi quy:** giữ nguyên văn hàm cũ trong harness tạm, so vài nghìn đầu vào ngẫu nhiên (đo được: 3000 trang không có widget khớp hoàn toàn, 4000 trang có widget không vi phạm bất biến).
- **Vị trí kính tại chỗ tính lúc ghi display list (đo được trên Live 4, nguyên nhân đọc code):** view trong trang chưa hiện của `ViewPager2` phải được `invalidate()` khi pager cuộn, nếu không shader lấy mẫu ngoài bản mờ, CLAMP thành vệt ngang.
- **Chuỗi chạm gắn với cửa sổ nhận `ACTION_DOWN`:** muốn kéo từ Dialog ra Activity thì giữ cửa sổ, làm mờ nó, chuyển sự kiện tới `Activity.dispatchTouchEvent`, đóng sau khi thả (chạy được trên Live 4 và Oppo).
- **`ACTION_CANCEL` không phải thả:** phiên kéo bị hệ thống ngắt phải hủy; nếu coi là thả thì ghi dữ liệu người dùng chưa quyết. Mọi đường kết thúc phiên kéo phải gọi `onFinished`, kể cả sheet bị đóng và Activity bị hủy.
- **Đọc code, không đọc chú thích:** KDoc `GridInsertPlanner` và chú thích "bay về" đều sai so với code.
- **Kiểm xóa app mà không gỡ app thật:** trong bản sao DB, trỏ một hàng tới package không tồn tại; lúc mở app `catchUp` coi nó đã gỡ và chạy đúng đường `deleteAndCompact`. `removePackages` không được chạy theo cách này.
- **Rebase nhánh có commit merge:** `git diff <đầu cũ> HEAD -- app` phải rỗng; xung đột giải lúc rebase có thể đổi thứ tự khai báo, khi đó lấy lại file từ đầu cũ.
- **Re-flow đổi cỡ lưới nén khe nên không đảo ngược được:** icon đủ nhưng widget có thể về ô khác; đây là thiết kế M8a.
- **Agent không được chờ bằng vòng lặp shell dựa trên `java.exe`:** VS Code luôn có Gradle server chạy nên vòng lặp không thoát; một agent kẹt ~2.5 giờ. Điều phối phải kiểm commit thật thay vì báo "đang làm".

## B1 — widget Đồng hồ/Lịch (tách từ «B1, CL, IC và bài học đo bản debug (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **B1 — widget Đồng hồ/Lịch:** `AlarmClock.ACTION_SHOW_ALARMS` trên Oppo có 3 trình xử lý, chỉ `com.coloros.alarmclock` mang cờ `SYSTEM`. Mở bằng `startSystemHandler` (lọc `FLAG_SYSTEM`, bỏ `ResolverActivity`, mở bằng component cụ thể) thì không còn hộp chọn app, cùng cách M8d dùng cho Cài đặt. Đo: Oppo 3/3 lượt cho cả Đồng hồ và Lịch.

## G3e — widget thời tiết (2026-11-09/10, Oppo A3x + Vsmart Live 4)

- **Khóa API trong build:** đọc `local.properties` bằng `providers.fileContents(...).asText` (an toàn với configuration cache) vào `BuildConfig`; thiếu khóa thì chuỗi rỗng, build vẫn xanh, widget báo "Chưa cấu hình khóa". Không bao giờ in khóa ra console, log, commit; khóa nhúng trong APK coi như có thể bị trích ra, thiết kế để đổi sang proxy bằng một dòng DI.
- **OpenWeatherMap gói Free (đo được 2026-11-10):** `/data/2.5/weather`, `/data/2.5/forecast?cnt=9`, `/geo/1.0/direct` và `/geo/1.0/reverse` đều chạy; khóa sai hoặc thiếu trả 401. `weather?q=` đã deprecated, dùng geocoding rồi lat/lon. `name` trong `/weather` có thể là tên thôn ("Xom Pho" cho tọa độ Hà Nội): hiển thị tên lấy từ geocoding (`local_names.vi`). Tìm "Ha Noi"/"Da Nang" không dấu vẫn ra đúng; "Da Nang" trả thêm hai xã cùng tên và có lúc một kết quả lạ ở Hong Kong. `temp_min/temp_max` của `/weather` không phải cao/thấp cả ngày; widget ghi rõ "24 giờ tới".
- **Vị trí một lần:** `getCurrentLocation` chờ 10 s; Oppo không có fix mới trong 10 s nên rơi về `getLastKnownLocation(NETWORK_PROVIDER)`. Kiểm `dumpsys location` để chắc yêu cầu đã gỡ. Dữ liệu vị trí suy ra (tên nơi) nằm trong `no_backup/weather.json`: xóa sau khi thử trên máy của chủ dự án.
- **Log mạng** không được chứa URL (có `appid`), khóa, tọa độ. Log đo tạm (tag `G3E`) gỡ trước merge.


## FX6 — thời tiết bền (2026-11-11, Vsmart Live 4)

- **Lỗi lạ cũng phải tính là một lần thử** (đọc code, 2026-11-11): nếu có hợp đồng chặn tần suất (`lastAttemptAt`), nếu không nhịp phút của widget gọi lại mỗi phút. Mọi lỗi lạ khi làm mới, tìm thành phố, tra tên nơi hay lấy vị trí đều thành `WeatherError`; repository chỉ ném `WeatherException` (trừ hủy coroutine).

## WU — đơn vị °C/°F (2026-11-13, Vsmart Live 4). Nguồn: [knowledgements/WU-weather-units.md](../knowledgements/WU-weather-units.md)

- (2026-11-13, đọc code) Dữ liệu có nhiều đơn vị hiển thị: **lưu giá trị thô, làm tròn một lần ở bước hiển thị**; làm tròn lúc parse rồi đổi đơn vị gây sai số tích lũy (24.4 °C → 24 → 75 °F thay vì 76). Chủ đề đề xuất: `widgets`.
- (2026-11-13, đọc code) Đổi một tùy chọn chỉ ảnh hưởng cách hiển thị thì không gọi lại API: đổi `units` của OWM sẽ tốn lệnh, lộ khóa nhiều hơn và hỏng khi offline. Chủ đề: `widgets`.
- (2026-11-13, đọc code) Widget tự vẽ nhận thay đổi cài đặt bằng cách `object` cầu nối thu `Flow` rồi gọi `WidgetTicker.tickNow()`; trước khi đọc xong cài đặt lần đầu trả trạng thái `Loading` thay vì giá trị mặc định để không chớp sai. Chủ đề: `widgets`.
- (2026-11-13, đọc code) Chuỗi có đơn vị làm dài chữ: cỡ chữ cố định dùng chung nhiều ô (dải theo giờ) phải co theo chuỗi dài nhất (`fitWidth`). Chủ đề: `widgets`.

## WX — thời tiết nhiều địa điểm (2026-11-13, Vsmart Live 4). Nguồn: [knowledgements/WX-weather-cities.md](../knowledgements/WX-weather-cities.md)

- (2026-11-13, đọc code) **Cấu hình riêng từng widget tự vẽ lưu ngoài Room, khóa theo `itemId`** an toàn vì `launcher_items.id` là `AUTOINCREMENT`; trước khi dựa vào đó phải đọc mọi đường ghi (danh sách ở mục 5) xem có xóa-rồi-tạo-lại không. Khi nhiều loại widget cần cấu hình thì xét cột `config` + migration một lần cho tất cả. Chủ đề: `widgets`.
- (2026-11-13, đọc code) **Ô widget được tái dùng giữa widget và giữa loại item:** danh tính của widget (`itemId`) phải được đưa vào renderer ở **mỗi** lần bind, trước lần vẽ đầu của lần bind đó; không lưu trong renderer khi tạo. Chủ đề: `widgets`.
- (2026-11-13, đọc code) **Cổng "cấu hình đã nạp":** cầu nối (`object`) giữa repository và widget không được kích hoạt tác dụng phụ (gọi mạng) trước khi cấu hình riêng của widget đã nạp, kẻo xử lý nhầm địa điểm mặc định. Chủ đề: `widgets`.
- (2026-11-13, đọc code) `StateFlow` không phát lại giá trị bằng nhau: một thay đổi chỉ chạm một phần dữ liệu (ánh xạ widget) cần luồng riêng nếu có view phải vẽ lại. Chủ đề: `widgets`.
- (2026-11-13, đọc tài liệu) OpenWeather One Call 3.0 mới có cảnh báo thời tiết của cơ quan quốc gia và nằm trong gói đăng ký riêng (1.000 lệnh/ngày miễn phí); trang không nói có cần thẻ, và không nói gói Free có cảnh báo. Chủ đề: `widgets` (mục thời tiết).

## WN — thông báo thời tiết (2026-11-13/16). Nguồn: [knowledgements/WN-weather-notifications.md](../knowledgements/WN-weather-notifications.md)

- (2026-11-13, **đo được**) Chờ I/O chặn luồng với hạn chót: `withTimeout` không ngắt được lời gọi HTTP chặn; chạy việc ở scope khác và `await` có hạn chót, việc vẫn tiếp tục sau hạn. Chủ đề: `widgets` (mục thời tiết).
- (2026-11-13, **đo được**) Cache định dạng cũ thiếu trường mới (khóa `f`) làm tính năng mới bỏ qua âm thầm: kiểm "dữ liệu đủ dùng cho tính năng này" chứ không chỉ "dữ liệu còn mới". Chủ đề: `widgets`.

## G3b — widget ảnh (2026-11-13/16, Live 4). Nguồn: [knowledgements/G3b-photo-widget.md](../knowledgements/G3b-photo-widget.md)

- 2026-11-13 [đo được, Live 4] `BitmapFactory.decodeStream` với `inJustDecodeBounds = true` **luôn trả null**; kết quả nằm ở `outWidth`/`outHeight`. Kiểm `== null` làm mọi ảnh hợp lệ bị loại ngay bước đọc cỡ (staging rỗng, không báo lỗi). Chủ đề `bitmaps`.
- 2026-11-13 [đo được, Live 4] Lỗ trong lớp tối vẽ bằng `Path.FillType.EVEN_ODD` **không hoạt động** (vùng trong khung vẫn tối). Dùng `WINDING` với hai đường có hướng ngược nhau (ngoài CW, trong CCW). Chủ đề `widgets`/`glass`.
- 2026-11-13 [đo được, Live 4] Item gốc của `RecyclerView` đặt `match_parent` theo chiều cao làm ô cao thấp không đều (tile cao). Dùng `ConstraintLayout` với tỉ lệ 1:1 cho ô vuông. Chủ đề `widgets`.
- 2026-11-13 [đọc tài liệu + đo được] `Bitmap.compress` không mang EXIF; lưu ảnh widget bằng nén lại là cách bỏ GPS (đếm EXIF/GPS = 0). Chủ đề `bitmaps`.

## G3c — widget của app khác (2026-11-13/16, Live 4 + Oppo). Nguồn: [knowledgements/G3c-appwidget-host.md](../knowledgements/G3c-appwidget-host.md)

- (W, 2026-11-16, **đo được** Oppo A3x API 34) Mở màn cấu hình widget trên Android 14 phải kèm `ActivityOptions` có `setPendingIntentBackgroundActivityStartMode(MODE_BACKGROUND_ACTIVITY_START_ALLOWED)`; không có thì `RESULT_CANCELED` tới hai lần và màn không hiện. Mọi bước kết thúc luồng thêm phải idempotent.
- (W, 2026-11-13, **đo được**) Khối `<queries>` với `android.appwidget.action.APPWIDGET_UPDATE` cần trên API 34 (thấy 197 provider thay vì 201) nhưng không cần trên API 30 (85/85). Không cần `QUERY_ALL_PACKAGES`.
- (W, 2026-11-13 và 2026-11-16, **đo được** Live 4) Id widget của host sống qua `pm clear` và qua `force-stop`; nhấn Home giữa lúc màn cấu hình chạy không trả `RESULT_CANCELED` và không `onDestroy`, nên id rò nếu ta không tự `abort()` (xử lý ở `HomeActivity.onNewIntent` và hết hạn 10 phút). Cần quét `getAppWidgetIds()` lúc khởi động.
- (W, 2026-11-16, **đọc code**) `deleteAppWidgetId` là lệnh binder, không nằm trong transaction Room: ghi nhận id trong transaction, giải phóng ngay sau commit, quét khởi động là lưới an toàn.
- (W, 2026-11-16, **đo được** Live 4, chủ dự án kiểm tay) Activity dùng AppCompat làm `RemoteViews` hỏng: inflater của `AppCompatActivity` đổi `ImageView` → `AppCompatImageView` (không có phương thức `@RemotableViewMethod`) nên `RemoteViews$ActionException`/`InflateException`, host hiện chữ lỗi (Lịch Vsmart, YouTube). Dựng host view bằng `ContextWrapper` của Activity trả `LayoutInflater` lấy từ application context (không factory AppCompat).

## TV — dấu "−" hàng widget đầu của Today bị cắt (2026-11-20) (chép từ repo XML)

> Chép từ repo XML ngày 2026-11-23 (PG1 Task 1). Bài học viết cho bản View: tên class View (`IconGridView`, `DockView`, `FolderPanelView`, `DragHelper`...) chỉ để tham khảo cơ chế, bản Compose có thể đã làm khác.

- **Gốc (đọc code):** widget Today nằm trong `NestedScrollView`. `ViewGroup.dispatchDraw` cắt con theo mép của chính nó khi `clipToPadding`
  (mặc định `true`), **kể cả** khi `clipChildren = false`. Đệm trên 12dp của lưới không đủ cho dấu "−" (nhô r/2 + bóng) cộng góc widget nâng
  lên khi rung ±1° (widget rộng ~344dp: ~3dp).
- **Sửa:** `TodayView.GRID_TOP_DP` 12 → 20dp. Thứ trong khung cuộn mà vẽ tràn ra ngoài con (dấu, bóng, rung) phải chừa đệm trong khung,
  `clipChildren = false` không cứu được.

## WF — kéo widget từ trang danh sách, "App gần đây" trên Home, bố cục lần đầu (2026-11-25). Plan: [../plans/WF-widget-drag-first-run.md](../plans/WF-widget-drag-first-run.md)

- (WF, 2026-11-25, **đọc code**, chờ kiểm máy) Đổi một bảng từ `Dialog` (cửa sổ riêng) sang lớp phủ vẽ trong cây Compose của Activity (PG2) thì mọi chạm trong bảng **đi qua `Activity.dispatchTouchEvent`** trước Compose. Bộ cử chỉ đứng ở đó (vuốt mở / đóng Thư viện, Today) thấy cả cú lướt pager trong bảng → lướt đổi cỡ ở bảng mở từ Today bị hiểu là vuốt đóng Today. Khi chuyển `Dialog` → lớp phủ, rà mọi chỗ chặn chạm ở cấp Activity và cho bỏ qua khi lớp phủ mở (`HomeWidgetPicker.isOpen`).
- (WF, 2026-11-25, **đọc code**) Hai `pointerInput` trên cùng một nút: pass Main đi từ modifier TRONG ra NGOÀI. Đặt cử chỉ "giữ rồi kéo" sau (`trong`) `clickable` thì nó thấy sự kiện trước, chưa arm thì không tiêu thụ (bấm vẫn chạy), arm xong tiêu thụ hết nên `clickable` huỷ (không mở chi tiết sau khi kéo).
- (WF, 2026-11-25) Loại widget mới không vẽ bằng `WidgetRenderer` (vd "App gần đây" vẽ bằng Compose) vẫn nên là một `WidgetKind`: dùng lại nguyên đường thêm / kéo / lưu (`itemType = 4`, `className`), chỉ thêm nhánh vẽ ở `HomeWidgetCell`; `WidgetRenderers.create` trả renderer rỗng thay vì ném lỗi. Nơi đọc mã loại của chỗ khác (Today: `TodayWidget.builtin`) phải loại trừ nó nếu nơi đó đã có nhánh riêng.

## PW — widget vuông, font widget (2026-11-25). Plan: [../plans/PW-menu-block-widget-square-font.md](../plans/PW-menu-block-widget-square-font.md)

- (PW, 2026-11-25, **đọc tài liệu**) SF Pro không nhúng vào app Android được: giấy phép tải từ Apple Developer chỉ cho làm giao diện phần mềm chạy trên hệ điều hành của Apple. Thay bằng Inter (SIL OFL) — Inter cho chữ nhỏ, Inter Display cho chữ / số lớn, như SF Pro Text / Display. Bản đầy đủ ~410 KB mỗi độ đậm; cắt còn Latin + tiếng Việt bằng `pyftsubset` (`--no-hinting`, giữ `kern`, `tnum`...) còn ~115 KB. Chữ không Latin (Hindi, Thái, Nhật, Hàn) tự rơi về font hệ thống.
- (PW, 2026-11-25, **đọc code**) Vùng 2 × 2 của lưới Home không vuông vì một hàng = icon + nhãn + khe, một cột = icon + khe; tắt nhãn thì ngược lại. Không ép lưới cho vuông (phụ thuộc cỡ lưới, bật / tắt nhãn, lệch cả bố cục icon) mà vẽ THẺ vuông trong vùng ô (`widgetCardFrame`, neo trên như iOS); mọi chỗ vẽ quanh thẻ (dấu "−", bóng ảnh kéo) phải dùng cùng khung thẻ, không dùng khung ô.
- (PW Task 4, 2026-11-25, **đọc code**) Muốn widget 2 × 2 vuông khít mép icon thì khoảng hàng phải bằng khoảng cột; cỡ icon của lưới Home bị bề NGANG chặn (`ICON_PADDING_RATIO`), nên màn dư chiều dọc không phóng icon được. Tắt nhãn mà ô chỉ cao bằng icon thì lưới dồn lên trên: giữ vị trí hàng như khi có nhãn (cộng chỗ nhãn vào khe hàng), như "icon lớn" của iOS.

## BW — widget Pin (2026-11-25). Plan: [../plans/BW-battery-widget.md](../plans/BW-battery-widget.md)

- (BW, 2026-11-25, **đọc tài liệu**, chờ kiểm máy) `ACTION_BATTERY_CHANGED` là broadcast dính: đăng ký receiver động trả luôn giá trị hiện tại; `registerReceiver(null, filter)` chỉ đọc bản dính. Lúc sạc hệ thống gửi rất dày (nhiệt độ, điện áp) nên chỉ báo vẽ lại khi %, cắm sạc, tiết kiệm pin thật sự đổi. Receiver chỉ sống khi có widget Pin (hoặc bản xem trước) đang hiện: đếm tham chiếu ở `HomeWidgetCell` / `RendererPreview`.

## WR — làm mới thời tiết, chu kỳ tùy chọn (2026-11-27). Plan: [../plans/WR-weather-refresh.md](../plans/WR-weather-refresh.md)

- (WR, 2026-11-27, **đọc tài liệu**, chờ kiểm máy) OWM gói Free trả dự báo theo bước 3 giờ: đó là khoảng cách giữa các mốc dự báo, không phải tần suất cập nhật số liệu. Widget không hiện giờ nên bước 3 giờ không ảnh hưởng; giữ OWM. Open-Meteo miễn phí chỉ cho dùng phi thương mại (app có quảng cáo là thương mại).
- (WR, 2026-11-27, **đọc code**, chờ kiểm máy) Chu kỳ làm mới là cài đặt người dùng thì mọi hằng tính theo nó phải đọc cùng một giá trị: lần tới hạn (`dueReason`), ngưỡng "cũ" (= chu kỳ + 1 giờ) và lần cập nhật vị trí im lặng (`CurrentLocationUpdater.maybeUpdate(intervalMs)`). Lỗi 429 thử lại sau 2 giờ cố định, lỗi khác 15 phút: không theo chu kỳ, nếu không chọn "1 ngày" thì lỗi tạm thời giữ số cũ cả ngày.
- (WR, 2026-11-27, **đọc code**, chờ kiểm máy) Làm mới tay vẫn đi qua `mutex` và hợp đồng `lastAttemptAt` như làm mới tự động, chỉ khác điều kiện tới hạn (1 lần/phút mỗi địa điểm). Bấm trong lúc chờ thì icon vẫn xoay một vòng cho có phản hồi, không gọi mạng.
- (WR / B21, 2026-11-27, **đọc code**, chờ kiểm máy) Hộp xin quyền của hệ thống và trang thông tin ứng dụng là Activity khác: quay lại thì Home `onResume`. Việc gì chạy "mỗi lần resume" (hộp "Đặt làm màn hình chính") phải được báo bỏ qua lần resume đó ngay TRƯỚC khi mở màn hệ thống (`PermissionRequester(onSystemUi)`), và không hiện khi `dsDialogs.hasOpen`.
- (WR / B11, 2026-11-27, **đọc code**, chờ kiểm máy) Muốn một phần tử Compose có hoạt ảnh lúc ẩn thì không bọc nó trong `if (điều kiện)`: luôn gọi, truyền `visible`, tự rời cây khi giá trị hoạt ảnh về 0. `animateFloatAsState` lấy đích làm giá trị đầu nên ô dựng mới khi đã ở edit mode hiện ngay, không phóng lại.

## WM — Open-Meteo dự phòng cho OWM (2026-11-27). Plan: [../plans/WM-weather-fallback.md](../plans/WM-weather-fallback.md)

- (WM, 2026-11-27, **đọc tài liệu**, chờ kiểm máy) Open-Meteo `forecast_hours` đếm từ giờ HIỆN TẠI (đã qua một phần), còn `data/2.5/forecast` của OWM trả mốc tương lai: muốn hai nguồn cùng nghĩa thì bỏ mốc 0, lấy mỗi 3 giờ một mốc. Với `timeformat=unixtime`, `hourly.time` là giây UTC; múi giờ lấy ở `utc_offset_seconds`.
- (WM, 2026-11-27, **đọc code**, chờ kiểm máy) Bản bọc dự phòng không được để lỗi "chết vĩnh viễn" của nguồn chính (401) lọt lên repository khi nguồn phụ chỉ lỗi tạm: repository gặp 401 thì dừng mọi lần làm mới tới khi khởi động lại, kéo chết luôn nguồn phụ. Khi nguồn chính 401 và nguồn phụ cũng lỗi, ném lỗi của nguồn phụ.
- (WM, 2026-11-27, **đọc code**) Thử nguồn dự phòng không cần code: đặt `OWM_API_KEY=sai` trong `local.properties` (ghi đè khóa có sẵn) → OWM trả 401 → Logcat tag `WeatherFallback`.

## B13 — widget của app khác vừa khít ô (2026-11-27, Vsmart Live 4). Plan: [../plans/B13-appwidget-fit.md](../plans/B13-appwidget-fit.md)

- (B13, 2026-11-27, **đo được** Live 4 API 30) `AppWidgetHostView.setAppWidget` tự đặt padding mặc định (8dp mỗi cạnh với provider target >= ICS) và `updateAppWidgetSize` tự **trừ** đúng phần đó khỏi cỡ ta đưa (đưa 317×77, hệ thống giữ 301×61), kể cả khi view đã `setPadding(0)`. Muốn widget phủ sát khung của ta: `setPadding(0, 0, 0, 0)` sau `super.setAppWidget` VÀ cộng bù `getDefaultPaddingForWidget` (làm tròn `(int) ((l + r) / density)` như AOSP) trước `updateAppWidgetSize`. Bản API 31+ (`List<SizeF>`) chưa đo số.
- (B13, 2026-11-27, **đo được**) Lỗi "widget cỡ sai" phải tách tầng bằng log trước khi sửa: chọn ô (planner) → options lúc gắn → cỡ đẩy → cỡ nội dung thật (`getChildAt(0)`) → options hệ thống giữ (`getAppWidgetOptions`). Ở B13 planner đúng, lỗi ở padding rồi ở chiều cao hàng.
- (B13, 2026-11-27, **đo được** + chủ dự án kiểm tay) `minHeight` provider khai thường thấp hơn layout thật; Launcher3 không lộ vì hàng cao, lưới kiểu iOS (hàng 77dp) thì cắt. Cách chung không phụ thuộc từng widget: bố trí nội dung trong hộp ảo `ô / s`, đo hợp khung mọi view con cháu `VISIBLE`, tràn thì giảm `s`, lặp tối đa 3 lần, sàn 0.6, rồi `scaleX/scaleY` quanh góc ô. Không đi vào `AdapterView` (tràn do cuộn). Đo bằng `UNSPECIFIED` chiều cao thì sai: `ImageView` `match_parent` với ảnh lớn báo cao bằng ảnh.
- (B13, 2026-11-27, **đọc mã nguồn AOSP**) Override `AppWidgetHostView.onLayout` phải gọi `super` trước: từ API 31 nó tính cỡ hiện tại để chọn `RemoteViews` theo cỡ và tự thay view lỗi khi layout ném lỗi. Provider vẫn nhận cỡ ô thật, không nhận cỡ hộp ảo.

## SS — ngăn xếp widget (Smart Stack), 2026-11-27. Plan: [../plans/SS-smart-stack.md](../plans/SS-smart-stack.md)

- (SS, **tra tài liệu iOS**) Smart Stack của iOS: chỉ gộp widget cùng cỡ, tối đa 10; vuốt dọc; chấm dọc mép phải hiện khi vuốt rồi ẩn; "Sửa ngăn xếp" có đổi thứ tự, xóa, công tắc Xoay vòng thông minh. Bản này chỉ gộp widget tự vẽ (`itemType = 4`), widget của app khác giữ luật đổi chỗ.
- (SS, **thiết kế**, chưa kiểm máy) Xoay vòng thông minh chỉ đổi widget khi ngăn xếp CHƯA ở trước mắt (Home quay lại tiền cảnh, trang có ngăn xếp vừa dừng, Today vừa mở hẳn), chỉ khi widget khác có điểm cao HƠN hẳn widget đang hiện (bằng điểm giữ nguyên), và nghỉ 1 giờ sau lần người dùng tự vuốt. Điểm là hàm thuần `StackRelevance` để chỉnh ngưỡng không đụng UI.
- (SS, **thiết kế**) Mức pin cho xoay vòng đọc bằng intent "dính" `ACTION_BATTERY_CHANGED` (`registerReceiver(null, ...)`): `BatteryWidgetHub` chỉ nghe khi có widget Pin đang hiện, nên widget Pin nằm ở trang khuất của ngăn xếp không có số.

## ST — widget Screen Time (2026-11-30, chủ dự án kiểm đạt trên Oppo + Live 4)

- Nguồn: `UsageStatsManager.queryEvents` (cặp `ACTIVITY_RESUMED` / `ACTIVITY_PAUSED`/`STOPPED`, `SCREEN_NON_INTERACTIVE` và `DEVICE_SHUTDOWN` đóng hết), theo dõi theo lớp activity để chuyển màn trong cùng app không đứt / đếm đôi; đọc từ 00:00 − 6 giờ rồi cắt. Phần cộng thời gian là hàm thuần `data/screentime/ScreenTimeAggregator` (kiểm cục bộ 11 ca bằng `kotlinc`, không đưa test vào repo).
- (**đo được**, Live 4) Lệch Digital Wellbeing 45 phút một lần, sau đó chỉ 2 phút: Digital Wellbeing từng đếm cả chính launcher (~40 phút), sau đó không còn hàng này (suy luận: nó bỏ app Home mặc định). Widget luôn bỏ chính launcher và các package không có biểu tượng khởi động (SystemUI, launcher hãng). So số với Digital Wellbeing thì dùng log so từng package với `queryAndAggregateUsageStats` (`totalTimeInForeground` / `totalTimeVisible`).
- App ẩn: cộng vào tổng và phần xám "khác", không bao giờ ra tên / màu nhóm. Ẩn app thì phải đọc lại NGAY (`ScreenTimeRepository.invalidations`), không chờ nhịp 1 phút (chủ dự án tưởng widget không chạy).
- Hub widget đọc dữ liệu chậm: `acquire`/`release` theo ô đang hiện, renderer gọi `refreshIfStale` trong `prepare` (nhịp phút của `WidgetTicker`), Home `onResume` đọc ép; lệnh đọc ép lúc đang đọc thì đánh dấu đọc lại một lần sau.
- Bản 4 × 4 (lưới 6 app) để backlog B26: khung thẻ lúc đó (`widgetCardFrame`) chỉ biết 2 × 2 / 4 × 2. Đã làm ở ST4 (2026-12-02), xem mục ST4 bên dưới.

## SA — widget app trong ngăn xếp (2026-12-01, đọc code). Plan: [../plans/SA-stack-app-widgets.md](../plans/SA-stack-app-widgets.md)

- **Một `appWidgetId` chỉ có MỘT `AppWidgetHostView`** (`HostedWidgetViews`): mọi chỗ cần vẽ widget app ở nơi thứ hai cùng lúc (thẻ nổi của menu ngăn xếp, ảnh kéo, "Sửa ngăn xếp") phải dùng ảnh chụp `Picture` (`HomeAppWidgetDragPreview`, `StackChildSnapshot`), không gắn view thật. Gắn view sang chỗ khác là ô gốc mất view.
- Xóa hàng cha (ngăn xếp) mà con có tài nguyên riêng (id host) thì phải gom tài nguyên của CẢ con trước khi xóa: `removeItem` trước SA chỉ trả id host của chính hàng bị xóa (ngăn xếp không có id) nên con widget app sẽ rò id.
- Lượt quét id host mồ côi đọc danh sách "id đang dùng" từ nhiều kho (Room + Today): thêm chỗ chứa widget app mới (con của ngăn xếp Today) mà quên thêm vào tập giữ là lượt quét XÓA widget đó (`todayAppWidgetIds` phải gồm cả `children`).
- `AppWidgetSizePlanner.plan` rút gọn còn tối đa 6 cỡ để làm chip: hỏi "provider có đặt được đúng cỡ X không" phải dùng `fits` (xét cả dải), không tra trong danh sách chip.

## SS vòng sửa 5 — "App gần đây" gộp được trên Today (2026-12-02). Plan: [../plans/SS-smart-stack.md](../plans/SS-smart-stack.md)

- **Đừng ghi hiện trạng code thành luật mà không truy nguồn.** Today không gộp được "App gần đây" chỉ vì WF cho `TodayWidget.builtin` bỏ RECENTS (để Today giữ nhánh vẽ riêng), rồi SS Task 6 dùng `builtin` để xét gộp. Comment và `config-schema.md` sau đó viết thành luật, ngược với D3 của plan SS và với Home. Khi một thuộc tính bị lọc cho mục đích A (nhánh vẽ), đừng dùng lại nó cho mục đích B (xét gộp); tách thuộc tính riêng (`stackKind`).
- Bảng chọn lọc theo `WidgetKind.entries` nhưng kho đọc lọc theo luật khác thì thêm được mà đọc lại mất: hai chỗ "loại nào hợp lệ" phải dùng chung một định nghĩa.

## ST4 — khung widget cao 4 hàng, Screen Time 4 × 4 (2026-12-02, đọc code). Plan: [../plans/ST4-screen-time-large.md](../plans/ST4-screen-time-large.md)

- **Hình học khung thẻ và phép xếp Today là hàm thuần trong `domain/layout`** (`WidgetCardFrame`, `TodayFlowPlanner`) để có test. Trước ST4 phép khung thẻ nằm ở UI (`widgetCardFrame` / `stackCardFrame`) và phép xếp Today lặp hai nơi (`todaySlots`, `TodayWidgetsStore.firstHalfGap`): thêm một cỡ mới là phải sửa nhiều chỗ không test được.
- **Thẻ 4 × 4 kiểu iOS cần khe HÀNG của lưới** (cao = đơn vị dọc + khe hàng + cạnh vuông, để đáy trùng đáy thẻ 2 × 2 ở 2 hàng dưới). Mọi chỗ vẽ thẻ (ô lưới, ảnh kéo, bóng, dấu "−", khung chạm) phải truyền cả `gutterY`, không chỉ `gutterX`.
- **Chiều cao ô Today không còn là hằng số** (`blockH` chung): mỗi ô mang `[trái, trên, rộng, cao]`; dò ô đích khi kéo, vùng giữa gộp ngăn xếp, khung menu, đáy nội dung, cuộn tới widget mới đều đọc chiều cao của chính ô.
- Mã cỡ mới trong chuỗi DataStore chọn sao cho bản cũ đọc ra một cỡ hợp lệ (`l` → bản cũ hiểu là `n` 2 × 2, loại có cỡ 2 × 2 nên widget vẫn hiện) thay vì mất mục.
- Renderer Canvas cần ảnh (icon app) thì hub nạp sẵn bitmap ngoài luồng chính và giữ trong `State`; nguồn icon có cache bộ nhớ trả cùng bitmap nên `State` bằng nhau khi dữ liệu không đổi (ô không vẽ lại vô ích); đừng tự giữ bitmap cũ (đổi kiểu icon sẽ không cập nhật). Bản xem trước của bảng chọn vẽ khung xương, không lộ app thật.

## PK — trang chi tiết bảng chọn theo iOS 26, khung xem trước tự nghiêng (2026-12-02, đọc code). Plan: [../plans/PK-picker-detail-ios26.md](../plans/PK-picker-detail-ios26.md)

- **Biết "đang có ngón tay" mà không giành cử chỉ:** `pointerInput` đọc `awaitPointerEvent(PointerEventPass.Initial)` và không tiêu thụ; cha thấy sự kiện trước con nên pager, kéo PG2, bấm của con vẫn chạy như cũ.
- **Hiệu ứng phải tắt trước một cử chỉ thì canh theo mốc của cử chỉ đó:** về phẳng trong `min(180 ms, longPressTimeout)` để lúc PG2 "arm" (đủ `longPressTimeout`) thẻ đã phẳng, `localToRoot` của điểm chạm không lệch vì phép xoay.
- Hoạt ảnh trang trí tôn trọng "Thang thời lượng hoạt ảnh = Tắt" (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`): đứng yên.

## CK — Đồng hồ kiểu iOS (2026-12-02, đọc code). Plan: [../plans/CK-clock-faces.md](../plans/CK-clock-faces.md)

- **Kiểu = `WidgetKind` mới, nhóm = `WidgetKind.family`.** Không đổi schema (`className` mới), cấu hình riêng theo id widget như Thời tiết. Bảng chọn gom trang theo nhóm (`familyVariants`), bảng của ngăn xếp hiện mỗi nhóm một ô. Thêm kiểu mới chỉ là thêm mục vào nhóm + một nhánh `when` ở các chỗ đầy đủ (`WidgetRenderers.create`, `StackRelevance`, `onWidgetTapped`, tiêu đề / mô tả / tên của bảng chọn).
- **Tên thành phố offline:** `java.time.ZoneId.getAvailableZoneIds()` lọc `Vùng/Thành_phố`, bỏ bí danh bằng ICU `TimeZone.getCanonicalID` (không bỏ thì có "ACT" = Sydney), tên theo ngôn ngữ máy từ `TimeZoneNames.getExemplarLocationName`; mã 3 chữ lấy từ tên TIẾNG ANH để ổn định giữa các ngôn ngữ.
- **Nền đặc riêng cho một loại widget:** `WidgetRenderer.cardColor()` (null = thẻ kính chung); ô widget và bản xem trước của bảng chọn cùng đọc nên luôn đồng nhất. Đồng hồ rồi Screen Time bỏ luật nền kính (chủ dự án 2026-12-02: kính làm widget trông không ra iOS; Lịch sẽ theo). Nền đặc thì tắt bóng chữ (`newWidgetTextPaint(shadow = false)`): bóng chỉ để chữ trắng đọc được trên kính, trên nền đặc thành quầng mờ.
- **Bỏ một kiểu khỏi bảng chọn mà không làm mất widget đã đặt:** gỡ khỏi danh sách trang (`familyVariants`) nhưng giữ cỡ trong `WidgetKind.sizes` (hàng có cỡ ngoài danh sách bị bỏ khi đọc); đổi cả bộ mặc định đang dùng kiểu đó (`TodayWidget.DEFAULT`).
- **Kim giây không cần nhịp mỗi giây cho cả màn:** renderer báo `ticksEverySecond()`, ô widget chạy vòng giây trong `repeatOnLifecycle(STARTED)`; renderer giữ khóa bố cục (cỡ, phút, ngôn ngữ, thành phố) và chỉ dựng lại kim giây khi khóa không đổi, vì `prepare` lúc này chạy 60 lần một phút.
- Đổi quyết định giữa chừng (kim giây: có → bỏ → có) thì sửa cả plan (Goal, quyết định, thiết kế, kịch bản kiểm, rủi ro) trước khi code, ghi giờ đổi.

## CM — Lịch theo ảnh mẫu iOS (2026-12-02, đọc code). Plan: [../plans/CM-calendar-ios.md](../plans/CM-calendar-ios.md)

- **Âm lịch offline:** `android.icu.util.ChineseCalendar` + `DateFormat.getInstanceForSkeleton(lịch, "Md", locale)` cho đúng cách viết từng ngôn ngữ (vi "24/10", zh "十月廿四"). ICU tính theo giờ Trung Quốc: lấy giữa trưa của ngày để không trượt sang ngày bên cạnh; âm lịch Việt / Hàn có thể lệch 1 ngày ở vài năm hiếm.
- **Sự kiện hôm nay:** `CalendarContract.Instances.query` với khoảng rộng hơn một ngày mỗi phía, rồi lọc lại: sự kiện CẢ NGÀY lưu theo nửa đêm UTC nên so ngày theo UTC; sự kiện có giờ thì `end > bây giờ && begin < hết hôm nay`; bỏ lịch tắt hiện (`VISIBLE`), đã hủy, đã từ chối. Lịch đổi thì `ContentObserver` trên `CalendarContract.CONTENT_URI`.
- **Xin quyền đúng chỗ:** chỉ widget đang vẽ sự kiện mới xin quyền khi chạm (renderer báo id qua `bindItem` → hub `showsEvents`); widget cùng loại cỡ khác vẫn mở app Lịch như cũ.

## WC — việc vặt widget / bảng chọn (2026-12-02, chủ dự án kiểm). Plan: [../plans/WC-widget-chores.md](../plans/WC-widget-chores.md)

- (W4, **đọc code**) **"Đang ẩn" có thể là tình cờ của một ngưỡng, không phải luật.** Thẻ "App gần đây" ở Today không nhãn chỉ vì ô trong thẻ 4 × 2 nhỏ nên `GridMetrics` tự ẩn nhãn (dưới `LABEL_MIN_SCALE`); thẻ 2 × 2 trên Home ô to nên còn nhãn, và đổi cỡ chữ nhãn (W7) sẽ làm nhãn hiện lại ở Today. Muốn ẩn hẳn thì đo với `showLabels = false`, đừng dựa ngưỡng tự ẩn.
- (W1, **đọc code**) Nút đóng tự vẽ trong nội dung `DsBottomSheetLayer` gọi `LocalDsSheetClose.current` (trượt xuống rồi mới `onDismiss`), không tự đặt state cho sheet rời composition (biến mất đột ngột).
- (W3, **đọc code**) Ảnh tĩnh cho renderer Canvas: đi qua cache giải mã sẵn có (`PhotoBitmapCache`, id giả âm `DEFAULT_MEDIA_ID`) để giải mã ngoài luồng chính và được `WidgetTicker.tickNow()` vẽ lại, thay vì giải mã trong `prepare`. Renderer kéo bitmap theo HAI trục riêng (`setScale(w / bw, h / bh)`) nên bitmap phải cắt đúng tỉ lệ widget trước.
- (W3, chủ dự án) Bản xem trước không còn dòng hướng dẫn thì hỏi quyền ở lúc THÊM widget (thả kéo: chờ ảnh kéo hạ cánh ~350 ms; nút "Thêm": ngay), dùng hộp xin quyền của app như khi chạm widget.
- (W5, **đọc code**) Đổi một mục trong bộ mặc định (`TodayWidget.DEFAULT`) sang loại khác thì cấp id MỚI: cấu hình lưu theo id (vd `clock_cities`) của loại cũ còn sót sẽ không dính vào loại mới.
