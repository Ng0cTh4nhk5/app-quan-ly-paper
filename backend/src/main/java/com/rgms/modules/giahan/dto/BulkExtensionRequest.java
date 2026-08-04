package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BulkExtensionRequest(
        @NotNull(message = "Số ngày gia hạn là bắt buộc.")
        @Min(value = 1, message = "Số ngày gia hạn phải lớn hơn 0.") Integer additionalDays,
        @NotBlank(message = "Lý do gia hạn là bắt buộc.")
        @Size(max = 4000, message = "Lý do không được vượt quá 4000 ký tự.") String reason) {
}
