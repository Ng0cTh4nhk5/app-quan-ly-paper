package com.rgms.modules.budget.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.budget.dto.BudgetAdjustmentResponse;
import com.rgms.modules.budget.entity.AdjustmentStatus;
import com.rgms.modules.budget.service.BudgetAdjustmentService;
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
 * BudgetAdjustmentController — Module 1E: Điều chỉnh dự toán.
 *
 * GET    /api/v1/budget-adjustments?status=                  → NCKH: danh sách theo trạng thái
 * GET    /api/v1/topics/{id}/budget-adjustments              → Danh sách
 * POST   /api/v1/topics/{id}/budget-adjustments              → GV tạo (201)
 * DELETE /api/v1/budget-adjustments/{adjId}                  → GV rút
 * PATCH  /api/v1/budget-adjustments/{adjId}/review           → NCKH duyệt
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class BudgetAdjustmentController {

    private final BudgetAdjustmentService adjService;

    @PreAuthorize("hasRole('NCKH')")
    @GetMapping("/budget-adjustments")
    public ResponseEntity<List<BudgetAdjustmentResponse>> listByStatus(
            @RequestParam(defaultValue = "PENDING") AdjustmentStatus status) {
        return ResponseEntity.ok(adjService.listByStatus(status));
    }

    @PreAuthorize("hasAnyRole('GIANG_VIEN','NCKH','KE_TOAN','LANH_DAO')")
    @GetMapping("/topics/{id}/budget-adjustments")
    public ResponseEntity<List<BudgetAdjustmentResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(adjService.listByTopic(id, actor));
    }

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping("/topics/{id}/budget-adjustments")
    public ResponseEntity<BudgetAdjustmentResponse> create(
            @PathVariable Long id,
            @RequestBody CreateAdjustmentBody body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adjService.createAdjustment(
                        id, body.basedOnVersion(), body.reason(), body.items(), actor));
    }

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @DeleteMapping("/budget-adjustments/{adjId}")
    public ResponseEntity<BudgetAdjustmentResponse> withdraw(
            @PathVariable Long adjId,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(adjService.withdrawAdjustment(adjId, actor));
    }

    @PreAuthorize("hasRole('NCKH')")
    @PatchMapping("/budget-adjustments/{adjId}/review")
    public ResponseEntity<BudgetAdjustmentResponse> review(
            @PathVariable Long adjId,
            @RequestBody ReviewAdjustmentBody body,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(adjService.reviewAdjustment(adjId, body.approved(), body.feedback(), actor));
    }

    record CreateAdjustmentBody(
            Integer basedOnVersion,
            String reason,
            List<BudgetAdjustmentService.ItemDto> items
    ) {}

    record ReviewAdjustmentBody(@NotNull boolean approved, String feedback) {}
}
