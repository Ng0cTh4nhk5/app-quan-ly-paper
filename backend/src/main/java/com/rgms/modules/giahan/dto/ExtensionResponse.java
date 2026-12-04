package com.rgms.modules.giahan.dto;

import com.rgms.modules.detai.dto.TopicSummary;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExtensionResponse(
        Long id,
        Long topicId,
        TopicSummary deTai,
        LocalDate proposedEndDate,
        LocalDate approvedEndDate,
        LocalDate previousEndDate,
        String reason,
        String feedback,
        String status,
        LocalDateTime requestedAt,
        LocalDateTime reviewedAt
) {}
