package com.rgms.modules.giahan.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.service.ExtensionService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ExtensionController — Module 1B Gia hạn thực hiện.
 *
 * GET    /api/v1/topics/{id}/extensions          → Danh sách (GV + NCKH)
 * POST   /api/v1/topics/{id}/extensions          → GV tạo đề nghị (201)
 * PATCH  /api/v1/extensions/{extId}/review       → NCKH duyệt/từ chối
 * POST   /api/v1/extensions/bulk                 → NCKH gia hạn hàng loạt
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ExtensionController {

    private final ExtensionService extensionService;

    @PreAuthorize("hasRole('NCKH')")
    @GetMapping("/extensions")
    public ResponseEntity<List<ExtensionResponse>> listByStatus(
            @RequestParam(defaultValue = "PENDING") ExtensionStatus status) {
        return ResponseEntity.ok(extensionService.listByStatus(status));
    }

    @PreAuthorize("hasAnyRole('GIANG_VIEN','NCKH','LANH_DAO')")
    @GetMapping("/topics/{id}/extensions")
    public ResponseEntity<List<ExtensionResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(extensionService.listByTopic(id, actor));
    }

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping("/topics/{id}/extensions")
    public ResponseEntity<ExtensionResponse> create(
            @PathVariable Long id,
            @Valid @RequestBody CreateExtensionRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(extensionService.createExtension(id, req, actor));
    }

    @PreAuthorize("hasRole('NCKH')")
    @PatchMapping("/extensions/{extId}/review")
    public ResponseEntity<ExtensionResponse> review(
            @PathVariable Long extId,
            @Valid @RequestBody ReviewExtensionRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(extensionService.reviewExtension(extId, req, actor));
    }

    @PreAuthorize("hasRole('NCKH')")
    @PostMapping("/extensions/bulk")
    public ResponseEntity<Map<String, Object>> bulk(
            @Valid @RequestBody BulkExtendRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {
        int count = extensionService.bulkExtend(req, actor);
        return ResponseEntity.ok(Map.of(
                "updatedCount", count,
                "additionalDays", req.additionalDays(),
                "message", "Đã gia hạn " + count + " đề tài thêm " + req.additionalDays() + " ngày."
        ));
    }
}
