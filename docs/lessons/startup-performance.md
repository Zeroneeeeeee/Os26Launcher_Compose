# Bài học: Khởi động và đo hiệu năng

Nằm trong bộ bài học của dự án (mục lục: [README.md](README.md); quy ước chung: [../AGENTS.md](../AGENTS.md)). Nội dung: Số đo nạp danh sách app, cold start, cache nhãn, bản debug so với release, R8.
Mỗi mục giữ nguyên ngày, nhãn nguồn (đo được / đọc code / đọc tài liệu / suy luận chưa kiểm chứng) và thẻ mốc như lúc ghi; xếp theo thứ tự thời gian. Plan và knowledgement gốc của mốc nằm ở [../plans/](../plans) và [../knowledgements/](../knowledgements) (tên file bắt đầu bằng thẻ mốc, vd `GL-glass-pass.md`). Bài học mới: điều phối thêm vào cuối file này.

## Nạp danh sách app: đo chi tiết sau khi chia nhỏ (M3 Task 1, 2026-10-26, Live 4, 87 app)

- Tách lần nạp (trước đó M2 chỉ đo gộp): `getActivityList`=32–47ms · đọc nhãn (tuần tự)=601ms ·
  sắp xếp (`Collator`)=4–7ms. Đọc nhãn chiếm phần lớn thời gian — đúng mục tiêu của Task 1.
- Thử `Semaphore` giới hạn số coroutine đọc nhãn song song, đo `readLabels` nhiều lần: tuần tự 601ms
  · Semaphore(8)=504ms · Semaphore(4)=843ms (có app nền, nhiễu) · Semaphore(16)=489ms. Đo lại sau khi
  đóng app nền (điều kiện sạch): Semaphore(4)=456ms · Semaphore(8)=458ms — gần như giống nhau, chênh
  lệch lần đo trước là nhiễu máy, không phải do số luồng.
- **Không đạt mục tiêu giảm ≥50% ms/app** (chỉ giảm ~24% ở điều kiện sạch: ~6,9ms/app → ~5,3ms/app) —
  nghi vấn (suy luận chưa kiểm chứng): đọc nhãn (`ApplicationInfo.loadLabel`) có khoá nội bộ dùng
  chung trong framework/`AssetManager`, nên tăng số coroutine song song không tăng thông lượng tuyến
  tính như một lệnh IPC thuần túy.
- **Chọn `LABEL_CONCURRENCY = 8`** (khuyến nghị gốc của plan): hiệu năng tương đương 4 trên Live 4 (87
  app), nhưng an toàn hơn khi mở rộng sang máy nhiều app hơn.
- **Dự đoán cho Oppo A3x 344 app — đã sửa 2026-10-27, con số 1,8 giây trước đó là quá lạc quan.**
  Phép ngoại suy cũ áp ms/app của Live 4 cho Oppo, nhưng hai máy có chi phí mỗi app khác nhau rõ rệt:
  Live 4 **6,9 ms/app** tuần tự, Oppo **23 ms/app** (7,9 s ÷ 344, đo ở M2) — Oppo đắt gấp ~3,3 lần dù
  CPU mạnh hơn, chưa rõ vì sao (app nhiều hơn và nặng hơn? lớp ColorOS?). Hai cách ngoại suy cho hai
  đáp số rất khác: áp ms/app của Live 4 → ~1,8 s; áp mức giảm 24% lên chính Oppo → 23 × 0,76 × 344
  ≈ **6,0 s**. Khoảng thật nằm giữa 1,8 và 6,0 giây. **Chưa đo được**, nên cold start coi như CHƯA
  giải quyết cho máy nhiều app. Có Oppo thì đo ngay — đây là đầu vào của task phụ cache nhãn sau M6.

## P1 — cold start Oppo A3x: số đo (2026-11-05, APK debug, 345 activity, 5 lượt sau một lượt khởi động)

- **Đo được, mốc tính từ lúc tiến trình bắt đầu, sau `am force-stop` (không phải sau khi khởi động lại máy, nên tệp có thể đã nằm trong cache hệ thống):** `am start -W` TotalTime 1195–1260 ms; bắt đầu nạp ~800 ms; `getActivityList` xong ~940 ms; đọc nhãn xong 6271–6423 ms; sắp xếp ~25 ms; có trang để vẽ 6466–6608 ms.
- **Đọc nhãn chiếm ~5.4 giây, khoảng 84% thời gian tới lúc có lưới (~15.7 ms/app).** Từ lúc cửa sổ hiện tới lúc có lưới, người dùng nhìn màn trống ~5.3 giây. Đáp câu hỏi còn mở ở mục "Nạp danh sách app" (khoảng 1,8–6,0 giây): nằm sát đầu trên.
- Lượt đầu sau khi cài chậm hơn ~0.5 giây (7059 ms), không tính.
- Cách đo: thêm `Log` với `SystemClock.uptimeMillis() - Process.getStartUptimeMillis()` trong worktree tạm, không commit.

## LC — cache nhãn app: bài học (2026-11-05, Oppo A3x + Vsmart Live 4, APK debug)

- **Đo được, tới lúc có trang để vẽ:** Oppo `main` 6212–6545 ms, cache ấm 1565–1648 ms, không cache 6414–6417 ms; Live 4 `main` 1528–1642 ms, cache ấm 1141–1184 ms, không cache 1745 ms (một lượt). Mục tiêu trung vị 1500 ms trên Oppo trượt khoảng 80 ms; phần ~1.6 giây còn lại chưa tách giai đoạn, nên nút cổ chai kế tiếp chưa biết.
- **"Khóa luôn từ hệ thống, cache chỉ trả lời nhãn":** tránh cả lớp lỗi app ma và phát hai lần. Nên dùng lại kiểu này cho cache khác.
- **`sourceDir` là dấu vân tay rẻ:** đổi mỗi lần cài trên Android 11 và 14 (đo được với APK của mình), không cần IPC thêm. App hệ thống cập nhật qua store nằm dưới `/data/app/` (46 gói trên Oppo, 31 trên Live 4). Cập nhật thật qua store chưa đo, chỉ suy luận.
- **Script Git Bash đừng gọi `cmd.exe //c` khi đặt `MSYS_NO_PATHCONV=1`:** `//c` không được đổi nên `cmd` mở dấu nhắc rồi treo im lặng. Build Gradle thì chạy bằng PowerShell.
- **`adb` trong vòng lặp `while read` ăn mất stdin:** vòng lặp dừng sau lần đầu mà không báo lỗi. Dùng `for`, hoặc `adb ... < /dev/null`, rồi đọc lại trạng thái sau khi đổi.
- **Hai APK cùng kích thước không có nghĩa là cùng bản:** so hash và tìm tên lớp trong dex trước khi đo.
- **"Có trang để vẽ" không phải "người dùng thấy xong" (đo được, Oppo, 4 lượt, cache ấm, mốc từ lúc tiến trình bắt đầu):** có trang 1559–1610 ms, nhãn vẽ xong 1744–1792 ms, icon đầu 1761–1805 ms, icon cuối 2407–2450 ms (22 icon). Chủ dự án bấm giờ bằng mắt được ~3 giây; số đó gồm cả thời gian trước khi tiến trình chạy, nên hai số khớp nhau. Đo thời gian khởi động thì phải log ở `onDraw`, không dừng ở trạng thái. Sau nhãn, phần lớn nhất còn lại là ~800 ms trước khi bắt đầu nạp và ~650 ms nạp icon.
- **Live 4 quay màn hình được:** từ lúc bắt đầu mở tới khi lưới hiện ~1.6–1.75 giây (`screenrecord`, 4 lượt; một lượt còn thay đổi nhỏ tới 3.0 giây).

## Đừng đo khởi động trên bản debug (tách từ «B1, CL, IC và bài học đo bản debug (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **Bài học lớn: đừng đo thời gian khởi động trên bản debug rồi nói là cái người dùng thấy.** Cùng mã, Oppo A3x: icon cuối vẽ xong 2822 ms (debug) so với 637 ms (release), gấp ~4,4 lần; mở cửa sổ ~1250 ms so với ~410 ms. Bản debug `debuggable` và `dexopt status=run-from-apk`; `cmd package compile -m speed -f` lên bản debug chỉ đạt `verify`. Muốn thử biên dịch trước phải dựng bản release (`assembleRelease`, `zipalign`, `apksigner` bằng `~/.android/debug.keystore`, cài `adb install -r -d`). Cấu hình release hiện `optimization.enable = false` (R8 tắt) và chưa có baseline profile. IC trên release vẫn tiết kiệm ~140 ms (22%).

## RB — số đo bản release (tách từ «RB và G3a — bản release R8 và danh bạ trong tìm kiếm (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **RB — số đo (đo được, Oppo, `am start -W` tới khung đầu, trung vị 5 lượt):** debug 1198 ms · release không R8 422-471 ms · release R8 + profile 405-409 ms; APK 11,2 MB (debug) / 7,96 MB / 2,75 MB. Khác biệt lớn là debug so với release; R8 + profile thêm 15-65 ms và giảm ~65% kích thước.

## RB — kiểm keep rule bằng file (tách từ «RB và G3a — bản release R8 và danh bạ trong tìm kiếm (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **Kiểm keep rule bằng file, không bằng trí nhớ:** `app\build\outputs\mapping\release\configuration.txt` (cấu hình cuối), `seeds.txt` (được giữ), `usage.txt` (bị gỡ). Thư viện kính không mang keep rule cho JNI.

## RB — profileinstaller (tách từ «RB và G3a — bản release R8 và danh bạ trong tìm kiếm (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **`androidx.profileinstaller` thường có sẵn gián tiếp** (1.4.0 qua `activity`): kiểm bằng `dependencyInsight` trước khi thêm.

## RB — đo khởi động lạnh khi là launcher mặc định (tách từ «RB và G3a — bản release R8 và danh bạ trong tìm kiếm (2026-11-09, Oppo A3x + Vsmart Live 4)»)

- **Đo khởi động lạnh khi app là launcher mặc định:** mở app khác lên trên rồi mới `force-stop`; `force-stop` khi Home đang ở trên làm hệ thống tự mở lại Home và lượt đo không còn lạnh.

## FX1, FX4 — ảnh nền lớn, chỉ mục tìm kiếm (2026-11-11, Vsmart Live 4, bản debug)

- **`BitmapRegionDecoder` giải mã vùng giữa của ảnh lớn mà không cấp phát cả ảnh** (đo được, 2026-11-11): JPEG 12000x3000 nạp trong ~120 ms, bitmap 1080x2340 = 10,1 MB. Ảnh dọc/ngang 12 MP giữ trong RAM 72 → 35-37 MB Native, Graphics 91 → 52 MB so với bản `b1af810`.
- **Chuẩn hóa tìm kiếm** (đo được, 2026-11-11): với 2000 danh bạ một lần dựng cả chỉ mục ~114 ms (0,05 ms/nhãn), thấp hơn nhiều so với ngoại suy 0,2 ms/nhãn của M8d (Oppo); dựng riêng nguồn danh bạ ~9-15 ms sau khi chuẩn hóa một lượt.
- **"Chưa dựng gì trước khi người dùng cần" kiểm bằng log, không bằng `TotalTime` của bản debug** (đọc code, 2026-11-11): log đo tạm ghi vào tag riêng và gỡ bằng grep dấu; số đo debug không nói thay trải nghiệm người dùng.

## FX5 — cache icon (2026-11-11, Vsmart Live 4)

- **Cache RAM của launcher không phải nơi giữ bộ nhớ chính** (FX5, đo được, 2026-11-11): `evictAll` 10 MB của `IconCache` ở nền chỉ giảm Native Heap ~1 MB vì map bitmap của view giữ cùng các bitmap. Đừng thêm trim cho cache khi chủ sở hữu thật là view.
- **`IconDiskCache.trim` chỉ chạy khi ghi** (FX5, đo được, 2026-11-11): thư mục có thể vượt trần lúc nghỉ; LRU theo lần đọc bảo vệ từ phiên sau, không bảo vệ trong phiên làm vượt trần.

## RN — đổi tên app (2026-11-13, Vsmart Live 4). Nguồn: [knowledgements/RN-rename-apps.md](../knowledgements/RN-rename-apps.md)

- Thêm một nguồn vào đường nạp `apps` bằng `combine` và một file DataStore riêng: `labels#1` (đọc file) xong trước `loaded#1` (nạp từ hệ thống) 73–131 ms, `apps#1` chỉ sau `loaded#1` 13–31 ms gồm cả phép sắp; một lần phát `apps` mỗi lần khởi động (đo được, Live 4, debug, 6 lần, 0 tên riêng, 2026-11-13). Chưa đo với nhiều tên riêng và trên Oppo.
- **Build sạch lần đầu trong worktree mới mất 6 phút 32 giây** (`assembleDebug`, máy dev Windows, 2026-11-13, đo được; AGENTS.md ghi "chưa đo"); các lần build tăng dần sau đó 43 giây đến 4 phút 09 giây tùy file đổi (đo được).

## PG4 G3 — đo lướt trang Home Compose: bản `perf` so với bản debug (2026-11-23, Oppo PKD130 + Vsmart Live 4). Nguồn: [plans/PG4-home-perf-and-device-checks.md](../plans/PG4-home-perf-and-device-checks.md)

- **(2026-11-23, đo được) Đừng đánh giá độ mượt của Compose trên bản debug.** Cùng kịch bản lướt trang trên Oppo PKD130: bản debug Janky 36 %, p50 26 ms, p95 106 ms; bản `perf` (cấu hình release: R8 + baseline profile, không debuggable) Janky 0,9–1,3 %, p95 12–13 ms. Cảm giác "Home giật" khi dùng bản debug hằng ngày là do bản debug, không phải kính. Đo bằng bản `perf` (`.\gradlew.bat installPerf`) và `tools/perf/measure-home.ps1`.
- **(2026-11-23, đo được) Kính trên Home trong ngưỡng.** Oppo: kính thật của dock / widget tốn Janky +0,5–0,8 điểm, p95 +1,3–2,3 ms so với bỏ hết kính; kính mờ tĩnh (PG3) và widget gần như không tốn. Live 4 (API 30, không kính thật): kính mờ tĩnh của dock, widget, card, ô thư mục không tốn đo được.
- **(2026-11-23, đo được) Script đo:** `powershell -File ... -Configs a,b,c` truyền MỘT chuỗi "a,b,c" (không tách mảng như khi gọi trong PowerShell) — script phải tự tách. Sau `am force-stop`, app chưa là launcher mặc định thì hộp hỏi "đặt làm mặc định" hiện mỗi lần mở Home và che kịch bản: đặt trước bằng `adb shell cmd package set-home-activity gambi.global.os26launcher/.ui.home.HomeActivity`.
- **(2026-11-23, đọc code) Build type mới dựng bằng `initWith(release)` không có thư mục nguồn `src/release/`:** thứ chỉ nằm ở đó (vd `ContactsModule`) phải có bản ở `src/<buildType>/`, không thì Hilt báo `MissingBinding` lúc `hiltJavaCompile<BuildType>`.

## SW — vuốt trang Home mượt hơn (2026-11-25, Oppo PKD130 15 trang 120 Hz + Vsmart Live 4 4 trang). Nguồn: [plans/SW-home-swipe-smoothness.md](../plans/SW-home-swipe-smoothness.md)

- **(2026-11-25, đo được) Janky trung bình che cú khựng; đếm khung > 33 ms và log từng khung chậm.** `Window.addOnFrameMetricsAvailableListener` (luồng riêng) kèm ngữ cảnh ("vừa dựng trang nào") chỉ ra ngay: ở bản `perf`, khung > 33 ms gần như luôn trùng lúc pager dựng một trang mới (Oppo 95/99 khung).
- **(2026-11-25, đo được) Dựng sẵn mọi trang của pager có lợi khi ít trang, có hại khi nhiều trang.** Live 4 (4 trang): Janky 1,05 → 0,02 %; Oppo (15 trang): 2,35 → 2,99–3,56 %, kể cả khi trang ngoài màn không vẽ (`drawWithContent { if (onScreen) drawContent() }` đỡ một phần): mỗi khung cuộn pager vẫn đặt chỗ mọi trang đã dựng. Chốt: dựng sẵn hết khi ≤ 5 trang, còn lại 1 trang mỗi bên.
- **(2026-11-25, đọc code) `staticCompositionLocalOf` đổi giá trị = dựng lại CẢ cây con.** Pager Home đổi `LocalDsBackdrop` theo trang đang hiện: static thì mỗi lần trang trượt vào màn dựng lại cả trang 24 icon. Giá trị hay đổi dùng `compositionLocalOf`.
- **(2026-11-25, đo được) Vừa cài APK thì máy yếu còn biên dịch nền (theo `.dm` / baseline profile) vài phút: số đo xấu đi ở MỌI cấu hình** (Live 4: 6–10 % so 0–1 %). Trước khi đo: `adb shell cmd package compile -m speed-profile -f <pkg>` (script làm sẵn, `-Compile`). Dấu hiệu nhận ra: cả cấu hình "như cũ" cũng xấu đi.
- **(2026-11-25, đo được) Hai máy đo song song:** `installPerf` cài lên mọi máy đang cắm; mỗi cửa sổ PowerShell chạy script với `-Serial <serial>` (lấy từ `adb devices`).

## HW — Cài đặt → "Trải nghiệm" khựng và đen màn (2026-11-26, Samsung A17 Android 16, bản `perf`)

- **(đo được) Nguyên nhân: `HomeActivity` dựng mới mỗi lần mở từ Cài đặt (task riêng) và giải mã lại ảnh nền từ đĩa ~550 ms.** Suốt lúc đó lưới hiện trên nền tối; ảnh nền tới thì thêm một khung ~500 ms, bản mờ của kính (`BlurredBackdropCache`, khóa theo đúng đối tượng bitmap) dựng lại thêm ~330 ms và một khung giật nữa. Hộp thoại "Đặt làm màn hình chính" mở ngay ở `onResume` vẽ khung đầu của cửa sổ riêng chồng lên lúc Home dựng (draw 143 ms `postAndWait`, một khung ~260 ms).
- **(đo được) Sửa:** `BackdropRepository.loadHomeBackdrop` giữ ảnh nền cỡ Home trong RAM (một ô, khóa = phiên bản nền + cỡ; trúng thì trả không treo nên có ảnh trước khung đầu); `HomeWarmup` giải mã sẵn + `blurCache.prewarm` khi trang chủ Cài đặt resume; hộp thoại hỏi launcher hoãn 800 ms. Sau sửa: ảnh nền có ở +70 ms (trước +600 ms), bản mờ trúng cache ngay lần xin đầu; khung nặng nhất trên main thread 271 → 138 ms, khung của hộp thoại rời khỏi lúc dựng (46 ms, sau ~1,1 s). So A/B: `adb shell setprop debug.os26.perf noHomeWarmup`.
- **(đo được) Còn lại:** khung dựng Home đầu (~140 ms, 5 trang dựng sẵn) và 2 khung ~90 ms khi 121 icon về rải rác (lần mở đầu của tiến trình, `IconCache` RAM còn trống). Cửa sổ khởi động (splash màu nền) ~150 ms là của hệ thống: Home mở ở task khác Cài đặt.
- **(đo được) Cách đo nhanh không cần công cụ Perfetto:** `adb shell "atrace -b 32768 -t 4 -a <pkg> gfx view am wm dalvik sched res > /data/local/tmp/tr.txt &"`, bấm nút, kéo file về rồi gom slice `B|E` của main thread theo độ sâu (thấy ngay `Recomposer:recompose`, `measureAndLayout`, cửa sổ thứ hai `VRI[...]@...`). `SwFrame total` cộng cả thời gian chờ từ vsync nên một lần main thread bị chặn hiện thành nhiều khung "chậm" chồng nhau.
- **(đo được) Máy test có khóa màn bảo mật:** hết 2 phút màn tắt là `input tap` rơi vào màn khóa, log trống. Đánh thức (`input keyevent KEYCODE_WAKEUP`) trước mỗi lượt và kiểm `dumpsys window | grep isKeyguardShowing`.
- **(đo được, vòng 2) "Đen màn" còn lại là cửa sổ khởi động của hệ thống + khung đầu bị che, không phải ảnh nền.** Home mở ở task khác Cài đặt nên hệ thống chèn cửa sổ khởi động (splash màu nền tối) tới khi Home vẽ khung đầu: ~150 ms bản `perf`, ~600 ms bản debug. `android:windowDisablePreview` trên theme của `HomeActivity` (`Theme.Os26Launcher.Home`) bỏ hẳn nó (`ActivityRecord.validateStartingWindowTheme`; vẫn hiện khi mở từ launcher/Gần đây): Cài đặt ở lại trên màn tới khi Home vẽ xong. Kèm theo: không che khung đầu khi cờ Onboarding đã đọc trong process (`AppStateRepository.cachedOnboardingDone`), gắn ảnh nền đã cache ngay trong `onCreate` (`HomeViewModel.primeBackdrop`).
- **(đo được, vòng 2) Dựng sẵn 5 trang ngay khung đầu là phần khựng lớn nhất còn lại.** Home dựng mới chỉ dựng trang hiện + 1 mỗi bên, 1,2 s sau khi có lưới mới tăng dần (mỗi 250 ms một trang mỗi bên) tới số của SW. Bản `perf` A17: khung nặng nhất 271 → ~100 ms, không còn cửa sổ khởi động.
- **(đo được) Đừng nhận xét "vẫn khựng" trên bản debug cài từ Android Studio:** cùng code, bản debug có khung 1–1,5 s (recompose ~400 ms + `measureAndLayout` ~570 ms mỗi khung), bản `perf` ~100 ms. Kiểm cờ gói: `dumpsys package <pkg> | grep pkgFlags` (`DEBUGGABLE TEST_ONLY` = cài từ Studio).
- **(chưa đo) Icon hiện từng cái khi Home dựng mới:** mỗi ô tự nạp icon (`produceState`) sau khung đầu nên icon tới lần lượt, dù cache RAM (`IconCache`) đã có. Sửa (2026-11-26): `HomeIcons.cached` tra đồng bộ cache RAM (`IconLoader.peek`, không đọc đĩa, chưa biết chắc kiểu/icon riêng thì null); `HomeScreen` ẩn lớp Home tới khi đủ icon màn đầu (trang hiện + dock + icon nhỏ trong thư mục, tối đa 700 ms) rồi hiện một lần; `HomeWarmup` nhớ danh sách icon màn đầu (SharedPreferences `home_warmup`) và nạp sẵn vào RAM khi đang ở Cài đặt (chờ danh sách app nạp xong trước: khóa cache gồm `sourceDir`).
- **(chưa đo) HH, màn "hello" viết tay (nét vẽ dần theo `HELLO_PATH`, nền ảnh nền mờ) khi bấm "Trải nghiệm" / "Khám phá ›":** `HomeEntry` gắn `EXTRA_HELLO`, `HomeActivity` phủ `HomeHello` (nền `ds_bg_base`, chặn chạm, trên cả hộp thoại) tới khi `HomeScreen.onHomeShown` (icon màn đầu xong + ảnh nền hết Loading); hiện tối thiểu 2,4 s, tối đa 3,8 s, rồi mờ đi 500 ms. Mở Home bằng nút Home / Gần đây không chào.
- **(chưa đo) HH bị giật (2026-11-26, bản debug):** màn chào chạy cùng lúc Home dựng trên main thread (khung 1–1,5 s ở debug, ~100 ms ở `perf`), nên chuyển động Compose (Canvas + Animatable) đứng theo. Sửa: nét viết là `AnimatedVectorDrawable` (`avd_hello.xml`, trimPathEnd) trong ImageView, chạy trên RenderThread; nền là bản mờ dựng sẵn (`FrostedWallpaperImage`), không `Modifier.blur` mỗi khung; lớp Home alpha 0 (HWUI bỏ qua) tới khi chữ viết xong. Bài học: hiệu ứng chạy song song với việc dựng nặng phải nằm ngoài main thread (AVD / RenderNodeAnimator).
- **(đo được, A17 bản debug 2026-11-26) HH vòng 3:** bấm "Try it" → màn chào hiện sau ~230 ms (khung đầu CHỈ có màn chào: `homeComposeAllowed`, Home dựng từ khung 3). Khi có màn chào, Home dựng sẵn mọi trang ngay (`prebuildAllAtStart`), không tăng dần: tăng dần thì khung dựng trang (356–806 ms) rơi đúng lúc mờ đi. Màn chào chỉ mờ đi khi main thread rảnh (6 khung liền ≤ 34 ms, tối đa 5 s): Home "đủ" rồi mà icon các trang khác còn về, dựng lại hàng loạt ô (khung tới ~1 s). Bản debug mờ đi sau ~3,0–3,5 s, lúc mờ các khung đều ~15 ms. Nền màn chào dùng bộ đệm mờ riêng (`HelloBlur`, bán kính 10 trên bản 25 %), làm nóng ở Cài đặt: bản mờ của kính theo "Độ mờ" gần như vẫn nét.
- **(chủ dự án kiểm 2026-11-30, ST Task 1) Mọi đường mở Home dựng mới phải làm nóng trước (HW):** Hero Card được làm nóng ở `SettingsActivity.onResume`, nhưng mở app từ icon lần đầu thì Cài đặt bị Onboarding che ngay, trang chủ Cài đặt không resume → nút cuối Onboarding mở Home trên nền tối (màn chào nền `ds_bg_base`, ảnh nền chỉ hiện sau khi viết xong "hello"). Sửa: `OnboardingActivity` gọi `HomeWarmup.warmAfterNextFrame` khi tới bước 0.5. Thêm đường vào Home mới thì kiểm đường đó có chạy làm nóng không.

## PF — cuộn Home / mở Today, Thư viện trên Live 4 (2026-12-03, chủ dự án đo 10 phiên, có so app mẫu cùng phiên). Nguồn: [plans/PF-home-scroll-perf.md](../plans/PF-home-scroll-perf.md)

- **Đếm khung chậm theo LÚC NÀO (log `SwFrame`: `scrolling`, `page`) trước khi đoán:** 74 % khung chậm xảy ra lúc KHÔNG vuốt, dồn ở trang nhiều widget → nguồn là thứ vẽ lại khi đứng yên (kim giây, chấm ngăn xếp, trang trôi về), không phải bản thân cú vuốt.
- **Một nhịp nhỏ vẽ lại cả cửa sổ.** Widget nền đặc vẽ vào hardware layer (`graphicsLayer { compositingStrategy = Offscreen }`): HWUI giữ ảnh lớp giữa các khung, nhịp của widget khác / hoạt ảnh xung quanh không phát lại lệnh vẽ của nó (khung chậm lúc đứng yên ở trang nhiều widget giảm ~60 %). Không áp cho bề mặt kính (kính lấy mẫu nền đổi theo vị trí).
- **Vòng `do { withFrameNanos } while (isAnimating())` luôn vẽ THÊM một khung** sau mỗi lần cập nhật dù không có hiệu ứng: đo `idle` 20 khung / 10 s (2 khung mỗi nhịp kim giây, p50 14–17 ms) → `while` thường: 10 khung, p50 6 ms.
- **Nhịp của widget chỉ cho trang đang hiện** (`LocalWidgetLive`), không cho trang dựng sẵn ngoài màn; kim giây mọi ô dùng chung một `SharedFlow` (`SecondTicker`) để đổi trong cùng một khung. Kim giây chạy cả lúc vuốt như app mẫu thì khung chậm dồn sang lúc vuốt qua trang nhiều đồng hồ → chủ dự án chọn: kim đứng chỉ khi ngón tay đang kéo (`collectIsDraggedAsState`).
- **Đọc tiến độ vuốt trong `drawWithContent` của khung ngoài = vẽ lại khung đó mỗi khung vuốt.** Chỉ cần ẩn / hiện thì đọc `derivedStateOf { progress > 0 }`.
- Dưới API 31, khung chậm lúc mở / đóng Today / Thư viện là chờ GPU (`swap` 10–27 ms, các pha CPU nhỏ); cú khựng > 33 ms do kính mờ tĩnh của thẻ / ô (tắt nó: 16 → 4, 37 → 19). Chủ dự án giữ kính (backlog B43).
- Phương pháp đo: xem `AGENTS.md` "Đo hiệu năng" (so app mẫu cùng phiên bằng `ref:`, trạng thái máy làm số lệch 2–4 lần).
