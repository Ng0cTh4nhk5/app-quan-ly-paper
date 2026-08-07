package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateWithdrawRequest {

    @NotBlank(message = "Lý do rút đề tài là bắt buộc.")
    private String reason;
}
