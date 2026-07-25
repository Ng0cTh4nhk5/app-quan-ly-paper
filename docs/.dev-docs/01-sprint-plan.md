# RGMS — Kế hoạch Phát triển Chi tiết

> **Dự án:** Hệ thống Quản lý Đề tài NCKH Cấp Cơ Sở  
> **Tech Stack:** Spring Boot · MySQL (Aiven) · Vue 3 + Vite + Pinia  
> **Phiên bản:** 1.0 — 2026-07-25  
> **Tình trạng:** GĐ 1.1 → GĐ 1.6 đã hoàn thành (Draft → Dang_Thuc_Hien)

---

## Quy ước

| Ký hiệu | Ý nghĩa |
|---|---|
| `[BE]` | Backend (Spring Boot) |
| `[FE]` | Frontend (Vue 3 + Pinia) |
| `[QA]` | Testing |
| `[ ]` | Chưa làm |
| `[/]` | Đang làm |
| `[x]` | Xong |

**Effort:** S = ½ ngày · M = 1 ngày · L = 2 ngày · XL = 3+ ngày

---

## Sprint N+1 — GĐ 1.7: Tạm ứng · Gia hạn · Báo cáo · Điều chỉnh dự toán

**Mục tiêu:** Hoàn thiện toàn bộ nghiệp vụ trong `Dang_Thuc_Hien`, chuyển đề tài sang `Cho_Nghiem_Thu`.  
**Contracts:** `topic-lifecycle.yaml` · `budget.yaml` · `budget-adjustment.yaml` · `extensions.yaml`  
**Dependency:** GĐ 1.1–1.6 đã xong.

---

### 1A — Tạm ứng Kinh phí (F-GV-10, F-KT-01)

**Contract:** `budget.yaml` → `/topics/{id}/advances` và `topic-lifecycle.yaml` → `/advances/{id}/review`

#### Backend

| ID | Task | File/Layer | Effort |
|---|---|---|---|
| 1A-BE-01 | Entity `AdvanceRequest`: `id, topicId, dotThu, amount, purpose, status, feedback, reviewedBy, reviewedAt, createdAt` | `modules/tamung/entity/` | S |
| 1A-BE-02 | `AdvanceRequestRepository`: `findByTopicIdAndStatus()`, `countByTopicId()` | `modules/tamung/repo/` | S |
| 1A-BE-03 | `AdvanceService.createAdvance()` — Guards: status==Dang_Thuc_Hien, ownership, không có CHO_DUYET khác, tổng ≤ max_rate × KP. `dotThu` tự tăng. | `modules/tamung/service/` | M |
| 1A-BE-04 | `AdvanceService.reviewAdvance()` — role==KE_TOAN; APPROVED: cộng amount vào topic.totalAdvanced, ghi AuditLog | `modules/tamung/service/` | M |
| 1A-BE-05 | `AdvanceController`: `GET /topics/{id}/advances`, `POST /topics/{id}/advances`, `PATCH /advances/{id}/review` | `modules/tamung/ctrl/` | S |
| 1A-BE-06 | Unit test: vượt hạn mức, đã có CHO_DUYET, sai role | `test/` | M |

#### Frontend

| ID | Task | File | Effort |
|---|---|---|---|
| 1A-FE-01 | Tab "Tạm ứng" trong chi tiết đề tài GV: danh sách đợt + badge status | `pages/gv/ChiTietDeTai.vue` | M |
| 1A-FE-02 | Modal "Tạo đề nghị tạm ứng": amount, purpose, hiển thị hạn mức còn lại, disable nếu đang có CHO_DUYET | `components/tamung/CreateAdvanceModal.vue` | M |
| 1A-FE-03 | Trang Kế toán: Queue "Đề nghị tạm ứng chờ duyệt", filter theo đề tài/ngày | `pages/ketoan/DanhSachTamUng.vue` | M |
| 1A-FE-04 | Component duyệt: nút DUYỆT / TỪ CHỐI (textarea feedback bắt buộc khi từ chối) | `components/tamung/ReviewAdvancePanel.vue` | M |
| 1A-FE-05 | `tamung.store.js` + `src/api/tamung.js` | `stores/`, `api/` | S |

---

### 1B — Gia hạn Thực hiện (F-GV-11, F-NK-12, UC-036)

**Contract:** `extensions.yaml`

#### Backend

| ID | Task | File/Layer | Effort |
|---|---|---|---|
| 1B-BE-01 | Entity `ExtensionRequest`: `id, topicId, proposedEndDate, approvedEndDate, previousEndDate, reason, feedback, status(PENDING/APPROVED/REJECTED), requestedAt, reviewedAt` | `modules/giahan/entity/` | S |
| 1B-BE-02 | `ExtensionRequestRepository`: `findByTopicIdAndStatus(topicId, PENDING)` | `modules/giahan/repo/` | S |
| 1B-BE-03 | `ExtensionService.createExtension()` — Guards: status==Dang_Thuc_Hien, ownership, không có PENDING, proposedEndDate > hopDong.ngayKetThuc | `modules/giahan/service/` | M |
| 1B-BE-04 | `ExtensionService.reviewExtension()` — APPROVED: cập nhật `hop_dong.ngay_ket_thuc`, ghi AuditLog, gửi email GV | `modules/giahan/service/` | M |
| 1B-BE-05 | `ExtensionService.bulkExtend()` — role==NCKH_STAFF; cộng additionalDays cho tất cả Dang_Thuc_Hien, email hàng loạt | `modules/giahan/service/` | M |
| 1B-BE-06 | `ExtensionController`: 4 endpoints (`GET`, `POST`, `PATCH /review`, `POST /bulk`) | `modules/giahan/ctrl/` | S |
| 1B-BE-07 | Unit test: ngày không hợp lệ, đang có PENDING, bulk extend | `test/` | M |

#### Frontend

| ID | Task | File | Effort |
|---|---|---|---|
| 1B-FE-01 | Tab "Gia hạn" trong chi tiết đề tài: timeline lịch sử, ngày kết thúc hiện tại | `pages/gv/ChiTietDeTai.vue` | M |
| 1B-FE-02 | Modal "Tạo đề nghị gia hạn": date picker, textarea reason, validate ngày > hợp đồng | `components/giahan/CreateExtensionModal.vue` | M |
| 1B-FE-03 | Trang NCKH: Queue "Gia hạn chờ duyệt" | `pages/nckh/DanhSachGiaHan.vue` | M |
| 1B-FE-04 | Panel duyệt gia hạn: NCKH nhập `newEndDate` khác đề xuất của GV | `components/giahan/ReviewExtensionPanel.vue` | M |
| 1B-FE-05 | Modal "Gia hạn hàng loạt" (NCKH): số ngày + lý do + confirm | `components/giahan/BulkExtendModal.vue` | M |

---

### 1C — Nộp Báo cáo & Xác nhận Đủ điều kiện NT (F-GV-12, F-NK-14)

**Contract:** `topic-lifecycle.yaml` → `/topics/{id}/result-reports`, `/topics/{id}/confirm-eligible`

#### Backend

| ID | Task | File/Layer | Effort |
|---|---|---|---|
| 1C-BE-01 | `ResultReportService.submitReport()` — Guard: status==Dang_Thuc_Hien, ownership. Upload `BAO_CAO` + nhiều `MINH_CHUNG_NT` vào `document_submissions`. Không đổi trạng thái. | `modules/detai/service/` | M |
| 1C-BE-02 | `TopicLifecycleService.confirmEligible()` — role==NCKH_STAFF. `CONFIRM_ELIGIBLE`: chuyển → Cho_Nghiem_Thu qua FSM. `REQUEST_SUPPLEMENT`: gửi email GV kèm feedback. Guard: phải có ≥1 BAO_CAO. | `modules/detai/service/` | M |
| 1C-BE-03 | `ResultReportController`: `POST /topics/{id}/result-reports` (multipart), `PATCH /topics/{id}/confirm-eligible` | `modules/detai/ctrl/` | S |
| 1C-BE-04 | Unit test: chưa có báo cáo khi confirm (409), NCKH confirm thành công | `test/` | M |

#### Frontend

| ID | Task | File | Effort |
|---|---|---|---|
| 1C-FE-01 | Section "Nộp báo cáo kết quả" trong chi tiết đề tài GV (chỉ hiện khi Dang_Thuc_Hien): upload 1 báo cáo + nhiều minh chứng, preview danh sách đã nộp | `components/detai/SubmitResultReportSection.vue` | L |
| 1C-FE-02 | NCKH: Queue "Chờ xác nhận đủ điều kiện NT" | `pages/nckh/XacNhanDuDKNT.vue` | M |
| 1C-FE-03 | Panel NCKH: nút "Xác nhận đủ điều kiện" / "Gửi phản hồi bổ sung" (textarea) | `components/detai/ConfirmEligiblePanel.vue` | M |

---

### 1D — Rút đề tài (F-GV-13)

**Contract:** `topic-lifecycle.yaml` → `POST /topics/{id}/withdraw`

#### Backend

| ID | Task | Effort |
|---|---|---|
| 1D-BE-01 | `TopicLifecycleService.requestWithdraw()` — Guard: status NOT IN terminal, ownership. Gửi email NCKH. | M |
| 1D-BE-02 | `TopicLifecycleService.processWithdraw()` — APPROVE: FSM → Da_Rut; REJECT: email GV. | M |
| 1D-BE-03 | `WithdrawController`: `POST /topics/{id}/withdraw`, `PATCH /withdraw-requests/{id}/review` | S |

#### Frontend

| ID | Task | Effort |
|---|---|---|
| 1D-FE-01 | Nút "Yêu cầu rút đề tài" trong chi tiết đề tài (ẩn ở terminal states). Confirm dialog + textarea lý do. | M |
| 1D-FE-02 | NCKH queue: danh sách đề nghị rút, DUYỆT/TỪ CHỐI | M |

---

### 1E — Điều chỉnh Dự toán (GĐ 1.7b — F-GV-15, F-NK-15)

**Contract:** `budget-adjustment.yaml` — **READY**, developer implement trực tiếp từ YAML.

#### Backend

| ID | Task | File/Layer | Effort |
|---|---|---|---|
| 1E-BE-01 | Kiểm tra entity `BudgetAdjustmentRequest` + `BudgetAdjustmentItem` đã có migration chưa. Nếu chưa → viết Flyway. | `db/migration/` | S |
| 1E-BE-02 | `BudgetAdjustmentService.createAdjustment()` — Guards: status==Dang_Thuc_Hien, ownership, không có PENDING, Optimistic Locking: `basedOnProposalVersion == proposal.version` (không khớp → 409) | `modules/budget/service/` | L |
| 1E-BE-03 | `BudgetAdjustmentService.withdrawAdjustment()` — chỉ khi PENDING | `modules/budget/service/` | S |
| 1E-BE-04 | `BudgetAdjustmentService.reviewAdjustment()` — APPROVED: tạo BudgetProposal version mới, bump version. REJECTED: giữ nguyên. | `modules/budget/service/` | L |
| 1E-BE-05 | `BudgetAdjustmentController`: 4 endpoints theo contract | `modules/budget/ctrl/` | S |
| 1E-BE-06 | **Integration test Optimistic Locking:** 2 concurrent request cùng version → 1 thành công, 1 trả 409 | `test/` | M |
| 1E-BE-07 | Unit test: không có thay đổi (400), NCKH reject thiếu feedback | `test/` | M |

#### Frontend

| ID | Task | File | Effort |
|---|---|---|---|
| 1E-FE-01 | Tab "Điều chỉnh dự toán": timeline lịch sử (PENDING/APPROVED/REJECTED/WITHDRAWN badges) | `pages/gv/ChiTietDeTai.vue` | M |
| 1E-FE-02 | Form "Tạo yêu cầu điều chỉnh": bảng 2 cột (Hiện tại / Đề nghị mới), textarea reason, hiển thị version. Validate ≥1 dòng thay đổi. | `components/budget/CreateAdjustmentForm.vue` | L |
| 1E-FE-03 | NCKH: Queue điều chỉnh chờ duyệt. Diff table highlight thay đổi (cũ vs mới). | `pages/nckh/DieuChinhDuToan.vue` | L |
| 1E-FE-04 | Panel duyệt: APPROVED hiển thị version mới. REJECTED bắt buộc feedback. | `components/budget/ReviewAdjustmentPanel.vue` | M |

---

### Sprint N+1 — Definition of Done

- [ ] Tất cả API đúng HTTP status codes theo contract
- [ ] Optimistic locking test pass (concurrent scenario)
- [ ] State machine: `Dang_Thuc_Hien → Cho_Nghiem_Thu` trigger đúng bởi F-NK-14
- [ ] Email notification: duyệt tạm ứng, gia hạn, confirm eligible, điều chỉnh dự toán
- [ ] AuditLog ghi tất cả mutation có tác động business
- [ ] FE: loading skeleton + empty state đầy đủ cho tất cả danh sách
- [ ] Unit test coverage ≥ 70% trên Service layer mới

---
---

## Sprint N+2 — Luồng Admin (GĐ 0.1 → GĐ 0.6)

**Mục tiêu:** Toàn bộ chức năng Admin + NCKH vận hành hệ thống.  
**Contract:** `admin.yaml` (đã viết lại hoàn chỉnh)

> [!IMPORTANT]
> **Admin chưa có seed data.** Sprint này phải bao gồm Migration + Seed.

---

### 2A — Seed Data & Migration

| ID | Task | Effort |
|---|---|---|
| 2A-DB-01 | Flyway `VX__admin_tables.sql`: `research_programs`, `bieu_mau_templates`, `document_requirement_configs`, `ky_nckh`, `cau_hinh_he_thong` | M |
| 2A-DB-02 | Seed: 2 chương trình mẫu, 5 biểu mẫu mẫu, 6 SystemConfig keys với giá trị mặc định | M |
| 2A-DB-03 | `DataSeeder.java` (profile `dev`) | S |

---

### 2B — Chương trình NCKH (F-AD-01)

**Contract:** `admin.yaml → /admin/research-programs`

| ID | Task | Effort |
|---|---|---|
| 2B-BE-01 | Entity + Repo: `ResearchProgram` | S |
| 2B-BE-02 | `ResearchProgramService`: CRUD + Guard (không xóa nếu có đề tài → INACTIVE) | M |
| 2B-BE-03 | Controller: 4 endpoints | S |
| 2B-FE-01 | `/admin/research-programs`: DataTable (tên, mã, cấp, status, actions) | M |
| 2B-FE-02 | Modal Thêm/Sửa | M |
| 2B-FE-03 | Confirm xóa — warning nếu có đề tài | S |

---

### 2C — Kho Biểu mẫu (F-AD-02)

**Contract:** `admin.yaml → /admin/templates`

| ID | Task | Effort |
|---|---|---|
| 2C-BE-01 | Entity `BieuMauTemplate` với versioning (upload mới cùng mã → giữ file cũ) | M |
| 2C-BE-02 | `TemplateService.upload()`: validate định dạng, lưu lên Storage | M |
| 2C-BE-03 | Controller: GET list + POST (multipart) | S |
| 2C-FE-01 | Grid card biểu mẫu (icon loại, tên, mã, ngày upload) | M |
| 2C-FE-02 | Upload modal: drag-and-drop + progress bar | M |

---

### 2D — Quy định Hồ sơ (F-AD-03)

**Contract:** `admin.yaml → /admin/research-programs/{id}/document-requirements`

| ID | Task | Effort |
|---|---|---|
| 2D-BE-01 | Kiểm tra entity `DocumentRequirementConfig` đã có migration chưa | S |
| 2D-BE-02 | `DocumentRequirementService`: CRUD, Guard không trùng biểu mẫu cùng giai đoạn | M |
| 2D-BE-03 | Controller: GET + POST per program | S |
| 2D-FE-01 | 3 Tab (Đăng ký / Nghiệm thu / Quyết toán): bảng biểu mẫu + toggle + drag reorder | L |
| 2D-FE-02 | Dropdown chọn biểu mẫu từ kho, checkbox is_required, is_multiple | M |

---

### 2E — Kỳ NCKH (F-AD-04, F-AD-05, F-AD-06)

**Contract:** `admin.yaml → /admin/nckh-cycles`

| ID | Task | Effort |
|---|---|---|
| 2E-BE-01 | Entity `KyNCKH`: `tenKy, namHoc, ngayBatDau, ngayKetThuc, tongKinhPhiDot, trangThai` | S |
| 2E-BE-02 | `KyNckhService.createCycle()`: Guards ngày hợp lệ. Init = CHUAN_BI. | M |
| 2E-BE-03 | `KyNckhService.openCycle()`: Guard không có DANG_MO khác. Email broadcast LECTURER. | M |
| 2E-BE-04 | `KyNckhService.closeCycle()`: Guard state==DANG_MO | S |
| 2E-BE-05 | `getCycleDetail()`: aggregate stats (tổng / đang xử lý / hoàn tất / hủy) | M |
| 2E-BE-06 | Controller: 6 endpoints | S |
| 2E-FE-01 | `/admin/nckh-cycles`: danh sách theo năm, status badge 4 màu | M |
| 2E-FE-02 | Form tạo Kỳ: date range picker, tongKinhPhi, moTa | M |
| 2E-FE-03 | Trang chi tiết Kỳ: 4 metric cards + bảng đề tài + nút xuất Excel | L |
| 2E-FE-04 | Nút Mở/Đóng kỳ + confirm dialog (warning nếu có kỳ khác đang mở) | M |

---

### 2F — Cấu hình Tham số Hệ thống (F-AD-10)

**Contract:** `admin.yaml → /admin/nckh-cycles/{id}/system-config`  
**Lưu ý:** Per-KyNCKH. Roles: ADMIN + NCKH_STAFF.

| ID | Task | Effort |
|---|---|---|
| 2F-BE-01 | Entity `CauHinhHeThong`: `cycleId, key, giaTriStr, updatedBy, updatedAt` | S |
| 2F-BE-02 | `SystemConfigService`: getConfig + updateConfig (validate số nguyên dương, AuditLog old/new) | M |
| 2F-BE-03 | `SystemConfigReader` — utility class cho các Service khác đọc config: `getInt(cycleId, key, default)` | M |
| 2F-BE-04 | Controller: GET + PUT | S |
| 2F-FE-01 | Tab "Tham số hệ thống": 6 rows (label + input số + tooltip mô tả) | M |
| 2F-FE-02 | Save button + hiển thị "Lưu lúc HH:mm" | S |

---

### Sprint N+2 — Definition of Done

- [ ] Admin tạo Chương trình → upload biểu mẫu → cấu hình quy định hồ sơ
- [ ] Admin tạo Kỳ NCKH → mở → đóng
- [ ] SystemConfig lưu per-KyNCKH, scheduler Bi_Treo đọc đúng
- [ ] Seed data chạy thành công trên dev env
- [ ] Email broadcast gửi khi mở Kỳ NCKH
- [ ] Guard `KyNCKH.trang_thai == DANG_MO` hoạt động đúng

---
---

## Sprint N+3 — Luồng 2: Nghiệm thu (GĐ 2.1 → 2.5)

**Mục tiêu:** Hội đồng nghiệm thu, kết quả, → Cho_Quyet_Toan.  
**Dependency:** Sprint N+1 có trạng thái `Cho_Nghiem_Thu`.

> [!NOTE]
> `acceptance.yaml` chưa tạo. Task đầu tiên sprint này là viết contract.

| ID | Task | Effort |
|---|---|---|
| 3A-PRE-01 | Đọc `docs/specs/luong-2/` toàn bộ | M |
| 3A-PRE-02 | Viết `docs/contracts/api/modules/acceptance.yaml` | L |
| 3A-PRE-03 | Review contract với BA/PO trước khi code | S |
| 3B-BE-01 | Entity `HoiDongNghiemThu` + `ThanhVienHoiDong` (CHU_TICH / THU_KY / UY_VIEN / PHAN_BIEN) | M |
| 3B-BE-02 | Tài khoản tạm `TempCouncilAccount` — NCKH set password tạm, gửi email | M |
| 3B-BE-03 | `CouncilService.formCouncil()`: ≥3 thành viên, 1 chủ tịch | M |
| 3B-FE-01 | NCKH: Form thành lập hội đồng | L |
| 3C-BE-01 | `AcceptanceService.submitCouncilResult()`: PASS/MINOR/MAJOR/FAIL, state transitions | L |
| 3C-BE-02 | Xử lý MINOR → sửa nhỏ → NCKH confirm → Cho_Quyet_Toan | M |
| 3C-BE-03 | Xử lý MAJOR: lập hội đồng lại | M |
| 3C-FE-01 | Giao diện hội đồng (tài khoản tạm): xem hồ sơ, nhập nhận xét | L |
| 3C-FE-02 | NCKH: nhập kết quả chính thức, confirm chuyển trạng thái | M |

---

## Sprint N+4 — Luồng 3: Quyết toán (GĐ 3.1 → 3.4)

**Mục tiêu:** Nộp hóa đơn → AutoCheckEngine → Kế toán → Hoan_Tat.  
**Dependency:** Sprint N+3 có `Cho_Quyet_Toan`.

| ID | Task | Effort |
|---|---|---|
| 4-BE-01 | `SettlementService.submitSettlement()`: invoke AutoCheckEngine sync | L |
| 4-BE-02 | `AutoCheckEngine`: so sánh invoices vs BudgetProposal → PASSED/WARNING/FAILED | XL |
| 4-BE-03 | `InvoiceAllocationService`: 1 hóa đơn → nhiều khoản chi | L |
| 4-BE-04 | Kế toán xác nhận quyết toán → Hoan_Tat | M |
| 4-BE-05 | Hoàn trả tạm ứng dư | M |
| 4-FE-01 | GV: upload hóa đơn + map vào khoản chi | XL |
| 4-FE-02 | Hiển thị kết quả AutoCheck: badge + danh sách vấn đề | M |
| 4-FE-03 | Kế toán: queue quyết toán, xem AutoCheck report, xác nhận | L |

---

## Ma trận Phân công Gợi ý

### Sprint N+1

| Member | Tasks |
|---|---|
| **Backend Dev 1** | 1A-BE (Tạm ứng), 1C-BE (Báo cáo) |
| **Backend Dev 2** | 1B-BE (Gia hạn), 1D-BE (Rút đề tài) |
| **Backend Dev 3** | 1E-BE (Điều chỉnh dự toán — khó nhất) |
| **Frontend Dev 1** | 1A-FE (Tạm ứng GV + KT), 1B-FE (Gia hạn GV) |
| **Frontend Dev 2** | 1C-FE (Báo cáo), 1D-FE (Rút đề tài) |
| **Frontend Dev 3** | 1E-FE (UI điều chỉnh dự toán — khó nhất) |
| **QA** | Test case, regression Luồng 1.1–1.6 |

### Sprint N+2

| Member | Tasks |
|---|---|
| **Backend Dev 1** | 2B-BE, 2C-BE |
| **Backend Dev 2** | 2D-BE, 2F-BE |
| **Backend Dev 3** | 2E-BE (KyNCKH + email broadcast) |
| **Frontend Dev 1** | 2B-FE, 2C-FE, 2D-FE |
| **Frontend Dev 2** | 2E-FE (KyNCKH — khó nhất) |
| **Frontend Dev 3** | 2F-FE + 2A-DB seed |

---

## Dependency Map

```
Sprint N+1
  ├─ 1A (Tạm ứng)       — độc lập
  ├─ 1B (Gia hạn)        — độc lập
  ├─ 1C (Báo cáo)        — phải xong trước khi 1C-BE-02 check "có báo cáo chưa"
  ├─ 1D (Rút đề tài)     — độc lập
  └─ 1E (Điều chỉnh)     — cần budget.yaml version field (đã fix)

Sprint N+2 (có thể chạy song song N+1 nếu team đủ người)
  ├─ 2A (Seed) → block 2B, 2C, 2D, 2E
  ├─ 2B, 2C, 2D — không block nhau
  └─ 2E (KyNCKH) → 2F (SystemConfig cần cycleId)

Sprint N+3 — cần N+1 xong (Cho_Nghiem_Thu state)
Sprint N+4 — cần N+3 xong (Cho_Quyet_Toan state)
```

---

## Checklist onboarding thành viên mới

Đọc theo thứ tự:

1. `.dev-docs/00-dev-guide.md` — quy ước và cách code trong project
2. `docs/reality/system-design.md` — kiến trúc, DB schema
3. `docs/reality/core-business.md` — vòng đời đề tài
4. `docs/contracts/api/modules/[module của bạn].yaml` — contract API
5. `docs/specs/luong-[N]/gd-[x.y]-*.md` — spec nghiệp vụ chi tiết
6. `docs/decisions/ADR-004-optimistic-locking.md` — bắt buộc nếu làm budget
