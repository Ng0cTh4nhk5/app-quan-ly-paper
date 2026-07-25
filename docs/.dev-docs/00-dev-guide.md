# RGMS — Developer Implementation Guide

> **Dành cho:** Thành viên tham gia Sprint N+1 trở đi  
> **Stack:** Spring Boot 3 · MySQL (Aiven) · Vue 3 + Vite + Pinia  
> **Đọc trước:** `docs/reality/system-design.md`, `docs/contracts/api/modules/[module của bạn].yaml`

---

## Mục lục

1. [Cấu trúc project](#1-cấu-trúc-project)
2. [Quy ước đặt tên](#2-quy-ước-đặt-tên)
3. [Backend — Thêm module mới](#3-backend--thêm-module-mới)
4. [Backend — State Machine & Guard](#4-backend--state-machine--guard)
5. [Frontend — Thêm tính năng mới](#5-frontend--thêm-tính-năng-mới)
6. [Frontend — Guard hiển thị action](#6-frontend--guard-hiển-thị-action)
7. [API Contract là nguồn sự thật](#7-api-contract-là-nguồn-sự-thật)
8. [Checklist trước khi tạo Pull Request](#8-checklist-trước-khi-tạo-pull-request)

---

## 1. Cấu trúc project

```
app/
├── backend/                          ← Spring Boot
│   └── src/main/java/com/rgms/
│       ├── modules/                  ← Mỗi domain = 1 package
│       │   ├── detai/                ← Module đã có (tham chiếu khi cần)
│       │   │   ├── ctrl/             ← @RestController
│       │   │   ├── dto/              ← Request / Response DTOs
│       │   │   ├── entity/           ← @Entity + @Table
│       │   │   ├── fsm/              ← State Machine logic
│       │   │   ├── mapper/           ← Entity ↔ DTO (MapStruct hoặc manual)
│       │   │   ├── repo/             ← @Repository / JpaRepository
│       │   │   ├── scheduler/        ← @Scheduled tasks
│       │   │   └── service/          ← @Service (business logic)
│       │   ├── tamung/               ← [Sprint N+1] Tạo mới theo pattern này
│       │   ├── giahan/               ← [Sprint N+1]
│       │   └── admin/                ← [Sprint N+2]
│       ├── shared/                   ← Dùng chung (guards, exceptions, utils)
│       ├── config/                   ← Security, CORS, JPA config
│       └── exception/                ← GlobalExceptionHandler
│
└── frontend/                         ← Vue 3 + Vite
    └── src/
        ├── api/axios.js              ← Mọi HTTP call đi qua đây
        ├── stores/                   ← Pinia stores (1 file per domain)
        │   ├── detai.store.js        ← Store mẫu — đọc trước khi viết store mới
        │   ├── nckh.store.js
        │   └── [tenmoi].store.js     ← Store bạn thêm vào
        ├── pages/
        │   ├── gv/                   ← Pages của Giảng viên
        │   ├── nckh/                 ← Pages của NCKH
        │   ├── ketoan/               ← [Sprint N+1] Cần tạo
        │   └── admin/                ← [Sprint N+2] Cần tạo
        ├── components/               ← Shared components
        ├── composables/              ← Reusable logic (useUpload, useGuard...)
        ├── router/index.js           ← Route guard theo role
        └── utils/                    ← Pure functions, guard helpers
```

---

## 2. Quy ước đặt tên

### Backend

| Loại | Convention | Ví dụ |
|---|---|---|
| Package | `com.rgms.modules.[domain]` | `com.rgms.modules.tamung` |
| Entity | `PascalCase` | `AdvanceRequest` |
| Repository | `[Entity]Repository` | `AdvanceRequestRepository` |
| Service | `[Domain]Service` | `AdvanceService` |
| Controller | `[Domain]Controller` | `AdvanceController` |
| Request DTO | `[Action][Domain]Request` | `CreateAdvanceRequest`, `ReviewAdvanceRequest` |
| Response DTO | `[Domain]Response`, `[Domain]DetailResponse` | `AdvanceResponse`, `AdvanceDetailResponse` |
| Exception | `[Domain]Exception` | `AdvanceConflictException` |

### Database

| Loại | Convention | Ví dụ |
|---|---|---|
| Table name | `snake_case`, plural | `advance_requests` |
| Column name | `snake_case` | `requested_at`, `reviewed_by` |
| FK column | `[referenced_table_singular]_id` | `topic_id`, `reviewed_by_user_id` |
| Enum column | `VARCHAR` với giá trị SCREAMING_SNAKE | `status VARCHAR(30)` |

### Frontend

| Loại | Convention | Ví dụ |
|---|---|---|
| Store file | `[domain].store.js` | `tamung.store.js` |
| Store id | kebab-case | `defineStore('tam-ung', ...)` |
| Page component | `PascalCase.vue` trong `pages/` | `TamUngList.vue` |
| Shared component | `PascalCase.vue` trong `components/` | `StatusBadge.vue`, `ActionPanel.vue` |
| Route path | kebab-case | `/gv/de-tai/:id/tam-ung` |
| API function | camelCase động từ đầu | `createAdvance()`, `reviewAdvance()` |

### API

- Dùng **camelCase** trong JSON request/response body
- Path param: `{id}` luôn là `Long`
- Enum value trong JSON: `SCREAMING_SNAKE_CASE` (ví dụ: `"status": "CHO_DUYET"`)
- Tất cả timestamp: ISO 8601 `"2026-07-25T06:00:00Z"` (UTC)

---

## 3. Backend — Thêm module mới

> Ví dụ minh họa: Module `tamung` (Tạm ứng kinh phí)

### Bước 1 — Tạo package

```
src/main/java/com/rgms/modules/tamung/
```

### Bước 2 — Tạo Entity

```java
// modules/tamung/entity/AdvanceRequest.java
@Entity
@Table(name = "advance_requests")
public class AdvanceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    @Column(name = "dot_thu", nullable = false)
    private Integer dotThu;                   // số đợt, tự tăng per topic

    @Column(nullable = false)
    private BigDecimal amount;

    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdvanceStatus status;             // enum: CHO_DUYET, DA_GIAI_NGAN, BI_TU_CHOI

    private String feedback;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() { this.createdAt = LocalDateTime.now(); }
}
```

> **Lưu ý quan trọng:** Không tự tạo bảng bằng `ddl-auto=create`. Luôn viết Flyway migration:

```sql
-- resources/db/migration/V[X]__create_advance_requests.sql
CREATE TABLE advance_requests (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    topic_id         BIGINT        NOT NULL,
    dot_thu          INT           NOT NULL,
    amount           DECIMAL(15,2) NOT NULL,
    purpose          TEXT,
    status           VARCHAR(20)   NOT NULL DEFAULT 'CHO_DUYET',
    feedback         TEXT,
    reviewed_by_user_id BIGINT,
    reviewed_at      DATETIME,
    created_at       DATETIME      NOT NULL,
    CONSTRAINT fk_advance_topic FOREIGN KEY (topic_id) REFERENCES research_topics(id)
);
```

### Bước 3 — Tạo Repository

```java
// modules/tamung/repo/AdvanceRequestRepository.java
@Repository
public interface AdvanceRequestRepository extends JpaRepository<AdvanceRequest, Long> {

    List<AdvanceRequest> findByTopicIdOrderByCreatedAtDesc(Long topicId);

    Optional<AdvanceRequest> findByTopicIdAndStatus(Long topicId, AdvanceStatus status);

    // Đếm số đợt để tính dotThu tiếp theo
    int countByTopicId(Long topicId);
}
```

### Bước 4 — Tạo DTOs

```java
// modules/tamung/dto/CreateAdvanceRequest.java
public record CreateAdvanceRequest(
    @NotNull @Positive BigDecimal amount,
    String purpose
) {}

// modules/tamung/dto/ReviewAdvanceRequest.java
public record ReviewAdvanceRequest(
    @NotNull AdvanceDecision decision,   // enum: APPROVED, REJECTED
    String feedback                       // bắt buộc khi REJECTED — validate ở service
) {}

// modules/tamung/dto/AdvanceResponse.java
public record AdvanceResponse(
    Long id,
    Long topicId,
    Integer dotThu,
    BigDecimal amount,
    String purpose,
    String status,
    String feedback,
    String reviewedBy,
    LocalDateTime reviewedAt,
    LocalDateTime createdAt
) {}
```

### Bước 5 — Viết Service

```java
// modules/tamung/service/AdvanceService.java
@Service
@RequiredArgsConstructor
@Transactional
public class AdvanceService {

    private final AdvanceRequestRepository repo;
    private final ResearchTopicRepository topicRepo;
    private final SystemConfigReader configReader;  // đọc max_advance_rate
    private final AuditLogService auditLog;
    private final NotificationService notification;

    public AdvanceResponse createAdvance(Long topicId, CreateAdvanceRequest req, UserPrincipal actor) {

        // ─── 1. Load topic ───────────────────────────────────────────────
        ResearchTopic topic = topicRepo.findById(topicId)
            .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đề tài"));

        // ─── 2. Guard kiểm tra (thứ tự BẮT BUỘC: status → ownership → rule) ────
        if (!topic.getStatus().equals(TopicStatus.DANG_THUC_HIEN))
            throw new InvalidStateException("Chỉ tạm ứng được khi đề tài đang thực hiện.");

        if (!topic.getPrincipalId().equals(actor.getId()))
            throw new ForbiddenException("Chỉ chủ nhiệm đề tài mới được tạo đề nghị tạm ứng.");

        repo.findByTopicIdAndStatus(topicId, AdvanceStatus.CHO_DUYET).ifPresent(existing -> {
            throw new ConflictException("Đang có đề nghị tạm ứng chờ duyệt.");
        });

        BigDecimal maxRate = configReader.getDecimal(topic.getKyNckhId(), "max_advance_rate", new BigDecimal("0.70"));
        BigDecimal maxAmount = topic.getTotalBudget().multiply(maxRate);
        BigDecimal totalUsed = topic.getTotalAdvanced().add(req.amount());
        if (totalUsed.compareTo(maxAmount) > 0)
            throw new BusinessRuleException("Số tiền vượt hạn mức tạm ứng tối đa ("
                + maxRate.multiply(BigDecimal.valueOf(100)).intValue() + "% kinh phí hợp đồng).");

        // ─── 3. Tạo entity ────────────────────────────────────────────────
        int nextDot = repo.countByTopicId(topicId) + 1;
        AdvanceRequest entity = new AdvanceRequest();
        entity.setTopicId(topicId);
        entity.setDotThu(nextDot);
        entity.setAmount(req.amount());
        entity.setPurpose(req.purpose());
        entity.setStatus(AdvanceStatus.CHO_DUYET);
        repo.save(entity);

        // ─── 4. Audit log (BẮT BUỘC cho mọi mutation) ───────────────────
        auditLog.log(actor.getId(), "TAO_TAM_UNG", "advance_requests", entity.getId(), null, entity);

        return mapper.toResponse(entity);
    }

    public AdvanceResponse reviewAdvance(Long advanceId, ReviewAdvanceRequest req, UserPrincipal actor) {

        // Guard role trước tiên
        if (!actor.hasRole(Role.KE_TOAN))
            throw new ForbiddenException("Chỉ Kế toán mới được duyệt tạm ứng.");

        AdvanceRequest entity = repo.findById(advanceId)
            .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đề nghị tạm ứng."));

        if (!entity.getStatus().equals(AdvanceStatus.CHO_DUYET))
            throw new ConflictException("Đề nghị đã được xử lý rồi.");

        // Validate nghiệp vụ: feedback bắt buộc khi REJECTED
        if (req.decision() == AdvanceDecision.REJECTED && (req.feedback() == null || req.feedback().isBlank()))
            throw new ValidationException("Vui lòng nhập lý do khi từ chối tạm ứng.");

        // Update
        AdvanceRequest before = entity.copy();   // snapshot trước khi sửa — dùng cho AuditLog
        if (req.decision() == AdvanceDecision.APPROVED) {
            entity.setStatus(AdvanceStatus.DA_GIAI_NGAN);
            // Cộng dồn vào topic
            ResearchTopic topic = topicRepo.findById(entity.getTopicId()).orElseThrow();
            topic.setTotalAdvanced(topic.getTotalAdvanced().add(entity.getAmount()));
            topicRepo.save(topic);
        } else {
            entity.setStatus(AdvanceStatus.BI_TU_CHOI);
            entity.setFeedback(req.feedback());
        }
        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());
        repo.save(entity);

        auditLog.log(actor.getId(), "DUYET_TAM_UNG", "advance_requests", entity.getId(), before, entity);
        // notification.sendAdvanceResult(entity);  // TODO: uncomment khi NotificationService sẵn sàng

        return mapper.toResponse(entity);
    }
}
```

### Bước 6 — Tạo Controller

```java
// modules/tamung/ctrl/AdvanceController.java
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AdvanceController {

    private final AdvanceService service;

    @GetMapping("/topics/{id}/advances")
    public ResponseEntity<List<AdvanceResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(service.listByTopic(id, actor));
    }

    @PostMapping("/topics/{id}/advances")
    public ResponseEntity<AdvanceResponse> create(
            @PathVariable Long id,
            @Valid @RequestBody CreateAdvanceRequest req,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAdvance(id, req, actor));
    }

    @PatchMapping("/advances/{advanceId}/review")
    public ResponseEntity<AdvanceResponse> review(
            @PathVariable Long advanceId,
            @Valid @RequestBody ReviewAdvanceRequest req,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(service.reviewAdvance(advanceId, req, actor));
    }
}
```

### Bước 7 — Ném đúng loại Exception

`exception/GlobalExceptionHandler.java` đã có sẵn. Chỉ cần ném đúng loại:

| Exception | HTTP Status | Dùng khi |
|---|---|---|
| `EntityNotFoundException` | 404 | Entity không tồn tại |
| `ForbiddenException` | 403 | Sai role hoặc không phải owner |
| `InvalidStateException` | 409 | Sai trạng thái đề tài |
| `ConflictException` | 409 | Xung đột nghiệp vụ (đang có PENDING) |
| `BusinessRuleException` | 400 | Vi phạm rule (vượt hạn mức) |
| `ValidationException` | 400 | Validate nghiệp vụ (thiếu feedback khi REJECTED) |

---

## 4. Backend — State Machine & Guard

State Machine của đề tài nằm ở `modules/detai/fsm/`. Khi cần chuyển trạng thái đề tài:

### KHÔNG gọi `topic.setStatus(X)` trực tiếp

```java
// ✅ ĐÚNG — đi qua FSM
topicFsmService.transition(topic, TopicEvent.SUBMIT_ACCEPTANCE_REPORT, actor);

// ❌ SAI — không làm thế này
topic.setStatus(TopicStatus.CHO_NGHIEM_THU);
```

### Tra cứu event trong state-transitions.yaml

Trước khi implement bất kỳ transition nào, mở file:
```
docs/contracts/events/state-transitions.yaml
```

Ví dụ transition `Dang_Thuc_Hien → Cho_Nghiem_Thu`:
```yaml
- event: "SUBMIT_ACCEPTANCE_REPORT"
  from: "Dang_Thuc_Hien"
  to: "Cho_Nghiem_Thu"
  actor: "GIANG_VIEN"
  spec_ref: "ST-DANG_THUC_HIEN-TO-CHO_NGHIEM_THU"
```

### Thứ tự guard BẮT BUỘC trong mọi service method

```
1. Tìm entity          → 404 nếu không có
2. Kiểm tra role       → 403 nếu sai role
3. Kiểm tra status     → 409 InvalidState nếu sai trạng thái
4. Kiểm tra ownership  → 403 nếu không phải owner
5. Business rule       → 400 hoặc 409
6. Thực hiện mutation
7. Ghi AuditLog
8. Gửi notification    (nếu cần)
```

---

## 5. Frontend — Thêm tính năng mới

> Ví dụ: Thêm tab "Tạm ứng" trong trang chi tiết đề tài

### Bước 1 — Viết API client

```js
// src/api/tamung.js
import api from './axios'

export const tamungApi = {
  list:   (topicId)           => api.get(`/topics/${topicId}/advances`),
  create: (topicId, data)     => api.post(`/topics/${topicId}/advances`, data),
  review: (advanceId, data)   => api.patch(`/advances/${advanceId}/review`, data),
}
```

### Bước 2 — Viết Pinia Store

Theo pattern của `detai.store.js`: dùng **Composition API** (`defineStore('id', () => {...})`).

```js
// src/stores/tamung.store.js
import { defineStore } from 'pinia'
import { ref } from 'vue'
import { tamungApi } from '@/api/tamung'

export const useTamUngStore = defineStore('tam-ung', () => {
  // Luôn có đủ 3 state: data + loading + error
  const list          = ref([])
  const loading       = ref(false)
  const actionLoading = ref({})   // { [advanceId]: true/false }
  const error         = ref(null)

  async function layDanhSach(topicId) {
    loading.value = true; error.value = null
    try {
      const res = await tamungApi.list(topicId)
      list.value = res.data
    } catch (e) {
      error.value = e.response?.data?.message ?? 'Không thể tải danh sách tạm ứng.'
    } finally { loading.value = false }
  }

  async function taoDenhNghi(topicId, payload) {
    actionLoading.value['create'] = true
    try {
      const res = await tamungApi.create(topicId, payload)
      list.value.unshift(res.data)
      return { ok: true }
    } catch (e) {
      return { ok: false, message: e.response?.data?.message ?? 'Lỗi tạo đề nghị.' }
    } finally { actionLoading.value['create'] = false }
  }

  async function duyetDenhNghi(advanceId, payload) {
    actionLoading.value[advanceId] = true
    try {
      const res = await tamungApi.review(advanceId, payload)
      const idx = list.value.findIndex(a => a.id === advanceId)
      if (idx !== -1) list.value[idx] = res.data
      return { ok: true }
    } catch (e) {
      return { ok: false, message: e.response?.data?.message ?? 'Lỗi duyệt.' }
    } finally { actionLoading.value[advanceId] = false }
  }

  return { list, loading, actionLoading, error, layDanhSach, taoDenhNghi, duyetDenhNghi }
})
```

### Bước 3 — Tạo Page / Component

```vue
<!-- src/pages/gv/TamUngTab.vue -->
<script setup>
import { ref, onMounted, computed } from 'vue'
import { useTamUngStore } from '@/stores/tamung.store'
import { useDetaiStore } from '@/stores/detai.store'
import StatusBadge from '@/components/StatusBadge.vue'

const props = defineProps({ topicId: { type: Number, required: true } })

const tamUngStore = useTamUngStore()
const detaiStore  = useDetaiStore()

// Guard: computed — không hard-code trong template
const canCreate = computed(() => {
  const topic = detaiStore.chiTiet
  return topic?.status === 'DANG_THUC_HIEN'
      && !tamUngStore.list.some(a => a.status === 'CHO_DUYET')
})

onMounted(() => tamUngStore.layDanhSach(props.topicId))
</script>

<template>
  <section>
    <div class="section-header">
      <h3>Tạm ứng kinh phí</h3>
      <button v-if="canCreate" class="btn-primary" @click="showModal = true">
        + Tạo đề nghị tạm ứng
      </button>
      <!-- Giải thích tại sao bị khóa — KHÔNG im lặng ẩn nút -->
      <p v-else-if="detaiStore.chiTiet?.status !== 'DANG_THUC_HIEN'" class="hint">
        Chỉ tạm ứng được khi đề tài đang thực hiện.
      </p>
      <p v-else class="hint">Đang có đề nghị chờ Kế toán duyệt.</p>
    </div>

    <!-- Loading skeleton — BẮT BUỘC -->
    <div v-if="tamUngStore.loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>

    <!-- Empty state — BẮT BUỘC -->
    <div v-else-if="tamUngStore.list.length === 0" class="empty-state">
      <p>Chưa có đề nghị tạm ứng nào.</p>
    </div>

    <!-- Data list -->
    <ul v-else class="advance-list">
      <li v-for="item in tamUngStore.list" :key="item.id" class="advance-item">
        <span class="dot-label">Đợt {{ item.dotThu }}</span>
        <strong>{{ formatCurrency(item.amount) }}</strong>
        <StatusBadge :status="item.status" />
        <time>{{ formatDate(item.createdAt) }}</time>
        <p v-if="item.feedback" class="feedback-text">{{ item.feedback }}</p>
      </li>
    </ul>
  </section>
</template>
```

### Bước 4 — Đăng ký Route

```js
// src/router/index.js — thêm vào block routes của GV
{
  path: '/gv/de-tai/:id/tam-ung',
  name: 'gv-tam-ung',
  component: () => import('@/pages/gv/TamUngTab.vue'),
  meta: { requiresAuth: true, roles: ['GIANG_VIEN'] }
}
```

> Router đã có `beforeEach` guard kiểm tra `meta.roles`. Không viết thêm guard trong component.

---

## 6. Frontend — Guard hiển thị action

**Nguyên tắc:** Mỗi nút action phải pass 2 lớp — **role** và **status**. Không im lặng ẩn nút; hãy giải thích ngắn gọn tại sao bị khóa.

### Tập trung guard logic vào `utils/actionGuards.js`

```js
// src/utils/actionGuards.js — KHÔNG rải logic guard trong component
export const TERMINAL_STATUSES = [
  'HOAN_TAT', 'BI_TU_CHOI', 'DA_HUY', 'KHONG_NGHIEM_THU',
  'DA_RUT', 'BI_TREO', 'BI_THU_HOI'
]

export function canCreateAdvance(topic, existingAdvances, actor) {
  return topic?.status === 'DANG_THUC_HIEN'
      && actor?.role === 'GIANG_VIEN'
      && topic?.principalId === actor?.id
      && !existingAdvances?.some(a => a.status === 'CHO_DUYET')
}

export function canCreateExtension(topic, existingExtensions, actor) {
  return topic?.status === 'DANG_THUC_HIEN'
      && actor?.role === 'GIANG_VIEN'
      && topic?.principalId === actor?.id
      && !existingExtensions?.some(e => e.status === 'PENDING')
}
```

### Status badge mapping — chuẩn hóa một chỗ

```js
// src/utils/statusConfig.js
export const STATUS_CONFIG = {
  // Tạm ứng
  'CHO_DUYET':      { label: 'Chờ duyệt',    color: 'yellow' },
  'DA_GIAI_NGAN':   { label: 'Đã giải ngân', color: 'green'  },
  'BI_TU_CHOI':     { label: 'Bị từ chối',   color: 'red'    },
  // Gia hạn / Điều chỉnh
  'PENDING':        { label: 'Chờ duyệt',    color: 'yellow' },
  'APPROVED':       { label: 'Đã duyệt',     color: 'green'  },
  'REJECTED':       { label: 'Từ chối',      color: 'red'    },
  'WITHDRAWN':      { label: 'Đã rút',       color: 'slate'  },
  // Đề tài
  'DANG_THUC_HIEN': { label: 'Đang thực hiện', color: 'blue'   },
  'CHO_NGHIEM_THU': { label: 'Chờ nghiệm thu', color: 'purple' },
  'HOAN_TAT':       { label: 'Hoàn tất',       color: 'green'  },
  // Thêm khi cần...
}
```

---

## 7. API Contract là nguồn sự thật

Mọi implementation phải khớp với YAML. FE và BE đều dùng contract làm chuẩn chung.

### Quy trình bắt đầu mỗi task

```
1. Mở docs/contracts/api/modules/[module].yaml
2. Đọc endpoint cần implement (path, method, request body, response schema, error codes)
3. Viết DTO Java / JSDoc dựa trên schema
4. Implement đúng HTTP method, path, status codes
5. Test bằng Postman collection trong app/backend/postman/
```

### Khi contract thiếu hoặc sai

**Không tự ý sửa và code luôn.** Quy trình:
```
1. Ghi "contract unclear: [mô tả]" trong comment của task / PR
2. Ping BA/PO hoặc Tech Lead để confirm
3. Confirm xong → cập nhật YAML → commit contract riêng → sau đó mới code
```

### Error response format — PHẢI tuân thủ

BE luôn trả cùng cấu trúc:
```json
{
  "error": "CONFLICT",
  "message": "Đang có đề nghị tạm ứng chờ duyệt. Vui lòng chờ kết quả."
}
```

FE đọc `e.response?.data?.message`:
```js
} catch (e) {
  // ✅ ĐÚNG
  const msg = e.response?.data?.message ?? 'Có lỗi xảy ra. Vui lòng thử lại.'
  showToast(msg, 'error')
  // ❌ SAI — không hard-code message ở FE
}
```

---

## 8. Checklist trước khi tạo Pull Request

### Backend
- [ ] Flyway migration file đặt tên đúng: `V[X]__[mo_ta].sql`
- [ ] Guards theo đúng thứ tự: 404 → 403 → 409 → 400
- [ ] Exception ném đúng loại (xem bảng mục 3, Bước 7)
- [ ] HTTP status code khớp contract: 200 / 201 / 204 / 400 / 403 / 404 / 409
- [ ] AuditLog ghi cho mọi mutation có tác động business
- [ ] Không có `System.out.println()` trong code production
- [ ] Unit test: ít nhất happy path + 1 guard thất bại chính

### Frontend
- [ ] Mọi API call qua `src/api/axios.js`, không dùng `fetch()` trực tiếp
- [ ] Store có đủ 3 state: `loading`, `error`, `data`
- [ ] Component có đủ 3 UI state: loading skeleton / empty state / data
- [ ] Toast hiển thị message từ API (`e.response?.data?.message`)
- [ ] Nút action bị khóa khi sai role/status + có hint giải thích
- [ ] Không có mock data trong code production (chỉ `src/mock/db.js` khi dev offline)
- [ ] Text tiếng Việt không vỡ layout ở độ dài thực

### Chung
- [ ] Không commit `.env`, secret, file upload thật
- [ ] Branch: `feat/[sprint]-[module]-[action]` — ví dụ: `feat/n1-tamung-create`
- [ ] PR title: `[Sprint N+1] Tạm ứng: Tạo và duyệt đề nghị`
- [ ] Mỗi PR tối đa 1 module

---

## Tài liệu tham chiếu

| Tài liệu | Đọc khi nào |
|---|---|
| `docs/reality/system-design.md` | Kiến trúc, DB schema tổng thể |
| `docs/reality/core-business.md` | Vòng đời đề tài, state machine |
| `docs/contracts/api/modules/*.yaml` | **Đọc đầu tiên** trước khi code module nào |
| `docs/contracts/events/state-transitions.yaml` | Tra event + actor + from/to |
| `docs/specs/luong-[N]/gd-[x.y]-*.md` | Chi tiết nghiệp vụ, guards, form fields |
| `app/PROJECT_KNOWLEDGE.md` | Route convention, store pattern, UI rules của FE |
| `app/backend/postman/` | Postman collection test API thủ công |
| `docs/decisions/ADR-004-optimistic-locking.md` | Bắt buộc nếu làm budget module |
