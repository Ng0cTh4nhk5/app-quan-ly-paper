package com.rgms.modules.budget.dto;

import com.rgms.modules.budget.entity.BudgetAdjustmentStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class BudgetAdjustmentSummary {
    private Long id;
    private BudgetAdjustmentStatus status;
    private String reason;
    private LocalDateTime requestedAt;
    private String requestedBy;
}
