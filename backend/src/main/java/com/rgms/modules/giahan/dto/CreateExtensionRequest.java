package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** F-GV-11 — đề nghị gia hạn: lý do + hạn mới đều bắt buộc. */
public record CreateExtensionRequest(
        @NotNull(message = "Ngày kết thúc đề xuất không được để trống.")
        @Future(message = "Ngày đề xuất phải ở tương lai.")
        LocalDate proposedEndDate,
        @NotBlank(message = "Lý do gia hạn là bắt buộc.")
        @Size(max = 2000)
        String reason
) {}
