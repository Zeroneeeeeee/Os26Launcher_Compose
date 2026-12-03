# PF — Hiệu năng cuộn Home (Live 4) — Plan

> Làm theo `docs/AGENTS.md` và `docs/Workflow.md`. Đo bằng bản `perf` + `tools/perf/measure-home.ps1` (AGENTS.md "Đo hiệu năng"). Mỗi thay đổi có công tắc đo để so cùng phiên.

**Bắt đầu:** 2026-12-03 · **Plan duyệt:** 2026-12-03 11:10 (chủ dự án: bắt đầu ngay)
**Trạng thái:** Xong 2026-12-03 (chủ dự án 16:38: đo nốt đợt này; giữ kính thẻ dưới API 31 → B43)
**Mục backlog:** B42. **Máy:** Vsmart Live 4 (API 30, chủ dự án thấy giật), Oppo PKD130 kiểm lại cuối. **Đổi schema Room:** không.

## Việc (chủ dự án 2026-12-03 10:26 / 10:59)

Bản `perf` trên Live 4, Home 3 trang (nhiều hơn app mẫu khoảng 5 widget, tính cả widget trong ngăn xếp): bật "Kết xuất HWUI" (cột vạch) thì app mẫu cao nhất tới vạch vàng, app ta có lúc vượt vạch đỏ.

## Số đo đầu vào (chủ dự án chạy 2026-12-03 10:46, `swipe -Pages 3`, 3 vòng × 6 cấu hình, CSV `tools/perf/out/20261203-104652-Live4-swipe.csv`)

| Cấu hình | Janky % | p95 ms | p99 ms | Khung > 33 ms |
|---|---|---|---|---|
| full | 14,96 | 22,3 | 29,3 | 6 |
| noRealGlass | 16,79 | 21,7 | 29 | 5,3 |
| noWidgets | 8,3 | 18,3 | 22,3 | 0 |
| noIconGlass | 11,84 | 20 | 26,3 | 2,7 |
| noIconShader | 16,08 | 21,3 | 28 | 3,7 |
| noRealGlass+noFrosted+noWidgets | 3,72 | 15,3 | 21,7 | 0,3 |

So SW (2026-11-25, cùng máy, cùng kịch bản): Janky 0,02 %, p95 8 ms → **thoái lui rất lớn** sau ~180 commit (kính icon, ngăn xếp, đồng hồ kim giây, Lịch, Screen Time, widget Ảnh đổi ảnh, tối ưu của anh dvha).

**Đọc log `SwFrame` (Claude 2026-12-03, 6 cấu hình × 4 lượt):**
- Khung chậm của `full`: ~300 / lượt, **74 % lúc KHÔNG vuốt** (`scrolling=false`); `noWidgets` chỉ ~24 / lượt. → widget làm Home vẽ lại cả khi đứng yên / lúc trang đang trôi về chỗ.
- Khung chậm lúc đứng yên dồn ở **100 ms đầu mỗi giây** (191 khung, các khoảng 100 ms khác ~60): trùng nhịp kim giây của đồng hồ (`RendererWidgetCell`: `delay` tới ranh giới giây rồi `tick++`).
- Pha tốn nhất: `issue` (RenderThread đẩy lệnh vẽ cho GPU) ~13 ms / khung chậm, `draw` ~3 ms, `anim` ~3 ms. Một khung = vẽ lại CẢ cửa sổ (nền mờ tĩnh, thẻ, icon) dù chỉ một kim giây đổi → trên Live 4 khung nào cũng ~25–30 ms.
- `noIconGlass` / `noIconShader` / `noRealGlass` không đổi đáng kể trên Live 4 (máy API 30 không có kính thật / kính icon API 33).

## Giả thuyết (chưa kiểm chứng, theo thứ tự đáng ngờ)

| # | Giả thuyết | Kiểm bằng |
|---|---|---|
| P1 | Nhịp của widget (kim giây mỗi giây, đổi ảnh mỗi `PHOTO_SWAP_SECONDS` = 10 s + crossfade 800 ms vẽ từng khung, ngăn xếp tự xoay) kích vẽ lại cả cửa sổ; cả widget ở trang KHÔNG hiện (trang dựng sẵn) cũng kích | công tắc mới `noWidgetTicks`; log đếm số lần nhịp theo trang hiện / không hiện |
| P2 | Mỗi khung đắt (`issue` ~13 ms) vì nền mờ tĩnh của thẻ / dock / thư mục (bitmap lớn, cắt bo) vẽ lại toàn bộ mỗi khung | `noFrosted` đứng riêng (chưa đo riêng) |
| P3 | Một loại widget cụ thể vẽ đắt (Screen Time icon, Lịch, ngăn xếp lồng pager) | đo lần lượt bỏ từng loại (công tắc `noWidgetKinds=…`) hoặc chủ dự án gỡ tạm |

## Task (đề xuất)

- [x] **Task 1 — đo khoanh vùng (không đổi hành vi):** thêm công tắc `noWidgetTicks` (tắt nhịp giây, đổi ảnh, crossfade; widget vẽ tĩnh) và `noWidgetKinds=<id,…>` (không vẽ các loại đó); log `SwTick` (loại widget, trang có đang hiện không) chỉ ở debug / `perf`. Chủ dự án đo: `full, noWidgetTicks, noFrosted, noWidgets` + từng loại.
- [x] **Task 2 — sửa theo số đo** (dự kiến, chốt sau Task 1): (a) nhịp của widget chỉ chạy khi trang của nó đang hiện và pager đứng yên (không chạy ở trang dựng sẵn / lúc đang vuốt); (b) tần suất đổi ảnh và crossfade (chủ dự án chốt), (c) nếu P2 đúng: giảm số lớp nền mờ vẽ mỗi khung (vd. cô lập phần tĩnh vào lớp `graphicsLayer` riêng để khung chỉ có kim giây không phải đẩy lại cả trang).
- [x] **Task 3 — đo lại** cùng kịch bản trên Live 4 + Oppo, so với số đầu vào và SW; ghi Kết quả đo.

## Trả lời của chủ dự án (2026-12-03 11:10)

1. Home 3 trang (ảnh chụp): trang 1 Đồng hồ III 2 × 2 (kim giây) + Lịch Tháng 2 × 2 + thư mục / app; trang 2 chỉ app + thư mục; trang 3 Lịch Tiếp theo 4 × 2, ngăn xếp 2 × 2 (Lịch Ngày), ngăn xếp 2 × 2 (Đồng hồ III), Thành phố 2 × 2 (kim giây), Giờ quốc tế 4 × 2 (4 mặt kim giây). Không có widget Ảnh → nhịp chính là **kim giây** (khoảng 7 mặt đồng hồ trên 2 trang).
2. Đổi ảnh 10 giây là chủ ý của anh dvha: giữ.

## Đã làm (2026-12-03, chưa build)

- **Task 1 (công tắc đo):** `noWidgetTicks` (tắt nhịp kim giây + đổi ảnh), `noTickGate` (nhịp như trước PF). Bỏ log `SwTick` dự kiến: script chỉ thu `SwFrame / SwPage / SwDock / SwSpot`, so Janky giữa các công tắc là đủ.
- **Task 2a (sửa P1, mặc định từ nay):** `LocalWidgetLive` (`ui/home/compose/WidgetLive.kt`): `HomeScreen` cung cấp cho mỗi trang `settledPage == trang && !isScrollInProgress`; ngăn xếp cung cấp thêm cho từng con (con bị che / đang vuốt ngăn xếp = đứng). `RendererWidgetCell`: nhịp kim giây và đổi ảnh chỉ chạy khi live; vào lại live thì vẽ ngay một lần. Kim giây mọi ô nghe chung `SecondTicker` (một `SharedFlow` trên luồng chính) → mọi kim đổi trong CÙNG một khung mỗi giây (trước: mỗi ô một vòng `delay`).
- ~~Đánh đổi: lúc vuốt trang, kim giây đứng~~ → sửa 11:38 (chủ dự án, theo app mẫu): kim giây chạy khi trang hiện trên màn kể cả lúc vuốt; chỉ trang ngoài màn (dựng sẵn) đứng.

## Đo lần 2 (chủ dự án 2026-12-03 11:19, Live 4, `swipe -Pages 3`, CSV `20261203-111915-Live4-swipe.csv`)

| Cấu hình | Janky % | p95 | p99 | > 33 ms |
|---|---|---|---|---|
| full (có Task 2a) | 18,36 | 23,7 | 30,3 | 7 |
| noTickGate (như trước PF) | 19,8 | 24,3 | 32,3 | 9 |
| noWidgetTicks | 19,51 | 23,3 | 29 | 5 |
| noFrosted | 20,04 | 23,7 | 31,3 | 8,3 |
| noWidgets | 12,57 | 20,7 | 24 | 0 |

**Đọc (Claude):** P1 SAI phần lớn: tắt hẳn nhịp kim giây gần như không đổi; Task 2a giảm ít (19,8 → 18,4 %, khung > 33 ms 9 → 7), giữ vì vẫn đúng. P2 (nền mờ) SAI trên Live 4. Log: khung chậm dồn ở **trang 3** (nhiều widget) cả lúc đứng yên (207 / 567 ở `full`, 158 ở `noWidgetTicks`), pha `issue` ~13 ms; lúc đứng yên ở trang 3 vẫn có hoạt ảnh không phải kim giây: chấm ngăn xếp hiện / mờ khi trang dừng (`DOTS_FADE_MS` × 2), Xoay vòng thông minh khi tới trang (`onStackArrive` → `animateScrollToPage`). **Mỗi khung vẫn ~30 ms vì cả trang phát lại hàng trăm lệnh vẽ** (vạch / số của ~7 mặt đồng hồ, 2 lịch tháng): giá MỖI KHUNG mới là gốc, không phải số khung. Kể cả `noWidgets` cũng 12,6 % (thoái lui so với SW 0,02 % — làm sau widget).

- **Task 2b (code 2026-12-03):** widget nền đặc (`WidgetRenderer.cardColor() != null`: đồng hồ, lịch, Screen Time, Pin…) vẽ vào lớp riêng (`graphicsLayer { compositingStrategy = Offscreen }` = hardware layer): HWUI giữ ảnh lớp giữa các khung, chỉ vẽ lại lớp khi widget đó đổi. Widget nền kính không đổi (kính lấy mẫu nền đổi theo vị trí). Công tắc `noWidgetLayer`. Bộ nhớ thêm: mỗi widget một ảnh cỡ thẻ (2 × 2 ~0,9 MB, 4 × 2 ~1,8 MB ở 1080p).

## Đo lần 3 + 4 (chủ dự án 2026-12-03, Live 4, `swipe -Pages 3`; CSV `20261203-114918` = trước sửa 11:38, `20261203-121159` = sau sửa 11:38)

| Cấu hình | Janky % lần 3 | lần 4 | p99 lần 3 | lần 4 |
|---|---|---|---|---|
| full (lớp riêng + nhịp chỉ trang hiện) | 17,4 | 19,76 | 26,7 | 28,3 |
| noWidgetLayer | 20,39 | 19,47 | 30,7 | 29 |
| noWidgetLayer+noTickGate (như trước PF) | 21,32 | 19,37 | 30,7 | 30,7 |
| noWidgets | 13,39 | 12,25 | 24,7 | 24,3 |

**Đọc log (Claude):** số Janky dao động ±4 điểm giữa các lượt nên đọc thêm vị trí khung chậm. Lớp riêng (Task 2b) giảm mạnh khung chậm lúc ĐỨNG YÊN: trang 3 đứng yên 166 → 74 (lần 3), 131 → 51 (lần 4); trang 1 đứng yên 72 → 11. Lần 4 (kim giây chạy cả lúc vuốt) dồn khung chậm sang lúc VUỐT qua trang 2–3 (`full` 133 + 140 so với 66 + 34 ở lần 3): mỗi giây phải vẽ lại lớp của mọi đồng hồ đang hiện ngay giữa lúc vuốt. Giá mỗi khung chậm vẫn ~28 ms, `issue` ~12 ms; `noWidgets` vẫn ~10 ms `issue` → phần nền (icon, thư mục, dock) mới là phần lớn giá mỗi khung, chưa rõ nguồn.

## Đo lần 5 (chủ dự án 2026-12-03 13:51, Live 4, `-Rounds 5`, CSV `20261203-135136`): máy nguội sau nghỉ trưa

| Cấu hình | Janky % | p50 | p95 | p99 |
|---|---|---|---|---|
| noWidgets | 0 | 5 | 8 | 10 |
| noWidgets+noFrosted | 0,04 | 5 | 7 | 9 |
| full | 0,36 | 5,4 | 9 | 12,4 |
| full+noFrosted | 0,32 | 5 | 8,8 | 13,2 |

p50 MỌI cấu hình 9–10 → 5 ms (cả `noWidgets`), chủ dự án xác nhận các lần đo đều không bật cột HWUI, cùng cắm sạc, bản `perf`, không khởi động lại → điều kiện máy (nhiệt / xung CPU–GPU) quyết định phần lớn số đo; app ta có ít dư hơn app mẫu nên khi máy chậm lại thì vượt 16,7 ms trước. **So sánh phải đo app mẫu cùng phiên:** `measure-home.ps1` thêm cấu hình `ref:<package>` (đo launcher khác cùng kịch bản, xen kẽ; đặt lại app ta cuối phiên).

## Đo lần 6 — so app mẫu cùng phiên (chủ dự án 2026-12-03 14:23, Live 4 máy ấm, `-Rounds 5`, CSV `20261203-142328`)

| Cấu hình | Janky % | p50 | p95 | p99 | > 33 ms | Khung |
|---|---|---|---|---|---|---|
| full (PF: lớp riêng + kim giây chạy cả lúc vuốt) | 15,61 | 9,4 | 21,8 | 27 | 2,8 | ~1330 |
| app mẫu `com.launcher.ios27.liquid.glass` (bỏ vòng 4: hộp thoại che) | 7,45 | 5,8 | 17,5 | 22,8 | 4,5 | ~970 |
| noWidgetLayer+noTickGate (trước PF) | 19,07 | 9,8 | 22,6 | 29,6 | 5,6 | ~1340 |

**Đọc:** PF giảm 19,1 → 15,6 %, khung > 33 ms 5,6 → 2,8 (app mẫu 4,5: cú khựng lớn ta đã ít hơn). Còn cách app mẫu ~2 lần ở Janky vì (1) **giá mỗi khung**: p50 9,4 so với 5,8 ms; (2) ta vẽ **nhiều khung hơn ~37 %** cùng kịch bản (~1330 so với ~970): có thứ vẽ khi app mẫu đứng yên. Log `full`: khung chậm dồn lúc VUỐT qua trang 2–3 (175 + 101 / 408) = kim giây của ~6 mặt đồng hồ vẽ lại giữa lúc vuốt (phương án a).

**Chủ dự án 14:41:** chọn phương án **(b)**: kim giây đứng chỉ khi ngón tay đang kéo pager / ngăn xếp (`pagerDragged`, `swiping`); trang trôi về chỗ vẫn chạy. Dọn log + công tắc xong mới commit một lần.
- **Task 3a (code 14:41):** (b) ở `HomeScreen` + `HomeStackCell`; công tắc `noLabelShadow` (bỏ bóng nhãn icon) để đo giá nền mỗi khung; đo kịch bản `idle` so app mẫu để đếm khung vẽ khi đứng yên.

## Đo lần 7 (chủ dự án 2026-12-03 14:52 / 15:01, Live 4, có (b); CSV `20261203-145230-swipe`, `20261203-150140-idle`)

| Cấu hình (swipe, 3 vòng) | Janky % | p50 | p95 | > 33 ms |
|---|---|---|---|---|
| full | 15,68 (vòng 2–3: 12,8) | 9,7 | 21,7 | 2 |
| app mẫu | 10,3 | 6,3 | 18 | 4,7 |
| noLabelShadow | 11,91 | 9 | 20,3 | 2,3 |
| noWidgets+noLabelShadow | 10,66 | 8 | 19 | 0 |

| Cấu hình (idle 10 s) | Khung | p50 |
|---|---|---|
| full | 20 | 14–17 |
| app mẫu | ~175 | 6 |
| noWidgets | 0 | — |

**Đọc:** bỏ widget thì ta ≈ app mẫu (10,7 so với 10,3 %); khoảng cách còn lại do widget. Đứng yên: 20 khung / 10 s = **2 khung mỗi nhịp kim giây** (vòng `do … while (isAnimating)` của `RendererWidgetCell` luôn vẽ thêm 1 khung sau mỗi nhịp) → sửa: chỉ vẽ thêm khi renderer đang có hiệu ứng. Bóng chữ nhãn: lệch trong nhiễu đo, giữ bóng.

## Đo lần 8 (chủ dự án 2026-12-03 15:11 / 15:18, Live 4, sau sửa vòng `do … while`; CSV `20261203-151108-swipe`, `20261203-151827-idle`)

| Vòng | full | app mẫu | noWidgets |
|---|---|---|---|
| 1 | 18,84 % | 8 % | 10,89 % |
| 2 | 13,09 % | 2,9 % | 0 % |
| 3 | 0,15 % | 2,8 % | 0 % |
| cuối (full) | 0,08 % | | |
| TB | 10,69 % (p50 7,7) | 4,57 % (p50 5,3) | 3,63 % |

Đứng yên 10 s: full **10 khung, p50 6 ms, 0 % Janky** (trước sửa: 20 khung, p50 14–17 ms); app mẫu ~195 khung, p50 5 ms.

**Đọc:** sửa vòng vẽ thừa đạt (đúng 1 khung mỗi giây, khung rẻ). Lượt vuốt: máy đổi trạng thái NGAY trong phiên — vòng đầu (vừa ép biên dịch xong, máy nóng / bận) chậm, vòng 3 + cuối nhanh. Ở trạng thái nhanh ta tốt hơn app mẫu (0,15 so với 2,8 %); ở trạng thái chậm ta còn ~2 lần app mẫu (13–19 so với 3–8 %), phần chênh do trang có widget. Mọi phiên trước đều có vòng 1 xấu nhất → phương pháp đo: chờ máy nguội sau bước ép biên dịch.

**Chủ dự án 15:26:** nhìn cột HWUI, app mẫu vẫn đẹp hơn nhiều, nhất là lúc **từ Home vào Thư viện ứng dụng / Today View** — đoạn này chưa đo / chưa tối ưu. → `measure-home.ps1` thêm kịch bản `today` (trang 1 vuốt phải mở Today, vuốt trái đóng) và `library` (vuốt tới trang cuối, thêm một lần mở Thư viện, vuốt phải đóng, về trang 1), tham số `-RefPages` cho số trang của app mẫu. Đo trước, tối ưu sau (Task 4).

## Đo lần 9 — Today / Thư viện (chủ dự án 2026-12-03 15:30 / 15:33, Live 4, **bật cột HWUI**; CSV `20261203-153021-today`, `20261203-153315-library`)

| Kịch bản | App ta Janky % (p50 / p95 / p99) | App mẫu |
|---|---|---|
| today | 14,2 (9 / 23 / 34) | 2,18 (5 / 6 / 44) ở vòng 1; vòng 2 hỏng, vòng 3 18,8 % (522 khung, có thể lệch) |
| library | 6,96 (7 / 19 / 32), khung > 33 ms 15 | 12,16 (6 / 18 / 32), > 33 ms 11 |

**Đọc log (app ta):** khung chậm của today / library đều lúc hoạt ảnh mở / đóng, tổng 33–60 ms nhưng các pha CPU nhỏ (`issue` 6–8, `draw` ~1,3 ms); phần lớn là `swap` 10–27 ms + thời gian không tính = **chờ GPU** (tô màn). Dưới API 31 lúc Today / Thư viện trượt vào: Home (nền màu gốc + ảnh nền + lưới + dock) + nền Today (ảnh nền mờ toàn màn + 2 lớp màu + ghi lớp `layerBackdrop` cho kính mờ của thẻ) + thẻ → nhiều lượt tô kín màn mỗi khung.
- **Task 4a (code 15:40):** Today / Thư viện mở HẲN thì không vẽ lớp Home phía dưới (`noOverlayCull` = như trước); công tắc đo `flatOverlayBg` (nền Today / Thư viện dưới API 31 là màu phẳng, thẻ không kính mờ) để đo giá nền mờ lúc mở / đóng.

## Đo lần 10 — Today / Thư viện (chủ dự án 2026-12-03 15:50 / 15:56, Live 4, bật cột HWUI, máy ở trạng thái chậm; CSV `20261203-155011-today`, `20261203-155634-library`)

| Cấu hình | today Janky / p99 / > 33 ms | library Janky / p99 / > 33 ms |
|---|---|---|
| full (có cull) | 32,1 / 46,3 / 17 | 24,9 / 51 / 47,3 |
| noOverlayCull | 29,3 / 41 / 11,7 | 25,5 / 45,7 / 49,7 |
| flatOverlayBg (nền + thẻ không mờ) | 31 / 32 / **3** | 20,4 / 32,7 / **15,3** |
| app mẫu | 30,7 / 47,7 / 8,3 | 26,9 / 42 / 29,7 |

**Đọc:** cùng phiên, Janky ta ≈ app mẫu (today 32 so với 31, library 25 so với 27). Khác biệt còn lại là **cú khựng lớn** (> 33 ms): ta nhiều hơn app mẫu, và bỏ nền mờ làm chúng gần hết (17 → 3, 47 → 15). Cull: nằm trong nhiễu, giữ (đúng về lý, không đổi hình). → tách công tắc: `flatOverlayBg` chỉ còn bỏ ảnh nền mờ toàn màn, `noOverlayCardFrosted` bỏ kính mờ của thẻ / ô; vỏ Today / Thư viện đọc `shown` (derivedStateOf) trong pha vẽ thay cho tiến độ (không vẽ lại mỗi khung vuốt).

## Đo lần 11 + chốt (chủ dự án 2026-12-03 16:19 / 16:25, Live 4, bật cột HWUI; CSV `20261203-161946-today`, `20261203-162535-library`)

| Cấu hình | today Janky / p99 / > 33 ms | library Janky / p99 / > 33 ms |
|---|---|---|
| full | 37,4 / 42 / 16 | 25,9 / 40,7 / 37 |
| flatOverlayBg (bỏ ảnh nền mờ toàn màn) | 34,3 / 36,7 / 6,7 | 25,2 / 44,3 / 41,7 |
| noOverlayCardFrosted (bỏ kính thẻ / ô) | 31,5 / 34 / **4** | 25 / 34 / **19** |
| app mẫu | 34 / 49 / 6,7 | 31,2 / 39,3 / 21,7 |

**Kết luận:** cú khựng lớn lúc mở / đóng Today / Thư viện dưới API 31 do **kính mờ tĩnh của thẻ / ô**; Janky ta ≈ app mẫu cùng phiên. Chủ dự án chọn **giữ kính**, ghi backlog **B43**.

**Chốt (2026-12-03):** dọn hết công tắc tạm của PF (`noTickGate`, `noWidgetTicks`, `noWidgetLayer`, `noLabelShadow`, `noOverlayCull`, `flatOverlayBg`, `noOverlayCardFrosted`); giữ: `LocalWidgetLive` (trang hiện + ngón không kéo), `SecondTicker`, widget nền đặc vào hardware layer, bỏ khung vẽ thừa sau mỗi nhịp, không vẽ Home dưới Today / Thư viện mở hẳn, vỏ Today / Thư viện đọc `shown`. Script đo: `ref:<package>`, `-RefPages`, kịch bản `today` / `library`, `-CooldownSec` 20. `AGENTS.md` (Đo hiệu năng), `lessons/startup-performance.md` mục PF, BACKLOG B42 xong + B43.

## Câu hỏi (đã trả lời, giữ để tra)

1. Ba trang Home của bạn có những widget nào (đặc biệt: đồng hồ có kim giây, widget Ảnh, ngăn xếp, Screen Time, Lịch 4 × 2)? Để Task 1 đo đúng loại.
2. Widget Ảnh đổi ảnh mỗi **10 giây** (`PHOTO_SWAP_SECONDS`, có crossfade 800 ms); chuỗi cũ của tính năng ghi "mỗi giờ". 10 s là chủ ý (anh dvha "Optimal: Gallery Widget") hay để thử? Đổi thưa hơn giảm hẳn số khung vẽ lại.

## Nhật ký

| Ngày | Việc | Commit | Kiểm |
|---|---|---|---|
| 2026-12-03 | Ghi số đo của chủ dự án, đọc log `SwFrame`, viết giả thuyết + Task; chờ duyệt | | |
| 2026-12-03 | Plan duyệt 11:10; Task 1 (công tắc `noWidgetTicks`, `noTickGate`) + Task 2a (nhịp widget chỉ ở trang đang dừng, kim giây dùng chung) code xong, chưa build | | |
| 2026-12-03 | Đo lần 2: nhịp kim giây / nền mờ không phải gốc; khung đắt vì phát lại lệnh vẽ widget. Task 2b: widget nền đặc vẽ vào hardware layer (`noWidgetLayer`), chưa build | | |
| 2026-12-03 | Đo lần 3 + 4: lớp riêng giảm khung chậm lúc đứng yên (giữ); kim giây chạy lúc vuốt dồn khung chậm sang lúc vuốt; giá nền mỗi khung chưa rõ | | |
| 2026-12-03 | Chủ dự án 11:38: app mẫu vẫn chạy kim giây của trang đang lướt tới → nhịp widget chạy khi trang HIỆN trên màn (kể cả một phần lúc vuốt), chỉ trang ngoài màn đứng; ngăn xếp tương tự. Chưa build | | |
| 2026-12-03 | Đo lần 11; chủ dự án 16:38 chốt: giữ kính thẻ (B43), dọn công tắc tạm, commit một lần | (xem `git log`) | Đạt theo số đo cùng phiên |
