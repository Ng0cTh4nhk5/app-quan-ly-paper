# Kết quả Review API Contracts

> **Checklist áp dụng:** ba-sdd-dev-ready → SDD → API Specification  
> **Ngày review:** 2026-07-25  
> **Files được review:** `topic-lifecycle.yaml` · `budget-adjustment.yaml` · `budget.yaml` · `extensions.yaml` · `admin.yaml`

---

## Tổng hợp nhanh

| File | Trạng thái | Ghi chú |
|---|---|---|
| `budget-adjustment.yaml` | `[READY]` | Developer implement trực tiếp |
| `extensions.yaml` | `[READY]` | Đã fix 2 vấn đề nhỏ |
| `topic-lifecycle.yaml` | `[ĐÃ FIX]` | Đã thêm 4 endpoints GĐ 1.7, mở rộng schema |
| `budget.yaml` | `[ĐÃ FIX]` | Đã thêm version/status, AdvanceResponse, 4xx |
| `admin.yaml` | `[ĐÃ FIX]` | Đã viết lại hoàn toàn — 13 endpoints |

Tất cả contracts đã ở trạng thái READY. Developer có thể implement trực tiếp.

---

## Chi tiết từng file

### 1. `budget-adjustment.yaml` — `[READY]` (không cần sửa)

Contract đầy đủ nhất trong bộ 5 file. Guards ghi rõ trong description, error examples có message cụ thể. Optimistic Locking qua `basedOnProposalVersion` được document rõ.

**Lưu ý khi implement:**
- `basedOnProposalVersion` phải bằng `BudgetProposal.version` hiện tại (lấy từ `GET /topics/{id}/budget-proposal`).
- Khi `decision == REJECTED`, `feedback` bắt buộc (validate ở Service layer, không chỉ dựa frontend).

---

### 2. `extensions.yaml` — `[READY]` (đã fix)

**Đã fix:**
- Bulk endpoint đổi thành `POST /extensions/bulk` (bỏ `{id}` không chuẩn REST).
- Thêm `403` + phân quyền cho `GET /topics/{id}/extensions`.
- Thêm Guard documentation: role==NCKH_STAFF cho bulk.

**Lưu ý khi implement:**
- Câu hỏi mở: Nếu NCKH duyệt với `newEndDate` < `proposedEndDate` GV xin, có hợp lệ không? Hỏi BA trước khi viết validation rule này.

---

### 3. `topic-lifecycle.yaml` — `[READY]` (đã fix)

**Đã thêm 4 endpoints GĐ 1.7:**

| Endpoint | F-Spec | Actor |
|---|---|---|
| `PATCH /advances/{id}/review` | F-KT-01 | Kế toán duyệt/từ chối tạm ứng |
| `POST /topics/{id}/result-reports` | F-GV-12 | GV nộp báo cáo + minh chứng |
| `PATCH /topics/{id}/confirm-eligible` | F-NK-14 | NCKH xác nhận → chuyển Cho_Nghiem_Thu |
| `POST /topics/{id}/withdraw` | F-GV-13 | GV tạo yêu cầu rút đề tài |

**Đã mở rộng `TopicDetailResponse`:** thêm `ngayKetThuc`, `kyNckhId`, `kyNckhName`, `tongKinhPhi`, `tongTamUngDaGiaiNgan`, `linhVucTen`, `hopDongId`, `trangThaiHopDong`, `nguonChoHoanTra`, `statusHistory[]`, `taiLieu[]`, `phanBien[]`.

**Đã thêm:** filter params `search`, `kyNckhId`, `sort` cho `GET /topics`. 4xx đầy đủ cho tất cả endpoints.

---

### 4. `budget.yaml` — `[READY]` (đã fix)

**Đã fix:**
- `BudgetProposalResponse` có `version` (bắt buộc cho Optimistic Locking) + `status`.
- `BudgetItem` có `category`, `quantity`, `unitPrice`, `unit`.
- `AdvanceRequestResponse` schema đầy đủ với `dotThu`.
- `GET /topics/{id}/advances` endpoint mới.
- 4xx đầy đủ: `400 BUDGET_EXCEEDS_LIMIT`, `400 ADVANCE_EXCEEDS_LIMIT`, `409 ADVANCE_PENDING_EXISTS`.

**Lưu ý khi implement:**
- `dotThu` (số đợt) tự tăng theo từng đề tài — logic trong Service, không phải DB auto-increment.
- `AutoCheckEngine` chạy **đồng bộ** — trả về kết quả ngay trong response `POST /topics/{id}/settlement`.
- Tại 1 thời điểm chỉ được có 1 đề nghị ở trạng thái `CHO_DUYET` per đề tài.

---

### 5. `admin.yaml` — `[READY]` (đã viết lại hoàn toàn)

**Đã viết lại từ đầu với 13 endpoints:**

| Nhóm | Endpoints |
|---|---|
| Chương trình NCKH (F-AD-01) | `GET /admin/research-programs`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| Biểu mẫu (F-AD-02) | `GET /admin/templates`, `POST` (multipart) |
| Quy định hồ sơ (F-AD-03) | `GET /admin/research-programs/{id}/document-requirements`, `POST` |
| Kỳ NCKH (F-AD-04/05/06) | `GET /admin/nckh-cycles`, `POST`, `GET /{id}`, `PATCH /{id}/open`, `PATCH /{id}/close` |
| System Config (F-AD-10) | `GET /admin/nckh-cycles/{id}/system-config`, `PUT` |

**Quyết định đã xác nhận:**
- `CauHinhHeThong` lưu **per-KyNCKH** (không phải global).
- `PUT /admin/nckh-cycles/{id}/system-config` — roles: **ADMIN + NCKH_STAFF** (cả hai).

**Schemas đã define:** `ResearchProgramResponse`, `TemplateResponse`, `DocumentRequirementResponse`, `NckhCycleResponse`, `NckhCycleDetailResponse`, `SystemConfigResponse`, `UpdateSystemConfigRequest`.

---

## Danh sách câu hỏi còn mở (hỏi BA trước khi code)

| # | Module | Câu hỏi | Ảnh hưởng |
|---|---|---|---|
| Q-01 | extensions | Nếu NCKH duyệt `newEndDate` < `proposedEndDate` GV xin, có hợp lệ không? | Validation rule trong Service |
| Q-02 | acceptance (Sprint N+3) | Contract `acceptance.yaml` chưa tạo — cần viết trước khi code Sprint N+3 | Block toàn bộ Sprint N+3 |
| Q-03 | system-design OQ-03 | Đề tài cấp Khoa có vòng đời riêng với đề tài cấp Trường không? | Ảnh hưởng ResearchCategory design |
