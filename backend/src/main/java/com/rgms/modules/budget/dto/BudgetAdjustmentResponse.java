package com.rgms.modules.budget.dto;

import com.rgms.modules.budget.entity.BudgetAdjustmentRequest;
import com.rgms.modules.detai.dto.TopicSummary;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Yêu cầu điều chỉnh dự toán trả ra API (không trả entity — tránh vòng lặp items ↔ adjustment). */
public record BudgetAdjustmentResponse(
        Long id,
        Long topicId,
        TopicSummary deTai,
        Integer basedOnVersion,
        String reason,
        String status,
        String feedback,
        Long reviewedByUserId,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt,
        BigDecimal chenhLech,
        List<Item> items
) {
    public record Item(Long id, String itemName, BigDecimal oldAmount, BigDecimal newAmount) {}

    public static BudgetAdjustmentResponse from(BudgetAdjustmentRequest e) {
        return from(e, null);
    }

    public static BudgetAdjustmentResponse from(BudgetAdjustmentRequest e, TopicSummary deTai) {
        List<Item> items = e.getItems().stream()
                .map(i -> new Item(i.getId(), i.getItemName(), i.getOldAmount(), i.getNewAmount()))
                .toList();
        BigDecimal delta = e.getItems().stream()
                .map(i -> i.getNewAmount().subtract(i.getOldAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BudgetAdjustmentResponse(e.getId(), e.getTopicId(), deTai, e.getBasedOnProposalVersion(), e.getReason(),
                e.getStatus() == null ? null : e.getStatus().name(), e.getFeedback(), e.getReviewedByUserId(),
                e.getCreatedAt(), e.getReviewedAt(), delta, items);
    }

}
