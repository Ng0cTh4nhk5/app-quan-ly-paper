package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** F-NK-13 — gia hạn hàng loạt (bất khả kháng): số ngày + lý do đều bắt buộc. */
public record BulkExtendRequest(
        @NotNull @Min(value = 1, message = "Số ngày gia hạn phải >= 1.")
        @Max(value = 3650, message = "Số ngày gia hạn quá lớn.")
        Integer additionalDays,
        @NotBlank(message = "Lý do gia hạn hàng loạt là bắt buộc.")
        @Size(max = 2000)
        String reason
) {}
