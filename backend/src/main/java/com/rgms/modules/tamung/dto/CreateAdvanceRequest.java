package com.rgms.modules.tamung.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Request body cho POST /topics/{id}/advances.
 * amount: số tiền đề nghị (phải > 0).
 * purpose: mục đích sử dụng (tuỳ chọn).
 */
public record CreateAdvanceRequest(
        @NotNull(message = "Số tiền tạm ứng không được để trống.")
        @Positive(message = "Số tiền tạm ứng phải lớn hơn 0.")
        BigDecimal amount,

        String purpose
) {}
