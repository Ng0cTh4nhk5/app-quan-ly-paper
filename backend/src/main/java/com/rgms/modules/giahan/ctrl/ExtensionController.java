package com.rgms.modules.giahan.ctrl;

import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.service.ExtensionService;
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
public class ExtensionController {

    private final ExtensionService service;

    @GetMapping("/topics/{id}/extensions")
    @PreAuthorize("hasAnyRole('GIANG_VIEN', 'NCKH')")
    public ResponseEntity<List<ExtensionSummaryResponse>> list(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.listByTopic(id, actor));
    }

    @PostMapping("/topics/{id}/extensions")
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<ExtensionDetailResponse> create(
            @PathVariable Long id,
            @Valid @RequestBody CreateExtensionRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createExtension(id, request, actor));
    }

    @PatchMapping("/extensions/{extensionId}/review")
    @PreAuthorize("hasRole('NCKH')")
    public ResponseEntity<ExtensionDetailResponse> review(
            @PathVariable Long extensionId,
            @Valid @RequestBody ReviewExtensionRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.reviewExtension(extensionId, request, actor));
    }

    @PostMapping("/extensions/bulk")
    @PreAuthorize("hasRole('NCKH')")
    public ResponseEntity<BulkExtensionResponse> bulk(
            @Valid @RequestBody BulkExtensionRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.bulkExtend(request, actor));
    }
}
