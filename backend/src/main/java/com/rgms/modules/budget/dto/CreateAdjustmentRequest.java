package com.rgms.modules.budget.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class CreateAdjustmentRequest {

    @NotBlank(message = "Lý do điều chỉnh là bắt buộc.")
    private String reason;

    @NotNull(message = "Version dự toán hiện tại là bắt buộc.")
    @Positive(message = "Version dự toán phải lớn hơn 0.")
    private Integer basedOnProposalVersion;

    @Valid
    @NotEmpty(message = "Danh sách khoản chi điều chỉnh không được rỗng.")
    private List<AdjustmentLineItemRequest> lines = new ArrayList<>();
}
