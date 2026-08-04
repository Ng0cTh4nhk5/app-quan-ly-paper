package com.rgms.modules.tamung.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdvanceResponse(
        Long id,
        Long topicId,
        Integer dotThu,
        BigDecimal amount,
        String purpose,
        String status,
        String feedback,
        String reviewedBy,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt) {
}
