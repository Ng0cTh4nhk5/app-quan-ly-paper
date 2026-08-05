package com.rgms.modules.tamung.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity AdvanceRequest — Đề nghị tạm ứng kinh phí.
 *
 * Quy tắc nghiệp vụ (từ budget.yaml + sprint plan 1A):
 *  - Mỗi đề tài có thể có nhiều đợt tạm ứng (dotThu tự tăng per topic).
 *  - Tại 1 thời điểm chỉ được có 1 đề nghị ở trạng thái CHO_DUYET.
 *  - Tổng tạm ứng ≤ max_advance_rate × kinh phí hợp đồng.
 *
 * DB: advance_requests (V011)
 */
@Entity
@Table(name = "advance_requests")
@Getter
@Setter
public class AdvanceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    /** Số thứ tự đợt tạm ứng — tự tăng per topic trong Service layer */
    @Column(name = "dot_thu", nullable = false)
    private Integer dotThu;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(columnDefinition = "TEXT")
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdvanceStatus status = AdvanceStatus.CHO_DUYET;

    /** Lý do từ chối — bắt buộc khi status == BI_TU_CHOI */
    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
