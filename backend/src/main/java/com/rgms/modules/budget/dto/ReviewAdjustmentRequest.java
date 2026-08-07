package com.rgms.modules.budget.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewAdjustmentRequest {

    @NotNull(message = "Quyết định xử lý là bắt buộc.")
    private AdjustmentDecision decision;

    private String feedback;
}
