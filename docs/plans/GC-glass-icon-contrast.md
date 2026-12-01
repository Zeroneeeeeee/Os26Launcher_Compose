# GC — Icon kiểu Kính: glyph nổi rõ, giữ nguyên tấm kính — Implementation Plan

> Làm theo `docs/AGENTS.md` và `docs/Workflow.md`: plan được duyệt rồi mới code. Code từng Task, báo cáo, chờ chủ dự án xác nhận mới tick và sang Task sau. Không có test tự động. Phiên claude.ai qua VM **không build được**: chủ dự án chạy `.\gradlew.bat assembleDebug lintDebug installDebug` và gửi lỗi. Phiên Claude Code trên máy Windows build được. Lệnh viết cho CMD/PowerShell.

**Bắt đầu:** 2026-11-30 · **Plan duyệt:** 2026-11-30 (chủ dự án: "xử lý lại cái icon theo plan này"; Q1–Q4 chưa trả lời riêng, làm theo khuyến nghị) · **Bổ sung Task 2:** 2026-11-30 (chủ dự án: "Thêm vào plan"), Q5–Q8 duyệt 2026-11-30 ("Duyệt, code Task 2") · **Bổ sung Task 2b:** 2026-12-01 (chủ dự án: "Add option A"), Q10 = (b) 2026-12-01
**Trạng thái:** Task 1, Task 2, Task 2b code xong (build xanh). Task 3 đang chỉnh bằng mắt
**Nhánh:** `master` (HEAD lúc viết plan; chủ dự án chọn nhánh khác thì ghi lại) · **Máy:** Oppo PKD130 (Android 14, đường shader API 33+) + Vsmart Live 4 / máy ảo API 30 (đường không có kính, chỉ có tấm in sẵn trong bitmap) · **Đổi schema Room:** không

**Goal:** Icon app kiểu "Kính" trên Home và dock không còn bị chìm vào nền. Glyph gần trắng, đặc, có bóng tách khỏi tấm. Glyph nhiều màu thành 2–3 mảng xám trắng phân biệt được, không thành một khối trắng tinh. **Tấm kính phía sau giữ nguyên**: shader, blur, lens, vibrancy 1,5, cách lấy mẫu ảnh nền đều không đổi (chủ dự án chốt 2026-11-30). Ngoại lệ (chủ dự án 2026-12-01): độ mờ của kính sau icon luôn hơn kính chung 10 điểm trên thanh "Độ mờ" (Task 2b).
**Architecture:** Chỉ sửa phần bitmap icon do `IconRenderer.glassContent` dựng: đổi hằng số của glyph và bóng đổ, tách riêng hằng cho icon legacy (Task 1). Glyph adaptive đổi từ duotone theo độ sáng sang phân cụm màu OKLab rồi gán mỗi cụm một bậc xám, trong file mới `GlyphToneMapper.kt` (Task 2). Thêm hậu tố phiên bản vào tên file cache đĩa của kiểu Kính để bitmap cũ không bị dùng lại. Task 2b: kính sau icon lấy mẫu một bản ảnh nền mờ riêng (`GlassEnvironment.iconBlurCache`) với độ mờ `blur + 10`, thay vì bản mờ dùng chung với các bề mặt kính khác.
**Tech Stack:** Kotlin, `ColorMatrixColorFilter`, `BlurMaskFilter`, `Bitmap.getPixels`/`setPixels`. Không thêm dependency.
**Spec:** Chẩn đoán 2026-11-30 (Claude Doc "Chẩn đoán icon kiểu Kính bị chìm", Sheet "Icon kiểu Kính — sửa glyph, giữ backdrop"); `plans/GI-glass-icons.md` (kiểu Kính gốc, repo XML); `BACKLOG.md` D4 (kính sau icon của anh dvha, chưa có docs).

## Hiện trạng (đọc code 2026-11-30)

Icon kiểu Kính trên lưới và dock gồm hai lớp, từ dưới lên:

1. **Tấm kính** (`core/glass/compose/IconGlassShader.kt`, API 33+): lấy mẫu ảnh nền đã làm mờ, khúc xạ ở mép, bão hòa ×1,5, trả về màu đặc (alpha = 1). Trên API 31–32 là ảnh chụp `drawBackdrop` (`IconGlass.kt`). Dưới API 31 không có tấm.
2. **Bitmap icon** (`data/apps/IconRenderer.kt`, `glassContent`, dòng 391–426): lòng ô trắng 8%, bóng đổ, glyph duotone, viền SweepGradient.

Glyph bị chìm do bốn hằng số sau (đọc code, số dòng trước Task 1):

| Hằng số | Dòng | Giá trị | Hệ quả |
|---|---|---|---|
| `GLASS_GLYPH_LO` | 752 | `0xFF8A9099` | Duotone đưa độ sáng gốc vào dải `#8A9099`–`#FFFFFF`. Glyph màu đậm thành xám vừa: đỏ (luma ~0,3) ra ~`#ADB2B8`, xanh dương (~0,11) ra ~`#9AA0A8` |
| `GLASS_GLYPH_ALPHA` | 753 | `0.92f` | Glyph trong suốt 8%, màu tấm xuyên qua |
| `GLASS_GLYPH_SHADE_ALPHA` | 757 | `0.14f` | Nửa dưới glyph phủ thêm đen 14% |
| `GLASS_SHADOW_ALPHA` / `GLASS_SHADOW_BLUR` | 758 / 759 | `0.35f` / `0.035f` | Bóng mỏng, không đủ tách glyph khỏi tấm sáng |

Tương phản ước tính (tính tay, **suy luận chưa kiểm chứng**): glyph `#A5A5A5` trên tấm xám 130 đạt ~1,5:1. Glyph trắng trên cùng tấm đạt ~3,8:1. Ngưỡng WCAG cho thành phần không phải chữ là 3:1.

Bẫy cache (đọc code): `IconLoader.diskName` (dòng 183–198) băm `className|user|size|style|tint|sourceDir|pack|badge|corner`. Không có phần nào đổi khi hằng số vẽ đổi. Vì vậy sau khi cài bản mới, icon đã lưu trên đĩa (`cacheDir/icons-v1-<fingerprint>/`) vẫn là bản cũ, tới khi app cập nhật hoặc đổi kiểu icon.

### Sau Task 1: glyph nhiều màu thành trắng tinh (chủ dự án báo 2026-11-30)

Nguyên nhân (đọc code, tính tay): duotone của Task 1 đưa độ sáng `0..1` vào dải `#E4E7EC`–`#FFFFFF`. Dải này chỉ rộng ~27 mức (228–255), nên mọi màu trong glyph đều ra gần trắng và glyph nhiều màu (chong chóng Google Photos, vòng Chrome) mất ranh giới giữa các mảng. Duotone theo độ sáng còn một giới hạn thứ hai, có từ trước Task 1: hai màu cùng độ sáng (vd đỏ và xanh lá) luôn ra cùng một bậc xám, dải rộng đến đâu cũng vậy.

## Vì sao chọn thiết kế này

- **Vấn đề cần giải:** glyph phải đạt ≥ 3:1 trên tấm kính ở nền tối và trung bình mà không đổi tấm kính. Chủ dự án muốn giữ backdrop liquid glass như hiện tại. Glyph nhiều màu phải còn đọc được các mảng bên trong.
- **Các phương án đã xét (độ sáng glyph so với tấm):**

| Phương án | Cách làm | Ưu | Nhược / rủi ro | Chọn? |
|---|---|---|---|---|
| A. Sửa glyph trong bitmap | Glyph gần trắng, đặc, ít tối nửa dưới, bóng đậm và rộng hơn | Không đụng tấm kính; không tốn thêm khung hình (bitmap dựng một lần rồi cache); có tác dụng trên mọi API | Nền rất sáng (tấm ~200/255) vẫn chỉ ~1,7:1, khi đó chỉ bóng giữ đường viền | **Có** (Task 1) |
| B. Chặn trần độ sáng tấm trong shader (`maxLuma`), hạ bão hòa | Sửa AGSL `ICON_GLASS_AGSL` | Chữa tận gốc ca nền sáng | Đổi backdrop, chủ dự án không muốn; chỉ có tác dụng trên API 33+ | Không (ghi để sau) |
| C. Làm tối ảnh nền ở Home | Lớp đen 15–20% dưới lưới | Rẻ | **Không giúp**: shader trả alpha = 1 và lấy mẫu từ bản mờ riêng, nên lớp tối không chạm tới tấm. Chỉ làm tối vùng nền quanh tấm | Không |

- **Các phương án đã xét (mảng màu bên trong glyph, sau Task 1):**

| Phương án | Cách làm | Ưu | Nhược / rủi ro | Chọn? |
|---|---|---|---|---|
| T1. Duotone dải hẹp (Task 1) | `ColorMatrix` đưa độ sáng vào `#E4E7EC`–`#FFFFFF` | Một lượt vẽ, không `getPixels` | Glyph nhiều màu thành trắng tinh | Giữ cho glyph đơn sắc (1 cụm) |
| T2. Kéo giãn độ sáng từng icon (auto-levels) | Đo min/max độ sáng, đổi hệ số `ColorMatrix` | Vẫn một lượt vẽ | Màu cùng độ sáng vẫn trùng; dải đích vẫn hẹp nên vẫn gần trắng | Không |
| T3. Lượng tử độ sáng thành 3 bậc | Từng điểm ảnh | Mảng rõ | Màu cùng độ sáng vẫn trùng (đỏ / xanh lá) | Không |
| T4. Phân cụm màu OKLab, mỗi cụm một bậc xám | k-means trên mẫu nhỏ, tô lại từng điểm | Phân biệt được màu cùng độ sáng; mảng xám rõ; glyph đơn sắc giữ như Task 1 | `getPixels` toàn ảnh (khác G2b Review Focus 6, xem Q8); dải chuyển màu có thể ra vạch | **Có** (Task 2) |
| T5. Trắng với độ trong khác nhau (giống iOS 26 Clear) | Mỗi cụm trắng, alpha 100% / 70% / 45% | Giống iOS | Màu tấm xuyên qua, giảm tương phản, ngược mục tiêu GC | Không |

- **Vì sao chọn A + T4:** đúng ràng buộc giữ backdrop. Glyph trắng là cách iOS 26 làm ở chế độ Clear (ảnh chủ dự án gửi 2026-11-30, **đọc ảnh**). T4 là phương án duy nhất trong bảng tách được hai màu cùng độ sáng.
- **Tương phản các bậc xám của T4** (tính tay, **suy luận chưa kiểm chứng**), trên tấm xám 130: `#FFFFFF` ~3,8:1, `#D8DCE2` ~2,8:1, `#C8CDD4` ~2,4:1, `#AEB4BD` ~1,8:1. Giữa các mảng với nhau: `#FFFFFF`/`#D8DCE2` ~1,4:1, `#FFFFFF`/`#AEB4BD` ~2,1:1. Vì vậy cụm lớn nhất nhận trắng (Q6), các bậc tối hơn chỉ cho mảng phụ.
- **Đánh đổi chấp nhận:** nền rất sáng (trời, tường trắng) glyph vẫn nhạt. Nếu chủ dự án thấy không chấp nhận được thì mở lại phương án B. Glyph có dải chuyển màu có thể bị cắt thành 2–3 dải xám.

## Quyết định đã chốt

| # | Quyết định | Ghi chú |
|---|---|---|
| D1 | Giữ nguyên tấm kính sau icon (shader, ảnh chụp, blur, lens, vibrancy) | Chủ dự án 2026-11-30 |
| D2 | Không thêm lớp làm tối ảnh nền ở Home | Phương án C không có tác dụng với tấm alpha = 1 (đọc code `IconGlassShader.kt:248-251`) |
| D3 | Glyph adaptive dùng phân cụm màu OKLab + bậc xám (T4) | Claude đề xuất, chủ dự án đồng ý thêm vào plan 2026-11-30. Đã code (Task 2) |
| D4 | Kính sau icon mờ hơn kính chung: phương án A, bản mờ riêng cho icon (Task 2b) | Chủ dự án hỏi 2026-12-01 "độ mờ của backdrop app luôn +10% so với liquid glass chung"; Claude đưa A (bản mờ riêng) và B (thêm mẫu trong shader, tốn GPU mỗi khung, không khuyến nghị); chủ dự án chọn A; Q10 = (b). Đã code 2026-12-01 (Task 2b) |

## Câu hỏi cho chủ dự án

| # | Câu hỏi | Khuyến nghị | Trả lời |
|---|---|---|---|
| Q1 | Glyph trắng tinh `#FFFFFF` hay gần trắng `#E4E7EC` (dải sáng hẹp, vẫn còn chút chi tiết bên trong hình)? | `#E4E7EC`. Trắng tinh làm glyph nhiều lớp (vd chong chóng Google Photos) thành một khối trắng phẳng | Theo khuyến nghị (duyệt plan 2026-11-30). Sau Task 1, glyph nhiều màu vẫn thành trắng tinh, nên mới thêm Task 2 |
| Q2 | Icon legacy và icon foreground phủ kín (game, ảnh) giữ dải xám cũ `#8A9099`? Nếu dùng chung dải `#E4E7EC` thì cả ảnh thành ô gần trắng, mất hết chi tiết | Giữ dải cũ cho nhánh này, bằng hằng riêng `GLASS_FALLBACK_GLYPH_LO` | Theo khuyến nghị (duyệt plan 2026-11-30) |
| Q3 | Bóng đổ `0.45` / blur `0.05`: duyệt số khởi đầu, chỉnh bằng mắt ở Task 3? | Có | Theo khuyến nghị (duyệt plan 2026-11-30) |
| Q4 | Ghi phương án B (chặn trần độ sáng tấm) vào `BACKLOG.md` mục "Hoãn"? | Có, kèm lý do "giữ backdrop" | Theo khuyến nghị (duyệt plan 2026-11-30), làm ở Task 4 |
| Q5 | Tối đa bao nhiêu cụm màu: 3 hay 4? | 3. Cụm thứ 4 cần bậc xám tối hơn (~`#9AA1AB`), trên tấm xám 130 chỉ ~1,5:1, gần như chìm | Theo khuyến nghị (chủ dự án duyệt 2026-11-30) |
| Q6 | Cụm nào nhận trắng: cụm **đông điểm nhất** hay cụm **sáng nhất**? | Đông nhất; các cụm còn lại xếp theo độ sáng giảm dần, nhận bậc xám kế tiếp. Ví dụ glyph đen có chấm trắng nhỏ: theo "sáng nhất" thì thân đen thành `#AEB4BD` và chìm | Theo khuyến nghị (chủ dự án duyệt 2026-11-30) |
| Q7 | Icon legacy / phủ kín giữ duotone xám (`GLASS_FALLBACK_GLYPH_LO`), không phân cụm? | Giữ. Phân cụm ảnh thật (game, ảnh chụp) ra các mảng loang kiểu poster | Theo khuyến nghị (chủ dự án duyệt 2026-11-30) |
| Q8 | Chấp nhận `getPixels` / `setPixels` toàn ảnh khi dựng bitmap kiểu Kính? G2b Review Focus 6 từng tránh việc này cho Tô màu | Chấp nhận, vì chỉ chạy khi cache RAM và đĩa đều trượt. Cổng đo ở Task 3: thời gian phân cụm (`toneMs`) không vượt phần còn lại của `glassContent` (blur bóng, vẽ glyph, viền). Vượt thì tối ưu trước khi chốt | Theo khuyến nghị (chủ dự án duyệt 2026-11-30) |
| Q9 | "+10%" nghĩa là +10 điểm trên thanh "Độ mờ" (0–100, kẹp 100) hay bán kính ×1,1? | +10 điểm. ×1,1 ở mặc định (Độ mờ = 0) vẫn ra 0, không khác gì | Theo khuyến nghị (chủ dự án chọn phương án A 2026-12-01, không phản đối cách hiểu này) |
| Q10 | Đường shader (API 33+) làm tròn bán kính về số nguyên px: đúng +10 điểm thì icon giống hệt kính chung ở thanh 0 (mặc định), 20, 40 (bảng ở Task 2b). Chọn (a) đúng +10 điểm, chấp nhận bậc nhảy; hay (b) +10 điểm nhưng ít nhất +1 px? | (b). Khớp ý "luôn mờ hơn": chỉ trùng ở thanh 100 (trần 8 px). Đổi lại, ở mức thấp kính icon mờ hơn "+10 điểm" một chút | (b) (chủ dự án 2026-12-01) |

## Ngoài phạm vi / ghi để sau

- Phương án B (sửa shader). Xem Q4.
- Docs cho kính sau icon của anh dvha (`BACKLOG.md` D4). Plan này chỉ ghi phần glyph.
- Kiểu icon Mặc định, Tô màu, 3D và icon từ gói icon: không đổi.
- Phân cụm cho kiểu Tô màu (cùng lỗi "màu cùng độ sáng ra cùng tông"): không làm ở GC.

## Vùng file

| File | Tạo / Sửa | Ghi chú |
|---|---|---|
| `app/src/main/java/gambi/global/os26launcher/data/apps/IconRenderer.kt` | Sửa | Task 1: 5 hằng số glyph và bóng; thêm `GLASS_FALLBACK_GLYPH_LO`, `GLASS_RENDER_VERSION`; nhánh legacy của `drawGlassGlyph` dùng bộ lọc riêng. Task 2: nhánh adaptive của `drawGlassGlyph` vẽ foreground gốc rồi gọi `GlyphToneMapper`; `GLASS_RENDER_VERSION` = 3 |
| `app/src/main/java/gambi/global/os26launcher/data/apps/GlyphToneMapper.kt` | Tạo | Task 2: phân cụm OKLab, gán bậc xám, tô lại từng điểm; hằng "CHỈNH TAY" của phân cụm |
| `app/src/main/java/gambi/global/os26launcher/data/apps/IconLoader.kt` | Sửa | `diskName`: thêm hậu tố `|glass=<version>` chỉ khi kiểu là Kính |
| `app/src/main/java/gambi/global/os26launcher/core/glass/GlassTuning.kt` | Sửa | Task 2b: `iconLook`, `iconBlurRadiusPx`, `ICON_BLUR_EXTRA` |
| `app/src/main/java/gambi/global/os26launcher/core/glass/GlassEnvironment.kt` | Sửa | Task 2b: `iconBlurCache` (bán kính, `trim`, đổi ảnh nền) |
| `app/src/main/java/gambi/global/os26launcher/core/glass/compose/IconGlassShader.kt` | Sửa | Task 2b: `IconGlassWallpaper` lấy bản mờ riêng |
| `app/src/main/java/gambi/global/os26launcher/core/glass/compose/IconGlass.kt` | Sửa | Task 2b: đường sống dùng `iconLook` |
| `app/src/main/java/gambi/global/os26launcher/ui/home/compose/HomeScreen.kt` | Sửa | Task 2b: nơi gọi `rememberIconGlassWallpaper` |
| `app/src/main/java/gambi/global/os26launcher/ui/home/HomeWarmup.kt` | Sửa | Task 2b: làm nóng `iconBlurCache` |
| `docs/plans/GC-glass-icon-contrast.md` | Tạo | File này |
| `docs/lessons/icons-and-app-list.md`, `docs/AGENTS.md`, `docs/plans/BACKLOG.md`, `docs/plans/README.md` | Sửa | Task 4 |

## Global Constraints

- Không đụng `core/glass/*` (vùng nóng), không đụng shader. **Ngoại lệ Task 2b (chủ dự án 2026-12-01):** chỉ sửa phần Kotlin của `GlassTuning.kt`, `GlassEnvironment.kt`, `IconGlass.kt`, `IconGlassShader.kt` như Task 2b ghi. AGSL không đổi. Các bề mặt kính khác không đổi.
- Kiểu Mặc định, Tô màu, 3D giữ nguyên từng điểm ảnh, và tên file cache của chúng không đổi (không làm mất cache của các kiểu này).
- Không cấp phát mới trong đường vẽ khung hình. `glassContent` chạy lúc dựng bitmap, không phải mỗi khung.
- `IconRenderer` được gọi song song từ nhiều coroutine IO: `GlyphToneMapper` không giữ trạng thái dùng chung (chỉ mảng cục bộ), không dùng số ngẫu nhiên (cùng icon luôn ra cùng bitmap).
- Đổi bất kỳ hằng số hay cách vẽ nào của kiểu Kính thì tăng `GLASS_RENDER_VERSION`.
- Giữ CRLF. Không viết `/*` trong comment Kotlin. Commit message tiếng Anh, chủ dự án tự commit.

## Review Focus

1. **Cache:** sau khi cài bản mới, icon kiểu Kính vẽ lại ngay, không cần đổi kiểu icon. Kiểu khác vẫn dùng file cache cũ.
2. **Icon legacy / phủ kín** vẫn nhận ra được, không thành ô trắng phẳng (Q2, Q7).
3. **Glyph nhiều màu** (vd Google Photos, Chrome) ra 2–3 mảng xám phân biệt được, không trắng tinh (Q5, Q6). Glyph đơn sắc nhìn như Task 1.
4. **Mọi nơi dùng bitmap Kính** đều đúng: lưới, dock, thư mục, Thư viện, tìm kiếm, menu nhấn giữ, ảnh kéo, xem trước kiểu icon trong Cài đặt và Onboarding.
5. **Dải chuyển màu:** glyph có gradient không bị cắt thành vạch dải xấu; mép giữa hai mảng không răng cưa.
6. **Tất định:** đổi kiểu icon qua lại rồi về Kính, cùng icon ra cùng hình.
7. **Chi phí dựng icon** qua cổng đo Q8.
8. **Độ mờ kính icon (Task 2b):** kính sau icon mờ hơn kính chung ở cả hai đường (shader API 33+, đường sống API 31–32), theo bảng ở Task 2b. Dock, thư mục, widget, ô Tìm kiếm giữ nguyên độ mờ.
9. **Bản mờ riêng (Task 2b):** có ngay khung đầu sau khởi động (prewarm); đổi ảnh nền hoặc kéo thanh "Độ mờ" thì kính icon cập nhật; `trim` bộ nhớ không làm kính icon mất hẳn.

---

### Task 1: Đổi hằng số glyph + làm mới cache đĩa
**Bắt buộc kiểm tay:** không (chỉ đổi số và tên file cache, kiểm gộp ở Task 3)
**Files:** `IconRenderer.kt`, `IconLoader.kt`
**Interfaces:** Produces: `IconRenderer.GLASS_RENDER_VERSION` (Int, `internal`/`const`), đọc ở `IconLoader.diskName`. (Thực tế: hằng cấp file, xem Nhật ký.)

- [ ] **Step 1:** `IconRenderer` companion, khối "CHỈNH TAY (kiểu Kính…)":

  | Hằng số | Cũ | Mới |
  |---|---|---|
  | `GLASS_GLYPH_LO` | `0xFF8A9099` | `0xFFE4E7EC` (theo Q1) |
  | `GLASS_GLYPH_ALPHA` | `0.92f` | `1.0f` |
  | `GLASS_GLYPH_SHADE_ALPHA` | `0.14f` | `0.05f` |
  | `GLASS_SHADOW_ALPHA` | `0.35f` | `0.45f` |
  | `GLASS_SHADOW_BLUR` | `0.035f` | `0.05f` |

  Thêm `GLASS_FALLBACK_GLYPH_LO = 0xFF8A9099.toInt()` (dải cũ cho icon legacy, theo Q2) và `GLASS_RENDER_VERSION = 2`. Comment mỗi hằng ghi "GC 2026-11-30" và lý do.
- [ ] **Step 2:** `drawGlassGlyph` (dòng 429–463): nhánh adaptive giữ `duotoneFilter(GLASS_GLYPH_LO, GLASS_GLYPH_HI)`. Nhánh legacy / phủ kín dùng `duotoneFilter(GLASS_FALLBACK_GLYPH_LO, GLASS_GLYPH_HI)`. Chỉ dựng bộ lọc của nhánh đang chạy.
- [ ] **Step 3:** `IconLoader.diskName` (dòng 183–198): thêm `val glassPart = if (style.style == IconStyle.GLASS) "|glass=${IconRenderer.GLASS_RENDER_VERSION}" else ""`, nối vào cuối `raw`. Import `IconStyle` nếu chưa có. Comment ghi: tăng `GLASS_RENDER_VERSION` mỗi lần đổi cách vẽ kiểu Kính. Kiểu khác không có hậu tố, nên tên file của chúng không đổi.
- [ ] **Step 4:** Tự rà diff theo Global Constraints. Ghi Nhật ký. Báo chủ dự án build.

### Task 2: Phân cụm màu cho glyph adaptive (`GlyphToneMapper`)
**Bắt buộc kiểm tay:** không (kiểm gộp ở Task 3)
**Files:** `GlyphToneMapper.kt` (tạo), `IconRenderer.kt`
**Interfaces:** Consumes: `GLASS_RENDER_VERSION` (Task 1, tăng lên 3); `GLASS_GLYPH_LO` / `GLASS_GLYPH_HI` (Task 1, dùng cho glyph 1 cụm). Produces: `GlyphToneMapper.map(px: IntArray, width: Int, height: Int, lo: Int, hi: Int): Int`. Hàm tô lại `px` tại chỗ và trả số cụm sau khi gộp.

- [ ] **Step 1: `GlyphToneMapper.kt`, khối "CHỈNH TAY (GC, phân cụm glyph kiểu Kính)".** Comment đầu khối: đổi số nào thì tăng `GLASS_RENDER_VERSION`.

  | Hằng số | Giá trị khởi đầu | Ý nghĩa |
  |---|---|---|
  | `MAX_CLUSTERS` | `3` (theo Q5) | Số cụm tối đa trước khi gộp |
  | `SAMPLE_GRID` | `48` | Lấy mẫu theo lưới khoảng 48×48 điểm (bước = `max(1, width / 48)`) |
  | `SAMPLE_ALPHA` | `128` | Chỉ lấy mẫu điểm có alpha ≥ mức này (bỏ điểm mép mờ) |
  | `MIN_SAMPLES` | `16` | Ít mẫu hơn thì coi là 1 cụm |
  | `ITERATIONS` | `8` | Số vòng k-means tối đa; dừng sớm khi không điểm nào đổi cụm |
  | `MERGE_DIST` | `0.10f` | Hai tâm cụm cách nhau dưới mức này (khoảng cách OKLab) thì gộp |
  | `MIN_SHARE` | `0.04f` | Cụm chiếm ít hơn tỉ lệ này của mẫu thì gộp vào cụm gần nhất |
  | `EDGE_START` | `0.6f` | Tỉ số `d1 / d2` bắt đầu nội suy bậc xám ở mép giữa hai mảng |
  | `TONE_2_LOW` | `0xFFC8CDD4` | Bậc thứ hai khi có 2 cụm |
  | `TONE_3_MID`, `TONE_3_LOW` | `0xFFD8DCE2`, `0xFFAEB4BD` | Bậc thứ hai, thứ ba khi có 3 cụm |

- [ ] **Step 2: thuật toán `map`.** Thứ tự:
  1. **Lấy mẫu:** duyệt `px` theo lưới bước `max(1, width / SAMPLE_GRID)`, bỏ điểm alpha < `SAMPLE_ALPHA`. Đổi màu sang OKLab (sRGB → tuyến tính → LMS → căn bậc ba → Lab, công thức chuẩn của Björn Ottosson). Lưu vào `FloatArray` cục bộ (tối đa ~2304 điểm × 3).
  2. Ít hơn `MIN_SAMPLES` mẫu thì nhảy tới bước 7 với 1 cụm.
  3. **Khởi tạo tất định**, không ngẫu nhiên: tâm 1 là mẫu xa trung bình mẫu nhất. Tâm 2 là mẫu xa tâm 1 nhất. Tâm 3 là mẫu có khoảng cách tới tâm gần nhất lớn nhất. Hai mẫu cách đều thì lấy mẫu đứng trước trong thứ tự duyệt.
  4. **k-means (Lloyd):** tối đa `ITERATIONS` vòng, dừng sớm khi không mẫu nào đổi cụm.
  5. **Gộp cụm:** lặp tới khi không còn gộp được. Mỗi lần gộp cặp tâm gần nhất nếu cách nhau < `MERGE_DIST` (tâm mới là trung bình có trọng số theo số mẫu). Cụm có tỉ lệ < `MIN_SHARE` gộp vào cụm gần nhất.
  6. **Gán bậc xám (theo Q6):** cụm đông mẫu nhất nhận `0xFFFFFFFF`. Các cụm còn lại xếp theo L của tâm giảm dần. 2 cụm: cụm còn lại nhận `TONE_2_LOW`. 3 cụm: hai cụm còn lại lần lượt nhận `TONE_3_MID`, `TONE_3_LOW`.
  7. **Tô lại từng điểm** có alpha > 0, giữ alpha gốc:
     - **1 cụm:** tông = `lo + luma × (hi − lo)` cho từng kênh, đúng công thức của `duotoneFilter`, để glyph đơn sắc nhìn như Task 1.
     - **≥ 2 cụm:** tính khoảng cách OKLab `d1`, `d2` tới hai tâm gần nhất. `t = smoothstep(EDGE_START, 1, d1 / d2) × 0.5`, tông = `lerp(tông cụm 1, tông cụm 2, t)`. Nhờ vậy điểm nằm giữa hai mảng (mép khử răng cưa) nhận bậc trung gian, không bị răng cưa.
     - **Ghi nhớ màu:** điểm cùng ARGB với điểm trước thì dùng lại tông vừa tính, vì glyph vector có nhiều mảng màu đặc liền nhau.
  8. Trả số cụm.
- [ ] **Step 3: `IconRenderer.drawGlassGlyph`, nhánh adaptive.**
  - Vẽ foreground **không** `colorFilter` vào `out`, giữ nguyên `scale` và `setBounds`.
  - Sau đó `val px = IntArray(sizePx * sizePx)`, `out.getPixels`, `GlyphToneMapper.map(px, sizePx, sizePx, GLASS_GLYPH_LO, GLASS_GLYPH_HI)`, `out.setPixels`.
  - Bỏ việc gán và gỡ `colorFilter` của nhánh này: không gán thì không có gì để gỡ. Sửa comment "GI review" cho khớp.
  - Nhánh legacy / phủ kín giữ nguyên (theo Q7).
  - Cập nhật KDoc `glassContent` và `drawGlassGlyph`.
- [ ] **Step 4:** `GLASS_RENDER_VERSION = 3`.
- [ ] **Step 5: log đo tạm (cổng Q8).** Đo bằng `System.nanoTime()`: thời gian phân cụm (`toneMs`: `getPixels` + `map` + `setPixels`, đo trong `drawGlassGlyph`) và thời gian cả `glassContent` (`glassMs`). In `Log.d("GcTone", "clusters=<n> toneMs=<x> glassMs=<y>")` ở cuối `glassContent`, chỉ khi `BuildConfig.DEBUG` (đã dùng ở `core/perf/HomePerfLog.kt`). `IconRenderer` không biết tên gói, nên log không có tên app. Ghi chú `// GC: log đo tạm, gỡ trước khi chốt`. Gỡ ở Task 4.
- [ ] **Step 6:** `.\gradlew.bat assembleDebug` (Claude chạy nếu phiên build được). Tự rà diff theo Global Constraints (CRLF, `/*`, không trạng thái dùng chung, không ngẫu nhiên). Ghi Nhật ký. Báo chủ dự án.

### Task 2b: Kính sau icon mờ hơn kính chung 10 điểm (phương án A, thêm 2026-12-01)
**Bắt buộc kiểm tay:** không (kiểm gộp ở Task 3)
**Files:** `core/glass/GlassTuning.kt`, `core/glass/GlassEnvironment.kt`, `core/glass/compose/IconGlass.kt`, `core/glass/compose/IconGlassShader.kt`, `ui/home/compose/HomeScreen.kt`, `ui/home/HomeWarmup.kt`
**Interfaces:** Produces: `GlassTuning.iconLook(look: GlassLook): GlassLook`; `GlassTuning.iconBlurRadiusPx(look: GlassLook): Int`; `GlassEnvironment.iconBlurCache: BlurredBackdropCache`. Consumes: `GlassTuning.blurRadiusPx`, `GlassTuning.backdropBlurDp`, `rememberSmallBlur(source, size, cache)` (`DsFrosted.kt`, `internal`), `BlurredBackdropCache.prewarm` / `trim` / `notifyBackdropChanged`.

**Hiện trạng (đọc code 2026-12-01):** kính icon có hai đường vẽ, cả hai đọc "Độ mờ" chung:
- **API 33+, ảnh nền đã có bản mờ:** shader `IconGlassShaderPlate` lấy mẫu `IconGlassWallpaper`. Lớp này đọc `frosted.small`, tức bản mờ nhỏ (25% cỡ cửa sổ, trần 640 px) của `GlassEnvironment.blurCache`. Bản mờ đó dùng chung với mọi bề mặt kính mờ tĩnh của Home. Bán kính box blur là số nguyên: `GlassTuning.blurRadiusPx` ra 0..2 px khi thanh 0..50 và 2..8 px khi thanh 50..100.
- **API 31–32, hoặc chưa có bản mờ:** `iconGlassPlate` gọi `blur(GlassTuning.backdropBlurDp(l))` (`IconGlass.kt:86`), độ mờ liên tục theo dp (0 → 0 dp, 50 → 16 dp, 100 → 32 dp).

Có tiền lệ cache riêng: màn chào dùng `HelloBlur.cache` (`HomeHello.kt:317`), làm nóng ở `HomeWarmup.kt:128`.

- [ ] **Step 1: `GlassTuning`.**
  - Thêm `fun iconLook(look: GlassLook): GlassLook = look.copy(blur = (look.blur + ICON_BLUR_EXTRA).coerceAtMost(GlassLook.MAX))`.
  - Thêm `fun iconBlurRadiusPx(look: GlassLook): Int`. Theo Q10 (b): `max(blurRadiusPx(iconLook(look)), min(blurRadiusPx(look) + 1, MAX_BLUR_RADIUS_PX))`. Theo Q10 (a): chỉ `blurRadiusPx(iconLook(look))`.
  - Hằng `private const val ICON_BLUR_EXTRA = 10`, đặt trong khối "CHỈNH TAY", comment "GC 2026-12-01".
  - Chỉ đổi độ mờ. Khúc xạ, bo góc, độ bóng giữ nguyên.
- [ ] **Step 2: `GlassEnvironment`.**
  - Thêm `val iconBlurCache = BlurredBackdropCache()` cạnh `blurCache`.
  - Trong `apply` (dòng 89–93): đặt `iconBlurCache.blurRadiusPx = GlassTuning.iconBlurRadiusPx(next.look)`, đúng mẫu main thread của `blurCache` (đặt ngay nếu đang ở main, và trong `main.post`).
  - `onTrimMemory` (dòng 70): `iconBlurCache.trim()` cùng `blurCache`.
  - Đổi ảnh nền (dòng 143): `iconBlurCache.notifyBackdropChanged()` cùng `blurCache`.
- [ ] **Step 3: đường shader (`IconGlassShader.kt`).**
  - `IconGlassWallpaper` thôi đọc `frosted.small`. Thay bằng bản mờ riêng: `rememberIconGlassWallpaper(source: Bitmap?)` gọi `rememberSmallBlur(source, size, env.iconBlurCache)`.
  - `size` lấy từ cỡ node mà `iconGlassWallpaperOrigin` đặt. Node này vẫn ở `FrostedWallpaperLayer` của Home (`HomeScreen.kt:525`), không đổi.
  - `ready` = bản mờ riêng đã có và ảnh nền gốc khác null.
  - Bỏ tham số `frosted`, sửa nơi gọi `HomeScreen.kt:371`. Sửa KDoc dòng 41 ("Dùng chính bản mờ nhỏ của FrostedBackdrop" → bản mờ riêng `iconBlurCache`).
  - `rememberSmallBlur` xin lại khi `look.blur` đổi. `iconLook` chỉ đổi khi `look.blur` đổi, nên đúng.
- [ ] **Step 4: đường sống / ảnh chụp (`IconGlass.kt:86`).** `blur(GlassTuning.backdropBlurDp(GlassTuning.iconLook(l)).dp.toPx())`. Khóa ảnh chụp `IconGlassKey` vẫn chứa `look`, nên kéo thanh thì chụp lại như cũ.
- [ ] **Step 5: làm nóng (`HomeWarmup.kt:127`).** Thêm `glass.iconBlurCache.prewarm(ready.bitmap, w, h)` sau `glass.blurCache.prewarm`. Cùng cỡ đích (`w`, `h`), để kính icon có bản mờ ngay khung đầu. Thiếu bước này thì kính icon tạm rơi về đường sống (RenderEffect) tới khi bản mờ dựng xong.
- [ ] **Step 6: không đổi.** AGSL, khúc xạ, vibrancy, bo góc. `FrostedBackdrop` của Home: mọi bề mặt kính mờ tĩnh khác vẫn lấy `GlassEnvironment.blurCache`. Bitmap icon không đổi nên không tăng `GLASS_RENDER_VERSION`.
- [ ] **Step 7:** `.\gradlew.bat assembleDebug`. Tự rà diff: chỉ các file trên trong `core/glass`; CRLF; không `/*`. Ghi Nhật ký. Báo chủ dự án.

**Chi phí (suy luận chưa kiểm chứng):** thêm một bản mờ nhỏ. Trên SM-A176B (1080×2340), bản mờ ~270×585 ARGB ≈ 0,63 MB. Thêm một lần dựng bản mờ ngoài main thread mỗi khi đổi ảnh nền hoặc kéo thanh "Độ mờ". GL Task 8 đo lần dựng này 78,8 ms trên main thread của Oppo; nay nó đã chạy ngoài main. Mỗi khung không tốn thêm.

**Bậc nhảy của đường shader (tính tay theo `blurRadiusPx`).** Bán kính px của bản mờ 25%:

| Thanh "Độ mờ" | 0 | 10 | 20 | 30 | 40 | 50 | 60 | 70 | 80 | 90 | 100 |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Kính chung | 0 | 0 | 1 | 1 | 2 | 2 | 3 | 4 | 6 | 7 | 8 |
| Icon, đúng +10 điểm (Q10 a) | 0 | 1 | 1 | 2 | 2 | 3 | 4 | 6 | 7 | 8 | 8 |
| Icon, ít nhất +1 px (Q10 b) | 1 | 1 | 2 | 2 | 3 | 3 | 4 | 6 | 7 | 8 | 8 |

Với (a), icon giống hệt kính chung ở 0 (mặc định), 20, 40, 100. Với (b), chỉ giống ở 100: bán kính đã chạm trần 8 px, không mờ hơn được nữa. Đường sống (API 31–32) luôn +3,2 dp, trừ khi thanh ở 91–100 (kẹp 100).

### Task 3: Kiểm tay và chỉnh bằng mắt (chủ dự án)
**Bắt buộc kiểm tay:** có — độ tương phản chỉ đánh giá được bằng mắt trên máy thật và trên ảnh nền thật (`Workflow.md` mục 3)
**Files:** chỉ hằng số ở Task 1, Task 2 và Task 2b (`ICON_BLUR_EXTRA`) nếu cần chỉnh

- [ ] **Step 1: Chuẩn bị.**
  - Ghi vào Nhật ký tên các app bị trắng tinh ở bản Task 1. Đây là bộ app kiểm Review Focus 3.
  - Trước khi cài bản mới, `adb shell screencap` Home ở kiểu Kính trên 3 ảnh nền: một tối (vd `wp_night_street`), một trung bình, một sáng.
  - Chụp thêm Home ở kiểu Mặc định để so hồi quy.
- [ ] **Step 2: Oppo PKD130.** Cài bản mới, **không** đổi kiểu icon. Trước khi mở Home, chạy `adb logcat -s GcTone > gc-tone.txt` để lưu log đo. Kiểm:
  - (a) Icon vẽ lại ngay (Review Focus 1).
  - (b) Ba ảnh nền: glyph nổi rõ ở nền tối và trung bình. Ghi lại cảm nhận ở nền sáng.
  - (c) Lướt trang, rung edit mode, kéo icon, mở thư mục: tấm kính chạy như cũ (D1).
  - (d) Icon legacy hoặc game: nhận ra được (Review Focus 2). App trong bộ trắng tinh ở Step 1: ra mảng xám phân biệt được (Review Focus 3).
  - (e) Glyph có dải chuyển màu: không vạch dải xấu, mép mảng không răng cưa (Review Focus 5).
  - (f) Đổi sang kiểu khác rồi về Kính: icon giống lần đầu (Review Focus 6).
  - (g) Thư mục, Thư viện, tìm kiếm, menu nhấn giữ, Cài đặt → Kiểu icon, Onboarding (Review Focus 4).
  - (h) Gửi `gc-tone.txt`. Claude tính trung bình `toneMs` so với `glassMs − toneMs` (cổng Q8, Review Focus 7).
  - (i) Task 2b: đặt "Độ mờ" ở 0, 50, 80. Mỗi mức so kính sau icon với ô thư mục / dock cạnh nó: kính icon mờ hơn (Review Focus 8). Kéo thanh rồi về Home: kính icon cập nhật theo. Khởi động lại launcher (`adb shell am force-stop gambi.global.os26launcher`): kính icon có ngay, không nháy (Review Focus 9).
- [ ] **Step 3: Live 4 hoặc máy ảo API 30.** Không có tấm kính, chỉ có lòng ô trắng 8%: glyph vẫn đọc được.
- [ ] **Step 4: Hồi quy.** Đổi sang Mặc định, Tô màu, 3D: ảnh chụp giống trước khi sửa.
- [ ] **Step 5: Chỉnh bằng mắt** (nếu cần). Mỗi lần đổi hằng số thì tăng `GLASS_RENDER_VERSION`. Ghi số chốt vào "Quyết định đã chốt".

### Task 4: Docs
**Bắt buộc kiểm tay:** không

- [ ] **Step 1:** Gỡ log đo tạm `GcTone` (Task 2 Step 5). Build lại.
- [ ] **Step 2:** `lessons/icons-and-app-list.md`, ba bài học:
  - Đổi cách vẽ một kiểu icon phải đổi tên file cache đĩa (`GLASS_RENDER_VERSION`).
  - Tấm kính shader có alpha = 1, nên làm tối ảnh nền không giúp glyph.
  - Duotone theo độ sáng với dải đích hẹp làm glyph nhiều màu thành khối trắng, và không tách được màu cùng độ sáng. Phân cụm OKLab giải được cả hai.

  `AGENTS.md`: một dòng trỏ tới bài học (quy ước dự án: ghi kinh nghiệm vào `AGENTS.md`).
- [ ] **Step 3:** `BACKLOG.md`: thêm dòng "Đã xong" trỏ plan này. Thêm phương án B vào "Hoãn" nếu Q4 = có. `plans/README.md`: thêm dòng GC.
- [ ] **Step 4:** Chốt plan: tick, Kết quả kiểm chứng, Bằng chứng Review Focus, trạng thái, commit message soạn sẵn.

---

## Bài kiểm cả tính năng (Claude gộp ở bước 5)
Gồm Task 3 Step 1–4, theo đúng thứ tự trên.
**Kết quả kiểm chứng (máy, ngày):** —

## Nhật ký

| Ngày | Task | Việc đã làm | Ghi chú |
|---|---|---|---|
| 2026-11-30 | — | Đọc `IconGlass.kt`, `IconGlassShader.kt`, `IconRenderer.kt`, `IconLoader.kt`, `IconDiskCache.kt`, `HomeScreen.kt`, `HomeGridPage.kt`; chẩn đoán và viết plan | Chờ duyệt Q1–Q4 |
| 2026-11-30 | 1 | `IconRenderer.kt`: 5 hằng số theo bảng Step 1; thêm `GLASS_FALLBACK_GLYPH_LO`; `drawGlassGlyph` dựng bộ lọc riêng từng nhánh (adaptive `GLASS_GLYPH_LO`, legacy / phủ kín `GLASS_FALLBACK_GLYPH_LO`); sửa KDoc `glassContent` / `drawGlassGlyph`. `IconLoader.diskName`: hậu tố `\|glass=<version>` chỉ khi `IconStyle.GLASS`, import `IconStyle` | **Lệch plan:** `GLASS_RENDER_VERSION` đặt `internal const val` cấp file trong `IconRenderer.kt`, không nằm trong companion: companion của `IconRenderer` là `private`, `IconLoader` không đọc được. Không mở companion ra `internal` để khỏi lộ ~70 hằng chỉnh tay. CRLF giữ nguyên (đếm CRLF = LF). Claude chạy `.\gradlew.bat assembleDebug`: BUILD SUCCESSFUL (4m 50s), không cảnh báo mới ở hai file. Chưa chạy `lintDebug`, chưa cài máy |
| 2026-11-30 | — | Chủ dự án báo: sau Task 1 có app bị trắng tinh. Claude chẩn đoán (dải duotone ~27 mức; màu cùng độ sáng trùng tông), đề xuất phân cụm OKLab. Chủ dự án: "Thêm vào plan". Thêm Task 2, đánh số lại Task kiểm tay → 3, Docs → 4; thêm Q5–Q8, D3, Review Focus 5–7 | Chờ duyệt Q5–Q8. Đọc thêm: `G2b-icon-styles.md` Review Focus 6 (tránh `getPixels` toàn ảnh cho Tô màu) → Q8 |
| 2026-11-30 | 2 | Chủ dự án duyệt Q5–Q8 theo khuyến nghị ("Duyệt, code Task 2"). Tạo `GlyphToneMapper.kt` (`internal object`, `map(px, width, height, lo, hi): Int`) đúng Step 1–2: lấy mẫu lưới 48, OKLab, khởi tạo tất định, Lloyd ≤ 8 vòng, gộp `MERGE_DIST` / `MIN_SHARE`, cụm đông nhất trắng, nội suy mép `EDGE_START`, ghi nhớ màu điểm trước; 1 cụm dùng duotone cùng công thức `duotoneFilter`. `IconRenderer.drawGlassGlyph` nhánh adaptive vẽ foreground gốc (bỏ gán / gỡ `colorFilter`), rồi `getPixels` → `map` → `setPixels`; nhánh legacy giữ nguyên. `GLASS_RENDER_VERSION` = 3. Log tạm `GcTone` (chỉ `BuildConfig.DEBUG`): `clusters=<n> size=<px> toneMs=<x> glassMs=<y>`, icon legacy in `legacy size=<px> glassMs=<y>` | **Lệch plan nhỏ:** `drawGlassGlyph` thêm tham số `stats: LongArray?` để đưa số cụm và thời gian phân cụm ra `glassContent` in một dòng log (tạm, gỡ ở Task 4); log có thêm `size`. Hằng "CHỈNH TAY" của phân cụm nằm trong `GlyphToneMapper` (tên không có tiền tố `GLASS_`), comment trỏ về `GLASS_RENDER_VERSION`. Hình 1 cụm giờ tô duotone trên điểm ảnh sau khi vẽ, không qua `colorFilter` lúc vẽ: nhìn như Task 1 nhưng không chắc giống từng điểm ảnh khi foreground có lớp bán trong suốt chồng nhau (**suy luận chưa kiểm chứng**). CRLF giữ nguyên, không có `/*` lồng. Claude chạy `.\gradlew.bat assembleDebug`: BUILD SUCCESSFUL (5m 2s), không lỗi / cảnh báo ở hai file. Chưa chạy `lintDebug`, chưa cài máy |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "thử cho chúng trong suốt một chút đi". `GLASS_GLYPH_ALPHA` 1.0f → 0.85f (cả hình, mọi mảng xám, cả legacy). `GLASS_RENDER_VERSION` 3 → 4. Sửa KDoc `glassContent` ("đặc" → "hơi trong"). Build xanh (1m 10s) | Số thử, chưa chốt. Hệ quả cần nhìn trên máy (**suy luận chưa kiểm chứng**): bóng đổ vẽ dưới hình nên 15% bóng xuyên qua làm lòng hình hơi xám ở nửa dưới; tương phản hình / tấm giảm (trắng 85% trên tấm xám 130 ra ~`#ECECEC`, còn ~3,2:1 thay vì ~3,8:1; chỗ có bóng phía dưới thấp hơn). Bóng xuyên qua trông bẩn thì cắt bóng dưới hình (DST_OUT theo alpha hình) |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "trong suốt thêm 1 chút đi". `GLASS_GLYPH_ALPHA` 0.85f → 0.75f. `GLASS_RENDER_VERSION` 4 → 5. Build xanh (1m 46s) | Số thử, chưa chốt. Ước tính (**suy luận chưa kiểm chứng**): trắng 75% trên tấm xám 130 ra ~`#E0E0E0`, ~2,9:1, dưới ngưỡng 3:1 của mục tiêu GC; bóng xuyên qua lòng hình rõ hơn (25%) |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "cho thành 0.8f đi". `GLASS_GLYPH_ALPHA` 0.75f → 0.8f. `GLASS_RENDER_VERSION` 5 → 6. Build xanh (1m 29s) | Chủ dự án tự chọn số, chưa ghi vào "Quyết định đã chốt" (chờ xác nhận sau khi nhìn trên máy). Ước tính (**suy luận chưa kiểm chứng**): trắng 80% trên tấm xám 130 ra ~`#E6E6E6`, ~3,1:1, vừa trên ngưỡng 3:1 |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "tạm bỏ cái làm trong suốt đi. Có một vài cái icon màu tương phản nó hơi đậm, có thể giảm mức tương phản xuống một chút". `GLASS_GLYPH_ALPHA` 0.8f → 1.0f (như Task 1, KDoc về "đặc"). Bậc xám `GlyphToneMapper` sáng hơn: `TONE_2_LOW` `C8CDD4` → `D6DAE0`, `TONE_3_MID` `D8DCE2` → `E2E5EA`, `TONE_3_LOW` `AEB4BD` → `C6CBD2`. `GLASS_RENDER_VERSION` 6 → 7. Build xanh (2m) | Claude hiểu "icon màu tương phản đậm" là mảng xám của icon nhiều màu (adaptive). Icon legacy / phủ kín (dải `GLASS_FALLBACK_GLYPH_LO` `#8A9099`) không đổi. Tương phản giữa các mảng (tính tay, **suy luận chưa kiểm chứng**): trắng / bậc thấp nhất 3 cụm ~2,1:1 → ~1,6:1; trắng / bậc giữa ~1,4:1 → ~1,3:1; bậc giữa / bậc thấp ~1,5:1 → ~1,3:1; 2 cụm trắng / bậc hai ~1,6:1 → ~1,4:1 |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "giảm cái alpha xuống còn 0.9f đi". `GLASS_GLYPH_ALPHA` 1.0f → 0.9f (KDoc "đặc" → "gần đặc"). Bậc xám giữ như dòng trên. `GLASS_RENDER_VERSION` 7 → 8. Build xanh (2m 17s) | Chủ dự án tự chọn số, chưa ghi vào "Quyết định đã chốt". Ước tính (**suy luận chưa kiểm chứng**): trắng 90% trên tấm xám 130 ra ~`#F2F2F2`, ~3,4:1 |
| 2026-11-30 | 3 (Step 5) | Chủ dự án: "xuống 0.8f đi". `GLASS_GLYPH_ALPHA` 0.9f → 0.8f (KDoc "hơi trong"). Bậc xám sáng hơn giữ nguyên. `GLASS_RENDER_VERSION` 8 → 9. Build xanh (1m 59s) | Chủ dự án tự chọn số, chưa ghi vào "Quyết định đã chốt". Ước tính như lần 0.8f trước: ~`#E6E6E6`, ~3,1:1 (**suy luận chưa kiểm chứng**) |
| 2026-12-01 | 2b | Chủ dự án hỏi "độ mờ của backdrop app luôn +10% so với liquid glass chung được không". Claude đọc luồng kính icon (`IconGlass.kt`, `IconGlassShader.kt`, `DsFrosted.kt`, `GlassTuning.kt`, `GlassEnvironment.kt`, `BlurredBackdropCache.kt`, `HomeWarmup.kt`), đưa phương án A / B. Chủ dự án: "Add option A". Thêm Task 2b, D4, Q9–Q10, Review Focus 8–9, ngoại lệ `core/glass` trong Global Constraints, Task 3 Step 2 (i) | Chờ Q10. Ghi chú: lần làm tối lòng ô trước đó (`GLASS_FILL_COLOR` 0x33000000, `GLASS_RENDER_VERSION` 10, 2026-11-30) không còn trên đĩa: lúc viết dòng này `IconRenderer.kt` có `GLASS_FILL_COLOR = 0x14FFFFFF`, `GLASS_RENDER_VERSION = 9`, dòng Nhật ký và ghi chú D1 của lần đó cũng không còn (file đã được khôi phục về bản trước). Không làm lại khi chưa được bảo |
| 2026-12-01 | 2b | Chủ dự án chọn Q10 (b). Code Step 1–5: `GlassTuning.iconLook`, `GlassTuning.iconBlurRadiusPx(look, sharedRadiusPx = blurRadiusPx(look))`, hằng `ICON_BLUR_EXTRA = 10`. `GlassEnvironment.iconBlurCache`: bán kính đặt cùng `blurCache` trong `apply` (cả nhánh main ngay lẫn `main.post`), `trim` ở `TRIM_MEMORY_COMPLETE`, `notifyBackdropChanged`. `IconGlassWallpaper` bỏ tham số `FrostedBackdrop`, giữ `small` / `size` riêng; `rememberIconGlassWallpaper(source)` gọi hàm Unit riêng `IconGlassWallpaperBlur` → `rememberSmallBlur(source, wall.size, env.iconBlurCache)`; `iconGlassWallpaperOrigin` ghi thêm `size`. `IconGlass.kt:86` dùng `iconLook`. `HomeScreen.kt:371` gọi bản mới. `HomeWarmup` làm nóng `iconBlurCache`. Build xanh (2m 51s); 2 cảnh báo `GlassEnvironment.kt:87` (`onLowMemory` deprecated) và `HomeScreen.kt:715` có từ trước, không nằm trong diff | **Lệch plan:** (1) `iconBlurRadiusPx` nhận thêm `sharedRadiusPx`, và `iconBlurCache` khởi tạo theo `BlurredBackdropCache.DEFAULT_BLUR_RADIUS_PX` (2 px) → 3 px. Lý do (đọc code): `apply` thoát sớm khi cấu hình đọc được trùng cấu hình mặc định, nên người chưa từng kéo thanh có `blurCache` giữ 2 px (không phải 0 như bảng Task 2b); tính icon từ `GlassLook.DEFAULT` sẽ ra 1 px, mờ KÉM kính chung. (2) Bản mờ riêng xin trong hàm Unit riêng (`IconGlassWallpaperBlur`) để `size` đổi không dựng lại cả `HomeScreen`. `IconGlass.kt`, `IconGlassShader.kt`, `HomeWarmup.kt` vốn LF ở cả index lẫn bản trên đĩa (`git ls-files --eol`), giữ LF; diff chỉ các dòng sửa. Chưa cài máy, chưa `lintDebug` |

## Bằng chứng Review Focus (điền khi chốt)

| # | Dòng Review Focus | Bằng chứng | Kết quả |
|---|---|---|---|

## Tài liệu chung đã cập nhật (điền ở bước 7)
- `lessons/icons-and-app-list.md`: —
- `AGENTS.md`: —
- `plans/BACKLOG.md`, `plans/README.md`: —
