package com.rgms.modules.detai.dto;

import com.rgms.modules.detai.entity.WithdrawRequest;

import java.time.LocalDateTime;

/** Yêu cầu rút đề tài (F-GV-13 / F-NK-15). */
public record WithdrawResponse(
        Long id,
        Long topicId,
        TopicSummary deTai,
        String reason,
        String status,
        String feedback,
        LocalDateTime requestedAt,
        LocalDateTime reviewedAt
) {
    public static WithdrawResponse of(WithdrawRequest w, TopicSummary deTai) {
        return new WithdrawResponse(w.getId(), w.getTopicId(), deTai, w.getReason(),
                w.getStatus() == null ? null : w.getStatus().name(), w.getFeedback(),
                w.getRequestedAt(), w.getReviewedAt());
    }
}
