package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ReviewExtensionRequest(
        @NotNull(message = "Quyết định không được để trống.")
        ExtensionDecision decision,

        /** Ngày NCKH chấp thuận — bắt buộc khi APPROVED, có thể khác proposedEndDate */
        LocalDate approvedEndDate,

        String feedback
) {}
