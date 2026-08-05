package com.rgms.modules.budget.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "budget_adjustment_items")
@Getter
@Setter
public class BudgetAdjustmentItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adjustment_id", nullable = false)
    private BudgetAdjustmentRequest adjustment;

    @Column(name = "item_name", nullable = false, length = 255)
    private String itemName;

    @Column(name = "old_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal oldAmount;

    @Column(name = "new_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal newAmount;
}
