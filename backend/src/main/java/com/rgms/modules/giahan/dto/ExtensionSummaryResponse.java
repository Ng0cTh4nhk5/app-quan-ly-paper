package com.rgms.modules.giahan.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExtensionSummaryResponse(
        Long id,
        LocalDate proposedEndDate,
        LocalDate approvedEndDate,
        String status,
        LocalDateTime requestedAt) {
}
