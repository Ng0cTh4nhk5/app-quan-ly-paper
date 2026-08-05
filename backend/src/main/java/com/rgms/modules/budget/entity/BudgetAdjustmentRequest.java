package com.rgms.modules.budget.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity BudgetAdjustmentRequest — Yêu cầu điều chỉnh dự toán (Module 1E).
 *
 * Optimistic Locking: basedOnProposalVersion phải khớp với version hiện tại
 * của BudgetProposal khi tạo yêu cầu → 409 CONFLICT nếu bị race.
 * DB: budget_adjustment_requests (V014)
 */
@Entity
@Table(name = "budget_adjustment_requests")
@Getter
@Setter
public class BudgetAdjustmentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    /** OL key — version BudgetProposal tại thời điểm tạo */
    @Column(name = "based_on_proposal_version", nullable = false)
    private Integer basedOnProposalVersion;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdjustmentStatus status = AdjustmentStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @OneToMany(mappedBy = "adjustment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BudgetAdjustmentItem> items = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
