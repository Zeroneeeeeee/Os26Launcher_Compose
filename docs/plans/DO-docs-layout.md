# DO — Sắp lại thư mục `docs/` trước lần commit cuối — Plan

**Mục backlog:** B32 (chủ dự án 2026-12-01). **Bắt đầu:** 2026-12-01. **Trạng thái:** Xong 2026-12-01 (chủ dự án cho commit).

**Goal:** `docs/` có mục lục ở gốc; tài liệu hiện hành tách khỏi tài liệu lịch sử; mọi đường dẫn vẫn đúng.

## Quyết định (chủ dự án 2026-12-01)

- **Mức "vừa":** dời file ở gốc vào thư mục theo loại, chạy script sửa link trong docs và comment code; **không** dời `plans/` (hơn 300 đường dẫn trỏ vào).
- **Tài liệu lịch sử giữ nguyên chỗ, chỉ đánh dấu:** `LiquidGlass-Android.md` (thư viện đã gỡ ở JX), `LiquidGlass-Demo.md`, `MultiAgent-Workflow.md`, `Regression-Report-2026-11-05.md`, `knowledgements/`, `report/`. Không xóa file nào.

## Bố cục mới

| Chỗ | Nội dung |
|---|---|
| `docs/README.md` (mới) | Mục lục chung: đọc gì trước, tài liệu hiện hành, lịch sử |
| `docs/AGENTS.md`, `docs/Workflow.md` | Giữ ở gốc (quy ước làm việc, agent đọc mỗi lần) |
| `docs/reference/` | Tài liệu hiện hành: `Launcher-Features.md`, `project_structure.md`, `config-schema.md`, `room-schema.md`, `Figma-Draft.md` |
| `docs/research/` | Phân tích ngược app mẫu: `LauncherOS-ControlCenter-AppSwitcher-RE.md`, `LauncherOS-LiquidGlass-RE.md` |
| `docs/lessons/`, `docs/plans/` | Giữ nguyên |
| Gốc (lịch sử) + `knowledgements/`, `report/` | Giữ chỗ, thêm dòng đánh dấu "lịch sử" ở đầu file / README của thư mục |

## Task

- [x] Task 1: `git mv` 7 file; script sửa link Markdown (tính lại đường dẫn tương đối theo chỗ cũ / mới của cả file chứa link lẫn file đích) và chuỗi `docs/<tên>.md` trong docs + `app/src` + `tools`. Kiểm: số link hỏng sau = trước (35, toàn bộ là mẫu / code PowerShell / plan chỉ có ở repo XML).
- [x] Task 2: `docs/README.md`; đánh dấu lịch sử (4 file gốc, `knowledgements/README.md`, `report/README.md`); cập nhật quy ước trong `AGENTS.md`, `Workflow.md`, `plans/README.md`.
- [x] Task 3: Đồng bộ tài liệu hiện hành với code mới nhất (PU, SA, kéo icon giữ chỗ ngón tay): `reference/Launcher-Features.md`, `lessons/drag-and-layout.md`, BACKLOG.

## Nhật ký

| Ngày | Task | Việc | Ghi chú |
|---|---|---|---|
| 2026-12-01 | 1 | `git mv` 7 file vào `reference/` (5) và `research/` (2); script sửa link Markdown ở 65 file docs, chuỗi `docs/<tên>.md` ở 14 file code (chỉ comment) | Link hỏng trước 35 / sau 35 (cùng tập: 30 là code PowerShell bị nhận nhầm, 2 mẫu `<ID>-<slug>`, 3 plan chỉ có ở repo XML) |
| 2026-12-01 | 2 | `docs/README.md` (mục lục); dòng "Lịch sử" ở 4 file gốc; `knowledgements/README.md`, `report/README.md`; quy ước ở `AGENTS.md`, `Workflow.md` mục 7, `plans/README.md` | |
| 2026-12-01 | 3 | `reference/Launcher-Features.md` (mục 8: kéo icon giữ chỗ ngón tay; mục 23 mới: ngăn xếp + SA), `lessons/drag-and-layout.md`, BACKLOG (B32, B33, dòng kéo icon) | |
| 2026-12-01 | — | Chủ dự án build, kiểm, cho commit. Đóng plan, B32 sang "Đã xong" | |
