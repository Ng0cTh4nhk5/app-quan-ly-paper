package com.rgms.modules.detai.ctrl;

import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.service.WithdrawService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * WithdrawController — Module 1D: Rút đề tài.
 *
 * POST  /api/v1/topics/{id}/withdraw                   → GV tạo yêu cầu (201)
 * PATCH /api/v1/withdraw-requests/{withdrawId}/review  → NCKH duyệt/từ chối
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WithdrawController {

    private final WithdrawService withdrawService;

    @PostMapping("/topics/{id}/withdraw")
    public ResponseEntity<WithdrawRequest> requestWithdraw(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        String reason = body.get("reason");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(withdrawService.requestWithdraw(id, reason, actor));
    }

    @PatchMapping("/withdraw-requests/{withdrawId}/review")
    public ResponseEntity<WithdrawRequest> processWithdraw(
            @PathVariable Long withdrawId,
            @RequestBody WithdrawReviewBody body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(withdrawService.processWithdraw(withdrawId, body.approved(), body.feedback(), actor));
    }

    record WithdrawReviewBody(@NotNull boolean approved, String feedback) {}
}
