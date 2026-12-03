# Báo cáo Các Vấn Đề Còn Tồn Đọng (Outstanding Issues)

**Dự án:** App Quản Lý Paper (RGMS)
**Cập nhật:** 2026-12-04, cuối Stage 0 (branch `feature/foundation-cleanup`)

Sổ vấn đề đầy đủ của Stage 0 (mục A–H, ~80 vấn đề) đã được xử lý hoặc ghi lý do trong kế hoạch Stage 0.
File này chỉ giữ **việc còn mở** và việc thuộc stage sau.

---

## A. Còn mở — thuộc stage sau

### A1. Luồng 2 (Nghiệm thu) — Stage 1
`TopicState` đã có đủ trạng thái Luồng 2/3 nhưng chưa có event/transition cho `CHO_NGHIEM_THU → …`.
Đầu vào cần có trước khi code:
- Viết `docs/reality/analysis/state-machine-luong-2.md` (hiện chưa có; dùng tạm bảng §3 của `state-machine.md` + `docs/specs/luong-2/`).
- Chốt câu hỏi mở Q-L2-01..03 trong `docs/specs/luong-2/ke-hoach.md`.
- Tài khoản tạm hội đồng (`temp_{member_id}_{project_code}`, hết hạn 7 ngày sau phiên — NFR §5); `nguoi_dung.don_vi_id` đã cho NULL (V025).
- Mã audit lập hội đồng đang lệch: `LAP_HOI_DONG_NT` (gd-2-1) và `LAP_HOI_DONG_NGHIEM_THU` (audit-log.md) — chọn một.
- `review-council.yaml` định nghĩa lại `/topics/{id}/review-result` khác nghĩa Luồng 1 → đặt đường dẫn riêng.

### A2. Luồng 3 (Quyết toán) — Stage 2
Chưa có bảng quyết toán, hoá đơn, thu hồi tạm ứng; `hop_dong` thiếu trạng thái thanh lý và `bien_ban_thanh_ly_path`; CHECK `feedback.loai` thiếu loại nghiệm thu/quyết toán; GUARD-4 điều chỉnh dự toán (đã quyết toán) để Stage 2. Cần viết `state-machine-luong-3.md`.

### A3. Luồng ngang — Stage 3
Quản lý người dùng (tạo/khoá/mở khoá, đổi mật khẩu lần đầu `phai_doi_mat_khau`, đăng nhập bằng email), audit log viewer + xuất file, dashboard lãnh đạo, notification system (nhắc hạn trước khi treo, cấu hình email template). Hiện `HOI_DONG` và `LANH_DAO` đăng nhập được nhưng chỉ thấy trang `/chua-ho-tro`.

## B. Còn mở — kỹ thuật

### B1. Đổi mật khẩu DB đã lộ trong lịch sử git
Mật khẩu PostgreSQL cũ từng nằm trong `application.yml` (đã gỡ). Cần đổi mật khẩu ở mọi môi trường đã dùng nó. Môi trường thật bắt buộc đặt `JWT_SECRET`, `DB_PASSWORD` (app không khởi động nếu thiếu JWT secret).

### B2. Nợ cấu trúc ghi lại, chưa làm
- Trang chi tiết lớn và trùng nhau: `pages/gv/ChiTietDetai.vue`, `pages/nckh/ChiTietDetai.vue` (~860 dòng mỗi file), `pages/gv/XemHopDong.vue` (~790). Tách theo section khi làm Luồng 2 (sẽ thêm tab nghiệm thu).
- 5 layout (`layouts/*Layout.vue`) lặp phần sidebar/topbar → gộp một `AppShell` + cấu hình menu theo vai trò.
- Response không thống nhất: module admin bọc `ApiResponse<T>`, các module khác trả DTO trần (axios đã unwrap cả hai). Thống nhất khi có lý do đổi contract.
- Tên package không đồng nhất (`ctrl`/`controller`, `repo`/`repository`).
- Màn hẹp: sidebar ẩn ngoài màn hình nhưng link vẫn nhận Tab — thêm `inert` khi menu đóng (làm cùng việc gộp layout).

### B3. Câu hỏi nghiệp vụ chưa chốt
- Hết **ngày kết thúc nhận đăng ký** của kỳ có tự chặn tạo/gửi đề tài không? Spec GĐ 0.2 chỉ ghi "ngày đóng cổng nhận hồ sơ mới"; code hiện chặn theo trạng thái kỳ (`DANG_MO`), Admin đóng kỳ thủ công.
- `CAP_NHAT_CAU_HINH`: gd-0-1 ghi mức `INFO`, danh mục `luong-ngang/audit-log.md` ghi `WARNING` — code theo danh mục (`WARNING`).

---

## C. Đã xử lý trong Stage 0 (tóm tắt)

| Nhóm | Kết quả |
|---|---|
| Luồng 1 | Các nhánh (bổ sung hồ sơ, sửa thuyết minh + phản biện lại, GV yêu cầu sửa HĐ, rút đề tài có/không tạm ứng, từ chối, gia hạn, điều chỉnh dự toán) có integration test; luồng chính và sub-flow GĐ 1.7 đã chạy thật trên trình duyệt. Duyệt toàn bộ theo từng vai trò là cổng Stage 0 (bước 8). |
| Bảo mật | Đăng nhập thật (bcrypt cost 12, khoá tài khoản, JWT 8h, rate limit), tài khoản test chỉ ở `db/dev` (profile `devdata`), `@PreAuthorize` mọi controller, phạm vi xem đề tài tập trung ở `TopicAccessPolicy`, tải file kiểm quyền, upload kiểm nội dung thật. |
| FSM | Mọi đổi trạng thái qua `FsmService`; scheduler chạy (`@EnableScheduling`) với mốc vào trạng thái; `can-actions` dẫn xuất từ FSM; optimistic lock `@Version`. |
| DB | V025–V027: audit cấp hệ thống, unique pending, `@Version`, bỏ dữ liệu mẫu khỏi production. |
| Email | Đúng biến template, gửi sau commit, bất đồng bộ, người nhận theo vai trò đang hoạt động; test không gửi mail thật. |
| Audit | `AuditLogWriter` dùng chung (meta JSON qua ObjectMapper); thao tác quản trị ghi audit cấp hệ thống. |
| Test | Integration test Testcontainers đi qua HTTP + JWT thật (thay unit test mock-only); FE test cho store/util. |
| Line ending | `.gitattributes` `eol=lf`; index `app` và `docs` không còn CRLF. |
| Contract | `docs/contracts/api/openapi.generated.json` sinh từ code + bảng ánh xạ thiết kế → thật. |
