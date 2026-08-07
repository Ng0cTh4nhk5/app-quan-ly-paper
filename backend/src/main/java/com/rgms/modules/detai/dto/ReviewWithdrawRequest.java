package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewWithdrawRequest {

    @NotNull(message = "Quyết định xử lý là bắt buộc.")
    private WithdrawDecision decision;

    private String feedback;
}
