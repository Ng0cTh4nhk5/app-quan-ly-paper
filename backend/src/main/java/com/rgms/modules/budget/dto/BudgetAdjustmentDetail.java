package com.rgms.modules.budget.dto;

import com.rgms.modules.budget.entity.BudgetAdjustmentStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class BudgetAdjustmentDetail {
    private Long id;
    private Long topicId;
    private BudgetAdjustmentStatus status;
    private String reason;
    private List<AdjustmentLineItemResponse> lines;
    private String feedback;
    private LocalDateTime requestedAt;
    private LocalDateTime reviewedAt;
    private Integer newProposalVersion;
}
