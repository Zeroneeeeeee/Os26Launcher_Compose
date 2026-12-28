# Tài liệu Os26Launcher — mục lục

> Mục lục tài liệu chung của nhóm. Nội dung viết tiếng Việt, tên file tiếng Anh ([Workflow.md](Workflow.md) mục 7).

## Đọc trước

| File | Khi nào đọc |
|---|---|
| [AGENTS.md](AGENTS.md) | Quy ước chung (đặt tên, build, kiểm trên máy, viết docs) và mục lục bài học; agent AI đọc file này mỗi lần làm việc |
| [Workflow.md](Workflow.md) | Quy trình một tính năng: plan → code từng task → báo cáo → review, xác nhận |
| [plans/README.md](plans/README.md) · [plans/BACKLOG.md](plans/BACKLOG.md) | Plan đang mở / đã xong, việc còn lại |
| [lessons/README.md](lessons/README.md) | Bài học theo chủ đề (kính, kéo-thả, widget, tìm kiếm...) trước khi đụng vùng code đó |

## Tài liệu hiện hành

| Thư mục | File | Nội dung |
|---|---|---|
| `reference/` | [Launcher-Features.md](reference/Launcher-Features.md) | Khung tính năng, trạng thái từng mục |
| | [project_structure.md](reference/project_structure.md) | Kiến trúc, cấu trúc package, quyết định lớn |
| | [room-schema.md](reference/room-schema.md) | Bố cục Home trong Room: từng trường, luật đặt / dồn / gỡ (Q-list) |
| | [config-schema.md](reference/config-schema.md) | Cài đặt của người dùng nằm ở đâu (DataStore, khóa, mặc định), kho riêng như `today_widgets` |
| | [Figma-Draft.md](reference/Figma-Draft.md) | Đối chiếu thiết kế Figma v3 với app, cách đọc Figma |
| `research/` | [LauncherOS-LiquidGlass-RE.md](research/LauncherOS-LiquidGlass-RE.md) · [LauncherOS-ControlCenter-AppSwitcher-RE.md](research/LauncherOS-ControlCenter-AppSwitcher-RE.md) | Phân tích ngược app mẫu (theme Liquid Glass, Control Center, App Switcher) |
| `lessons/` | 10 file chủ đề | Bài học đã chắt lọc, ghi nhãn **đo được** / **đọc tài liệu** / **suy luận** |
| `plans/` | `<ID>-<slug>.md` | Plan từng tính năng. **Không dời / đổi tên** (hơn 300 đường dẫn trong docs và comment code) |
| `third_party/` | Giấy phép tài nguyên bên thứ ba | |

## Lịch sử (giữ để tra, không cập nhật)

| Chỗ | Nội dung |
|---|---|
| [LiquidGlass-Android.md](LiquidGlass-Android.md) · [LiquidGlass-Demo.md](LiquidGlass-Demo.md) | Thư viện kính cũ (đã gỡ ở JX 2026-11-20) và bản demo thời XML |
| [MultiAgent-Workflow.md](MultiAgent-Workflow.md) | Quy trình nhiều agent song song, ngừng từ 2026-11-16 |
| [Regression-Report-2026-11-05.md](Regression-Report-2026-11-05.md) | Báo cáo hồi quy repo XML |
| [knowledgements/](knowledgements/README.md) | Bản giải thích trước khi review của từng mốc, phần lớn thời repo XML |
| [Changes-2026-12-28.md](Changes-2026-12-28.md) | Đổi tên resource iOS / OS26, bỏ chữ Liquid Glass, tạm ẩn Trung tâm điều khiển |
| [report/](report/README.md) | Báo cáo rà soát 2026-11-10 và báo cáo sửa FX1–FX8 (repo XML) |
| `plans/` (phần lịch sử) | Plan chép từ repo XML, xem nhóm "Lịch sử repo XML" trong [plans/README.md](plans/README.md) |

Plan mới viết ở `plans/`; tài liệu đặc tả hiện hành ở `reference/`; phân tích app khác ở `research/`; bài học mới vào file chủ đề ở `lessons/`; kinh nghiệm mọi agent cần mỗi lần vào `AGENTS.md`.
