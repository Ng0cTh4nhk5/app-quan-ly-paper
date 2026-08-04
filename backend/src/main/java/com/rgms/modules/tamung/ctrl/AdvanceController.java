package com.rgms.modules.tamung.ctrl;

import com.rgms.modules.tamung.dto.AdvanceResponse;
import com.rgms.modules.tamung.dto.CreateAdvanceRequest;
import com.rgms.modules.tamung.dto.ReviewAdvanceRequest;
import com.rgms.modules.tamung.service.AdvanceService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AdvanceController {

    private final AdvanceService service;

    @GetMapping("/topics/{id}/advances")
    @PreAuthorize("hasAnyRole('GIANG_VIEN', 'NCKH', 'PHONG_KE_TOAN')")
    public ResponseEntity<List<AdvanceResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.listByTopic(id, actor));
    }

    @PostMapping("/topics/{id}/advances")
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<AdvanceResponse> create(
            @PathVariable Long id,
            @Valid @RequestBody CreateAdvanceRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAdvance(id, request, actor));
    }

    @PatchMapping("/advances/{advanceId}/review")
    @PreAuthorize("hasRole('PHONG_KE_TOAN')")
    public ResponseEntity<AdvanceResponse> review(
            @PathVariable Long advanceId,
            @Valid @RequestBody ReviewAdvanceRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.reviewAdvance(advanceId, request, actor));
    }
}
