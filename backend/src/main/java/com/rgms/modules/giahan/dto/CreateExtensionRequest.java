package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateExtensionRequest(
        @NotNull(message = "Ngày kết thúc đề xuất là bắt buộc.") LocalDate proposedEndDate,
        @NotBlank(message = "Lý do gia hạn là bắt buộc.")
        @Size(max = 4000, message = "Lý do không được vượt quá 4000 ký tự.") String reason) {
}
