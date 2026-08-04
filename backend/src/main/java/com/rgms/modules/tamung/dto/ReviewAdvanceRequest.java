package com.rgms.modules.tamung.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewAdvanceRequest(
        @NotNull(message = "Quyết định duyệt là bắt buộc.") AdvanceDecision decision,
        @Size(max = 2000, message = "Phản hồi không được vượt quá 2000 ký tự.") String feedback) {
}
