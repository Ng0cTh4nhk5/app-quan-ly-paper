package com.rgms.modules.budget.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "budget_adjustment_items",
        uniqueConstraints = @UniqueConstraint(name = "uq_budget_adjustment_line",
                columnNames = {"adjustment_id", "line_item_id"}))
@Getter
@Setter
public class BudgetAdjustmentItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adjustment_id", nullable = false)
    private BudgetAdjustmentRequest adjustment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_item_id", nullable = false)
    private BudgetProposalItem lineItem;

    @Column(name = "old_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal oldAmount;

    @Column(name = "new_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal newAmount;

    @Column(columnDefinition = "TEXT")
    private String justification;
}
