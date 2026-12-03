package com.rgms.modules.detai.ctrl;

import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.security.TopicAccessPolicy;
import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.detai.dto.WithdrawResponse;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.detai.service.WithdrawService;
import com.rgms.shared.security.CustomUserDetails;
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
 * GET   /api/v1/withdraw-requests                      → NCKH xem queue (filter ?status=PENDING)
 * POST  /api/v1/topics/{id}/withdraw                   → GV tạo yêu cầu (201)
 * PATCH /api/v1/withdraw-requests/{withdrawId}/review  → NCKH duyệt/từ chối
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WithdrawController {

    private final WithdrawService withdrawService;
    private final TopicAccessPolicy topicAccessPolicy;
    private final DeTaiRepository deTaiRepository;

    @PreAuthorize("hasRole('NCKH')")
    @GetMapping("/withdraw-requests")
    public ResponseEntity<List<WithdrawResponse>> listByStatus(
            @RequestParam(defaultValue = "PENDING") WithdrawStatus status) {
        return ResponseEntity.ok(withdrawService.listByStatus(status));
    }

    /** Lịch sử yêu cầu rút của một đề tài — chủ nhiệm và NCKH xem. */
    @PreAuthorize("hasAnyRole('GIANG_VIEN','NCKH')")
    @GetMapping("/topics/{id}/withdraw-requests")
    public ResponseEntity<List<WithdrawResponse>> listByTopic(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        topicAccessPolicy.requireView(deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id)), actor);
        return ResponseEntity.ok(withdrawService.listByTopic(id));
    }

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping("/topics/{id}/withdraw")
    public ResponseEntity<WithdrawResponse> requestWithdraw(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(withdrawService.requestWithdraw(id, reason, actor));
    }

    @PreAuthorize("hasRole('NCKH')")
    @PatchMapping("/withdraw-requests/{withdrawId}/review")
    public ResponseEntity<WithdrawResponse> processWithdraw(
            @PathVariable Long withdrawId,
            @RequestBody WithdrawReviewBody body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(withdrawService.processWithdraw(
                withdrawId, body.approved(), body.feedback(), actor));
    }

    record WithdrawReviewBody(@NotNull boolean approved, String feedback) {}
}
