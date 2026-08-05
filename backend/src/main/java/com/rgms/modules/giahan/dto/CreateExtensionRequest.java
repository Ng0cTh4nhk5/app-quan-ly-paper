package com.rgms.modules.giahan.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record CreateExtensionRequest(
        @NotNull(message = "Ngày kết thúc đề xuất không được để trống.")
        @Future(message = "Ngày đề xuất phải ở tương lai.")
        LocalDate proposedEndDate,

        String reason
) {}
