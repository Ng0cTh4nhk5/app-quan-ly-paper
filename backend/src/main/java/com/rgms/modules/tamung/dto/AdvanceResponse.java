package com.rgms.modules.tamung.dto;

import com.rgms.modules.detai.dto.TopicSummary;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Đề nghị tạm ứng. {@code hanMuc} giúp Kế toán thấy ngay tổng kinh phí, đã giải ngân, tỷ lệ tối đa
 * và số còn được tạm ứng (F-KT-01 "Thông tin chi tiết").
 */
public record AdvanceResponse(
        Long id,
        Long topicId,
        TopicSummary deTai,
        Integer dotThu,
        BigDecimal amount,
        String purpose,
        String status,
        String feedback,
        String reviewedByName,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt,
        HanMuc hanMuc
) {
    public record HanMuc(BigDecimal kinhPhi, BigDecimal tyLeTamUng, BigDecimal daGiaiNgan, BigDecimal conLai) {}
}
