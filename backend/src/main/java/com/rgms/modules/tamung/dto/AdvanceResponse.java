package com.rgms.modules.tamung.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response cho mọi endpoint trả về AdvanceRequest.
 * reviewedByName: tên Kế toán duyệt (null nếu chưa duyệt).
 */
public record AdvanceResponse(
        Long id,
        Long topicId,
        Integer dotThu,
        BigDecimal amount,
        String purpose,
        String status,
        String feedback,
        String reviewedByName,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt
) {}
