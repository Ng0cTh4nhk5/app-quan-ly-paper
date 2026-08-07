package com.rgms.modules.budget.ctrl;

import com.rgms.modules.budget.dto.*;
import com.rgms.modules.budget.service.BudgetAdjustmentService;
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
public class BudgetAdjustmentController {

    private final BudgetAdjustmentService budgetAdjustmentService;

    @GetMapping("/topics/{id}/budget-adjustments")
    @PreAuthorize("hasAnyRole('GIANG_VIEN', 'NCKH')")
    public ResponseEntity<List<BudgetAdjustmentSummary>> listBudgetAdjustments(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(
                budgetAdjustmentService.listBudgetAdjustments(id, currentUser.getId()));
    }

    @PostMapping("/topics/{id}/budget-adjustments")
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<BudgetAdjustmentDetail> createBudgetAdjustment(
            @PathVariable Long id,
            @Valid @RequestBody CreateAdjustmentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                budgetAdjustmentService.createAdjustment(id, request, currentUser.getId()));
    }

    @GetMapping("/budget-adjustments/{adjustmentId}")
    @PreAuthorize("hasAnyRole('GIANG_VIEN', 'NCKH')")
    public ResponseEntity<BudgetAdjustmentDetail> getBudgetAdjustment(
            @PathVariable Long adjustmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(
                budgetAdjustmentService.getBudgetAdjustment(adjustmentId, currentUser.getId()));
    }

    @DeleteMapping("/budget-adjustments/{adjustmentId}")
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<BudgetMessageResponse> withdrawBudgetAdjustment(
            @PathVariable Long adjustmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(
                budgetAdjustmentService.withdrawAdjustment(adjustmentId, currentUser.getId()));
    }

    @PatchMapping("/budget-adjustments/{adjustmentId}/review")
    @PreAuthorize("hasRole('NCKH')")
    public ResponseEntity<BudgetAdjustmentDetail> reviewBudgetAdjustment(
            @PathVariable Long adjustmentId,
            @Valid @RequestBody ReviewAdjustmentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok(
                budgetAdjustmentService.reviewAdjustment(adjustmentId, request, currentUser.getId()));
    }

}
