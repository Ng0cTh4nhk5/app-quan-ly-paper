package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ReviewExtensionRequest(
        @NotNull(message = "Quyết định duyệt là bắt buộc.") ExtensionDecision decision,
        @Size(max = 4000, message = "Phản hồi không được vượt quá 4000 ký tự.") String feedback,
        LocalDate newEndDate) {
}
