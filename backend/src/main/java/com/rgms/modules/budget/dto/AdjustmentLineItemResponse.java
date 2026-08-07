package com.rgms.modules.budget.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
public class AdjustmentLineItemResponse {
    private Long budgetLineItemId;
    private BigDecimal oldAmount;
    private BigDecimal newAmount;
    private String justification;
}
