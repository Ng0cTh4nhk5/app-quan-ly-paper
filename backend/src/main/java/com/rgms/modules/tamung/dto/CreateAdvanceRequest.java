package com.rgms.modules.tamung.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateAdvanceRequest(
        @NotNull(message = "Số tiền tạm ứng là bắt buộc.")
        @DecimalMin(value = "0.01", message = "Số tiền tạm ứng phải lớn hơn 0.")
        BigDecimal amount,
        @Size(max = 2000, message = "Mục đích không được vượt quá 2000 ký tự.")
        String purpose) {
}
