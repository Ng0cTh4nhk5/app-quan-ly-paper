# Báo cáo Các Vấn Đề Còn Tồn Đọng (Outstanding Issues)

**Dự án:** App Quản Lý Paper (RGMS)
**Cập nhật:** 2026-12-01 — sau đợt đồng bộ docs ↔ code (branch `bugfix/align-code-with-specs`)

Tài liệu này liệt kê các vấn đề kỹ thuật còn tồn đọng và vị trí của chúng trong mã nguồn.

---

## A. Còn mở

### A1. Unit test của các module Sprint N+1 đang lỗi (52 test)
**Mô tả:** `AdvanceServiceTest`, `ExtensionServiceTest`, `WithdrawServiceTest`, `BudgetAdjustmentServiceTest`, `ResultReportServiceTest` lỗi `UnnecessaryStubbing` / `NullPointerException` vì mock không khớp dependency thật của service (vd `nguoiDungRepo` null, stub repository không được dùng). Lỗi đã có sẵn trên `develop` (597503d), không do đợt sửa này gây ra.
**Vị trí:** `src/test/java/com/rgms/modules/{tamung,giahan,budget,detai}/service/`

### A2. Dynamic document config chưa gắn vào luồng đề tài
**Mô tả:** Đã có bảng/API cấu hình biểu mẫu và quy định hồ sơ (`bieu_mau_templates`, `document_requirement_configs`) nhưng `DeTai` chưa liên kết với `ResearchProgram`, và bước gửi hồ sơ (`HoSoHopLeGuard`) vẫn dùng luật cố định (có thuyết minh + ≥ 2 phản biện đề xuất) thay vì đọc cấu hình theo giai đoạn `DANG_KY`.
**Vị trí:** `modules/detai/entity/DeTai.java`, `modules/detai/fsm/guards/HoSoHopLeGuard.java`, `modules/admin/entity/DocumentRequirementConfig.java`

### A3. Tham số hệ thống chưa được đọc runtime
**Mô tả:** `cau_hinh_he_thong` lưu tham số theo kỳ (`deadline_treo_*`, `phan_bien_de_xuat_toi_thieu`...) nhưng scheduler và guard vẫn dùng hằng số trong code.
**Vị trí:** `modules/detai/scheduler/DeTaiScheduler.java`, `modules/detai/fsm/guards/HoSoHopLeGuard.java` (`MIN_PB_DE_XUAT`)

### A4. Luồng 2 (Nghiệm thu) và Luồng 3 (Quyết toán) chưa triển khai
**Mô tả:** `TopicState` chưa có `CHO_CHINH_SUA_SAU_NGHIEM_THU`, `CHO_QUYET_TOAN`, `DANG_QUYET_TOAN`, `CHO_HOAN_TRA_TAM_UNG`, `HOAN_TAT`, `KHONG_NGHIEM_THU`, `BI_THU_HOI`; FSM đánh dấu `CHO_NGHIEM_THU` / `DA_NGHIEM_THU` là TODO. Thống kê kỳ (`hoanTat`) vì vậy luôn bằng 0.
**Vị trí:** `shared/enums/TopicState.java`, `modules/detai/fsm/FsmService.java`, `modules/admin/service/KyNckhService.java` (`COMPLETED_STATES`)

### A5. Testcontainers cũ so với Docker Engine 29
**Mô tả:** Testcontainers 1.19.8 dùng Docker API cũ; Docker Engine 29+ từ chối (`Status 400`). Tạm thời ép `api.version=1.44` trong cấu hình surefire của `pom.xml` (yêu cầu Docker Engine ≥ 25). Nên nâng Testcontainers rồi bỏ cấu hình này.
**Vị trí:** `pom.xml` (`testcontainers-bom`, `maven-surefire-plugin`)

### A6. Secret mặc định
**Mô tả:** `application.yml` vẫn có JWT secret mặc định cho dev (`JWT_SECRET`). Môi trường thật bắt buộc đặt `JWT_SECRET` và `DB_PASSWORD`. Mật khẩu DB cũ từng nằm trong `application.yml` (đã gỡ) vẫn còn trong lịch sử git → cần đổi mật khẩu.

### A7. Frontend chỉ cho `ADMIN` vào trang quản trị
**Mô tả:** Backend và spec Luồng Admin cho `NCKH` cấu hình chương trình, quy định hồ sơ và kỳ NCKH, nhưng router FE đặt `requiresRole: 'ADMIN'` cho toàn bộ `/admin/*`, nên người dùng NCKH chưa có giao diện để làm việc này.
**Vị trí:** `frontend/src/router/index.js` (route `/admin`)

---

## B. Đã xử lý

| # | Vấn đề cũ | Trạng thái |
|---|---|---|
| 1 | Hai entity `NguoiDung` cùng map bảng `nguoi_dung` | Đã gộp — chỉ còn `modules/nguoidung/entity/NguoiDung.java` (Long id). |
| 2 | Package repository UUID cũ `detai/repository/` | Đã xoá. |
| 3 | Thiếu unit test FSM guard | Đã có `src/test/java/com/rgms/modules/detai/guards/*GuardTest.java`; guard nằm ở `modules/detai/fsm/guards/` và nay được `ResearchTopicService` gọi thật. |
| 4 | Hai entity cùng map bảng `ky_nckh` (`detai.entity.KyNCKH` và `admin.entity.KyNckh`) | Đã gộp vào `admin.entity.KyNckh`; `GET /api/v1/ky-nckh` giữ nguyên response. |
| 5 | Admin API check role `NCKH_STAFF` không tồn tại; DB constraint dùng `PHONG_KE_TOAN` | Chuẩn hoá 7 role theo glossary (V023). |
| 6 | Migration V007 và V021 cùng tạo `cau_hinh_he_thong`; V022 seed id cố định không đẩy sequence; V020 làm mất FK `de_tai.ky_nckh_id` | Sửa V021 (drop bảng cũ), V023 (setval + FK). DB mới chạy đủ V001–V023. |
