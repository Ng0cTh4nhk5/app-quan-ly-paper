# RGMS — Tài liệu Phát triển

> Thư mục này chứa tất cả tài liệu team cần khi lập trình.  
> Đọc theo thứ tự bên dưới khi mới tham gia dự án.

---

## Nội dung thư mục

| File | Đọc khi nào |
|---|---|
| [`00-dev-guide.md`](./00-dev-guide.md) | **Đọc đầu tiên.** Quy ước, cách thêm module BE/FE, guard pattern, PR checklist |
| [`01-sprint-plan.md`](./01-sprint-plan.md) | Kế hoạch chi tiết Sprint N+1 → N+4, task breakdown, effort, phân công |
| [`02-api-contract-review.md`](./02-api-contract-review.md) | Kết quả review API contracts — danh sách contract đã sẵn sàng |

---

## Tài liệu khác trong project

```
docs/
├── reality/
│   ├── system-design.md          ← Kiến trúc, DB schema đầy đủ
│   └── core-business.md          ← Vòng đời đề tài, state machine
├── contracts/
│   ├── api/modules/*.yaml         ← API contracts (nguồn sự thật)
│   └── events/state-transitions.yaml ← Toàn bộ 20 state transitions
├── specs/
│   ├── luong-1/                   ← Spec GĐ 1.x
│   ├── luong-2/                   ← Spec GĐ 2.x (Nghiệm thu)
│   ├── luong-3/                   ← Spec GĐ 3.x (Quyết toán)
│   └── luong-admin/               ← Spec GĐ 0.x (Admin)
└── decisions/
    └── ADR-004-optimistic-locking.md  ← Bắt buộc đọc nếu làm budget module

app/
├── backend/postman/               ← Postman collection để test API thủ công
├── PROJECT_KNOWLEDGE.md           ← Hướng dẫn FE cụ thể (routes, store pattern)
└── .dev-docs/                     ← Vị trí hiện tại
```

---

## Hướng dẫn nhanh cho thành viên mới

1. Đọc `.dev-docs/00-dev-guide.md` để nắm quy chuẩn lập trình.
2. Đọc `docs/reality/system-design.md` để hiểu kiến trúc và DB schema.
3. Xem `.dev-docs/01-sprint-plan.md` để nhận công việc.
4. Mở `docs/contracts/api/modules/[module].yaml` để đọc contract API trước khi viết code.
5. Đọc `docs/specs/luong-[N]/[gd].md` để hiểu chi tiết nghiệp vụ.

---

## Phân công hỗ trợ

- Thắc mắc về spec hoặc nghiệp vụ: liên hệ **BA / PO**.
- Thắc mắc về kiến trúc hoặc pattern: liên hệ **Tech Lead**.
- Cần điều chỉnh API contract YAML: **không tự ý sửa**, thảo luận với Tech Lead trước.
