package com.rgms.modules.tamung.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request body cho PATCH /advances/{id}/review.
 * feedback: bắt buộc khi decision == REJECTED — validate ở Service layer.
 */
public record ReviewAdvanceRequest(
        @NotNull(message = "Quyết định duyệt/từ chối không được để trống.")
        AdvanceDecision decision,

        String feedback
) {}
