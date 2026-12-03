package com.rgms.modules.tamung.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.tamung.dto.AdvanceResponse;
import com.rgms.modules.tamung.dto.CreateAdvanceRequest;
import com.rgms.modules.tamung.dto.ReviewAdvanceRequest;
import com.rgms.modules.tamung.service.AdvanceService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AdvanceController — Endpoints tạm ứng kinh phí (Module 1A).
 *
 * GET    /api/v1/topics/{id}/advances          → Danh sách (GV chủ nhiệm + KE_TOAN)
 * POST   /api/v1/topics/{id}/advances          → GV tạo đề nghị (201)
 * PATCH  /api/v1/advances/{advanceId}/review   → KE_TOAN duyệt/từ chối (200)
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AdvanceController {

    private final AdvanceService advanceService;

    @PreAuthorize("hasRole('KE_TOAN')")
    @GetMapping("/advances")
    public ResponseEntity<List<AdvanceResponse>> listByStatus(
            @RequestParam(defaultValue = "CHO_DUYET") AdvanceStatus status) {
        return ResponseEntity.ok(advanceService.listByStatus(status));
    }

    @PreAuthorize("hasAnyRole('GIANG_VIEN','NCKH','KE_TOAN','LANH_DAO')")
    @GetMapping("/topics/{id}/advances")
    public ResponseEntity<List<AdvanceResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(advanceService.listByTopic(id, actor));
    }

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping("/topics/{id}/advances")
    public ResponseEntity<AdvanceResponse> create(
            @PathVariable Long id,
            @Valid @RequestBody CreateAdvanceRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(advanceService.createAdvance(id, req, actor));
    }

    @PreAuthorize("hasRole('KE_TOAN')")
    @PatchMapping("/advances/{advanceId}/review")
    public ResponseEntity<AdvanceResponse> review(
            @PathVariable Long advanceId,
            @Valid @RequestBody ReviewAdvanceRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(advanceService.reviewAdvance(advanceId, req, actor));
    }
}
