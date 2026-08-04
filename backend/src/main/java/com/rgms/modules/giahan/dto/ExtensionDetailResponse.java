package com.rgms.modules.giahan.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExtensionDetailResponse(
        Long id,
        Long topicId,
        String status,
        LocalDate proposedEndDate,
        LocalDate approvedEndDate,
        String reason,
        String feedback,
        LocalDate previousEndDate,
        LocalDateTime requestedAt,
        LocalDateTime reviewedAt) {
}
