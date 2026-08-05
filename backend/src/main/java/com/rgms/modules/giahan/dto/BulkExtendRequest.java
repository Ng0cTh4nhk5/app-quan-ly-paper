package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BulkExtendRequest(
        @NotNull @Min(value = 1, message = "Số ngày gia hạn phải >= 1.")
        Integer additionalDays,

        String reason
) {}
