# Báo cáo Các Vấn Đề Còn Tồn Đọng (Outstanding Issues)

**Dự án:** App Quản Lý Paper (RGMS)
**Cập nhật:** 2026-12-02 — sau đợt cleanup/nền tảng (branch `feature/foundation-cleanup`, xếp trên `feature/dynamic-doc-config`)

Tài liệu này liệt kê các vấn đề kỹ thuật còn tồn đọng và vị trí của chúng trong mã nguồn.

---

## A. Còn mở

### A4. Luồng 2 (Nghiệm thu) và Luồng 3 (Quyết toán) chưa có transition
**Mô tả:** `TopicState` đã đủ 7 trạng thái Luồng 2/3 (khớp CHECK `chk_de_tai_trang_thai` của V003) và `FsmService` đã xử lý terminal mới (`HOAN_TAT`, `KHONG_NGHIEM_THU`, `BI_THU_HOI`), nhưng các state trung gian (`CHO_CHINH_SUA_SAU_NGHIEM_THU`, `CHO_QUYET_TOAN`, `DANG_QUYET_TOAN`, `CHO_HOAN_TRA_TAM_UNG`) chưa có event/transition — mọi event đều trả `FSM_INVALID_TRANSITION`. Cần thêm `TopicEvent` + guard theo `docs/reality/analysis/state-machine.md`, `state-machine-luong-2.md`, `state-machine-luong-3.md`.
**Vị trí:** `shared/enums/TopicEvent.java`, `modules/detai/fsm/FsmService.java` (các `TODO Luồng 2/3`)

### A6. Secret mặc định
**Mô tả:** `application.yml` vẫn có JWT secret mặc định cho dev (`JWT_SECRET`). Môi trường thật bắt buộc đặt `JWT_SECRET` và `DB_PASSWORD`. Mật khẩu DB cũ từng nằm trong `application.yml` (đã gỡ) vẫn còn trong lịch sử git → cần đổi mật khẩu.

### A8. Kế toán chưa có API danh sách tạm ứng chờ duyệt
**Mô tả:** `pages/ketoan/DanhSachTamUng.vue` gọi `GET /api/v1/advances?status=CHO_DUYET`, nhưng backend chỉ có `GET /topics/{id}/advances`. Lỗi bị nuốt nên trang Kế toán luôn rỗng. Cần thêm endpoint list theo trạng thái cho `KE_TOAN` (và cập nhật contract `docs/contracts/api/modules/`).
**Vị trí:** `modules/tamung/ctrl/*Controller.java`, `frontend/src/pages/ketoan/DanhSachTamUng.vue`

### A9. Line ending chưa chuẩn hoá
**Mô tả:** Đã thêm `.gitattributes` (`eol=lf`) cho `app` và `docs`, nhưng chưa renormalize file cũ. Khi cần, chạy `git add --renormalize .` trong một commit riêng (diff lớn, chỉ đổi xuống dòng).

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
| 7 | A1 — 52 unit test Sprint N+1 lỗi mock | Đã sửa (`de0def1`); `mvn verify` 2026-12-02: 203 test xanh. |
| 8 | A2 — Dynamic document config chưa gắn luồng đề tài | `de_tai.chuong_trinh_id` + snapshot (V024), `HoSoRequirementService`; `HoSoHopLeGuard` đọc quy định theo giai đoạn `DANG_KY` và `phan_bien_de_xuat_toi_thieu` của kỳ. |
| 9 | A3 — Tham số hệ thống chưa đọc runtime | `DeTaiScheduler` đọc `deadline_treo_*_ngay` theo kỳ của từng đề tài (mặc định 90/30/30/30 theo spec, trước đó code dùng 30/30/14/7). |
| 10 | A5 — Testcontainers cũ so với Docker Engine 29 | Nâng `testcontainers-bom` 1.21.4, bỏ ép `api.version`. |
| 11 | A7 — FE chỉ cho `ADMIN` vào trang quản trị | `/admin/*` cho `ADMIN` + `NCKH`; NCKH xem read-only Kho biểu mẫu và Cấu hình tham số (backend chỉ cho ADMIN ghi). Sidebar NCKH có mục "Cấu hình". |
| 12 | `TopicState.DA_NGHIEM_THU` không có trong spec và bị CHECK DB từ chối | Đã bỏ; thêm đủ state Luồng 2/3 (xem A4). |
| 13 | Chưa có CI | `.github/workflows/ci.yml`: `mvn -B verify` + `npm test` + `npm run build`. |
