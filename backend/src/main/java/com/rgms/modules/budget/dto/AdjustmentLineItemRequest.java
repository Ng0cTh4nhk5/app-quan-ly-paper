package com.rgms.modules.budget.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class AdjustmentLineItemRequest {

    @NotNull(message = "Khoản chi cần điều chỉnh là bắt buộc.")
    private Long budgetLineItemId;

    @NotNull(message = "Số tiền mới đề nghị là bắt buộc.")
    @PositiveOrZero(message = "Số tiền mới đề nghị không được âm.")
    private BigDecimal newAmount;

    private String justification;
}
