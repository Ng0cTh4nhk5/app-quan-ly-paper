package com.rgms.modules.budget.mapper;

import com.rgms.modules.budget.dto.*;
import com.rgms.modules.budget.entity.BudgetAdjustmentRequest;
import org.springframework.stereotype.Component;

@Component
public class BudgetMapper {

    public BudgetAdjustmentSummary toSummary(BudgetAdjustmentRequest entity) {
        return BudgetAdjustmentSummary.builder()
                .id(entity.getId())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .requestedAt(entity.getRequestedAt())
                .requestedBy(entity.getRequestedBy().getHoTen())
                .build();
    }

    public BudgetAdjustmentDetail toDetail(BudgetAdjustmentRequest entity) {
        var lines = entity.getItems().stream()
                .map(item -> AdjustmentLineItemResponse.builder()
                        .budgetLineItemId(item.getLineItem().getId())
                        .oldAmount(item.getOldAmount())
                        .newAmount(item.getNewAmount())
                        .justification(item.getJustification())
                        .build())
                .toList();

        return BudgetAdjustmentDetail.builder()
                .id(entity.getId())
                .topicId(entity.getDeTai().getId())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .lines(lines)
                .feedback(entity.getFeedback())
                .requestedAt(entity.getRequestedAt())
                .reviewedAt(entity.getReviewedAt())
                .newProposalVersion(entity.getNewProposalVersion())
                .build();
    }

}
