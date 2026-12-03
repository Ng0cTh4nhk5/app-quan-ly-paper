package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** F-NK-14 — PATCH /topics/{id}/confirm-eligible (docs/contracts topic-lifecycle.yaml). */
@Getter
@Setter
public class ConfirmEligibleRequest {

    public enum Action { CONFIRM_ELIGIBLE, REQUEST_SUPPLEMENT }

    @NotNull(message = "action là bắt buộc (CONFIRM_ELIGIBLE | REQUEST_SUPPLEMENT).")
    private Action action;

    /** Bắt buộc khi action = REQUEST_SUPPLEMENT. */
    @Size(max = 5000)
    private String feedback;
}
