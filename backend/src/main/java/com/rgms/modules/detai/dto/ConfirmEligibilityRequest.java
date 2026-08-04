package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmEligibilityRequest(
        @NotNull(message = "Hành động xác nhận là bắt buộc.") ConfirmEligibilityAction action,
        @Size(max = 4000, message = "Phản hồi không được vượt quá 4000 ký tự.") String feedback) {
}
