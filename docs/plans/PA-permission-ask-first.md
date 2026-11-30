# PA — Hộp xin quyền của app hiện trước hộp hệ thống, lời nhắn ngắn lại — Implementation Plan

> Làm theo `docs/AGENTS.md`. Task nhanh trên `master` (chủ dự án 2026-11-29 23:11). Claude code một mạch, chủ dự án build + kiểm tay. Không có test tự động.

**Bắt đầu:** 2026-11-29 · **Plan duyệt:** 2026-11-29 (yêu cầu trong chat)
**Trạng thái:** Xong 2026-11-29 (chủ dự án build + kiểm 23:29)

**Goal:** Bấm vào chỗ xin quyền (Vị trí, Danh bạ, Thông báo) thì LUÔN hiện hộp của app trước; bấm "Cấp quyền" trên hộp đó mới hiện hộp của hệ thống. Ca đã từ chối hệ thống 2 lần (bị chặn) giữ như cũ: "Cấp quyền" mở thẳng trang thông tin ứng dụng. Lời nhắn xin quyền và lý do viết ngắn lại.
**Architecture:** Chỉ sửa lõi dùng chung `core/permission/PermissionRequester` (PM); mọi màn gọi `request(...)` không đổi.

## Yêu cầu (chủ dự án)

| # | Yêu cầu |
|---|---|
| Y1 | Bấm xin quyền → hộp của app hiện luôn (trước đây chỉ hiện khi đã bị chặn) |
| Y2 | "Cấp quyền" trên hộp của app → hộp xin quyền của hệ thống |
| Y3 | Đã từ chối hệ thống 2 lần → như cũ: "Cấp quyền" mở thẳng trang Cài đặt (thông tin ứng dụng) |
| Y4 | Nội dung xin quyền + lý do ngắn lại |

## Ruling (Claude tự quyết)

| # | Ruling | Vì sao | Sai thì tốn |
|---|---|---|---|
| R1 | Một hộp cho cả hai ca; ca bị chặn thêm một dòng `perm_blocked_hint` ("Quyền đang bị tắt. Bấm Cấp quyền để bật trong Cài đặt.") | Người dùng cần biết vì sao bấm "Cấp quyền" lại mở Cài đặt thay vì hộp hệ thống | Bỏ dòng nhắc trong `showPermissionDialog` |
| R2 | Giữ luật PM: chạm ra ngoài hộp của app không làm gì; Back = "Đóng" | Thống nhất với hộp bị chặn đã duyệt (PM Y5, R3) | Đổi `dismissOnClickOutside` |
| R3 | `onResult` gọi đúng một lần: "Đóng"/Back → false; "Cấp quyền" chưa chặn → kết quả hộp hệ thống; "Cấp quyền" bị chặn → false (màn gọi đọc lại ở `onResume` như cũ) | Ca bị chặn trước đây trả false ngay lúc hiện hộp; nay trả lúc hộp đóng, màn gọi chỉ dựng lại nên không đổi hành vi | — |
| R4 | Giữ tên chuỗi `perm_blocked_*` (chỉ đổi nội dung) | Đổi tên phải sửa 9 file + code mà không thêm giá trị | Đổi tên sau |
| R5 | `dismissDialog()` (onDestroy) đóng hộp mà không gọi lại `onResult` | Tránh màn đã hủy dựng lại | — |

## Vùng file

**Sửa:** `core/permission/PermissionRequester.kt` (`request`, `dismissDialog`, `showPermissionBlockedDialog` → `showPermissionDialog(activity, kind, blocked, onGrant)`), `res/values*/strings.xml` × 9 (`perm_blocked_location/contacts/notifications_message` ngắn lại, thêm `perm_blocked_hint`).

## Kiểm tay (Oppo PKD130)

Xóa dữ liệu app (hoặc thu hồi quyền) trước khi thử.

1. Home → widget thời tiết "Vị trí hiện tại" chưa có quyền → bấm: hộp của app hiện (Cần quyền vị trí + 1 dòng lý do). "Đóng" → không có gì thêm. Chạm ra ngoài → hộp không đóng. Back → đóng.
2. Bấm lại → "Cấp quyền" → hộp hệ thống → Cho phép → vị trí tự cập nhật (như PM).
3. Thu hồi quyền, từ chối ở hộp hệ thống 2 lần → bấm lần 3: hộp của app có thêm dòng "Quyền đang bị tắt…"; "Cấp quyền" → trang thông tin ứng dụng. Cấp ở đó rồi quay lại → lần sau không còn hộp.
4. Lặp nhanh ở: Spotlight hàng mời Danh bạ, Cài đặt → Tìm kiếm (công tắc Danh bạ), Cài đặt → Vị trí (chọn "Tự động"), Cài đặt → Thời tiết (bật thông báo, Android 13+).
5. Hộp hệ thống: chạm ra ngoài ở lần đầu → lần bấm sau vẫn là hộp của app KHÔNG có dòng "Quyền đang bị tắt" (PM Review Focus 1).
6. Đổi ngôn ngữ app sang 1–2 ngôn ngữ khác, xem chữ không tràn.

---

### Task 1: Hộp của app hiện trước hộp hệ thống (Y1–Y3)

- [x] Step 1: `PermissionRequester.request`: chưa có quyền → `showPermissionDialog`; "Cấp quyền" → hộp hệ thống (chưa chặn) hoặc trang thông tin ứng dụng (bị chặn).
- [x] Step 2: `dismissDialog` không gọi lại `onResult` (R5).

### Task 2: Lời nhắn ngắn (Y4)

- [x] Step 1: 3 lời nhắn × 9 ngôn ngữ ngắn lại; thêm `perm_blocked_hint` × 9.
- [x] Step 2: `gradlew.bat lintDebug` không có `MissingTranslation` (chủ dự án chạy).

### Task 3: Docs (sau khi chủ dự án kiểm đạt)

- [x] Step 1: Bài học vào `lessons/permissions-and-device-testing.md`; `plans/README.md`, `BACKLOG.md` (B24).
- [x] Step 2: Commit `feat: show in-app permission dialog before the system prompt`.
