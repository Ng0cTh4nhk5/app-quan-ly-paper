package com.rgms.modules.detai.ctrl;

import com.rgms.modules.detai.dto.CreateWithdrawRequest;
import com.rgms.modules.detai.dto.ReviewWithdrawRequest;
import com.rgms.modules.detai.dto.WithdrawMessageResponse;
import com.rgms.modules.detai.dto.WithdrawRequestResponse;
import com.rgms.modules.detai.service.TopicLifecycleService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WithdrawController {

    private final TopicLifecycleService topicLifecycleService;

    @PostMapping("/topics/{id}/withdraw")
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<WithdrawMessageResponse> requestWithdraw(
            @PathVariable Long id,
            @Valid @RequestBody CreateWithdrawRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(topicLifecycleService.requestWithdraw(id, request, currentUser.getId()));
    }

    @PatchMapping("/withdraw-requests/{withdrawRequestId}/review")
    @PreAuthorize("hasRole('NCKH')")
    public ResponseEntity<WithdrawRequestResponse> reviewWithdraw(
            @PathVariable Long withdrawRequestId,
            @Valid @RequestBody ReviewWithdrawRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(
                topicLifecycleService.processWithdraw(withdrawRequestId, request, currentUser.getId()));
    }
}
