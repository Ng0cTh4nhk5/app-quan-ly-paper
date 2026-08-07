package com.rgms.modules.budget.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * BudgetProposal — Snapshot du toan theo version.
 *
 * Mo hinh Optimistic Locking cho Dieu chinh Du toan (1E):
 *   - Moi lan GV tao de tai, seed BudgetProposal version = 1 (tu dong).
 *   - Khi NCKH APPROVED mot BudgetAdjustmentRequest, tao record moi voi version+1.
 *   - GV gui yeu cau dieu chinh phai kem basedOnVersion = version hien tai.
 *   - Neu basedOnVersion != currentVersion -> 409 CONFLICT (stale).
 *
 * ADR: ADR-004-optimistic-locking.md
 */
@Entity
@Table(name = "budget_proposals",
       uniqueConstraints = @UniqueConstraint(
               name = "ux_budget_proposal_topic_version",
               columnNames = {"topic_id", "version"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BudgetProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * ID de tai tuong ung.
     */
    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    /**
     * Version bat dau tu 1, tang dan moi lan NCKH approve dieu chinh.
     */
    @Column(name = "version", nullable = false)
    private Integer version;

    /**
     * Tong kinh phi (snapshot tai thoi diem version nay).
     */
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    /**
     * ID cua BudgetAdjustmentRequest tao ra version nay (null voi version=1).
     */
    @Column(name = "adjustment_request_id")
    private Long adjustmentRequestId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
