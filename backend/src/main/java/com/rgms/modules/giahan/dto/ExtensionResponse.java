package com.rgms.modules.giahan.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExtensionResponse(
        Long id,
        Long topicId,
        LocalDate proposedEndDate,
        LocalDate approvedEndDate,
        LocalDate previousEndDate,
        String reason,
        String feedback,
        String status,
        LocalDateTime requestedAt,
        LocalDateTime reviewedAt
) {}
