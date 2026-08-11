package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.dto.SystemConfigRequest;
import com.rgms.modules.admin.dto.SystemConfigResponse;
import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller: SystemConfigController
 * Spec Ref: F-AD-10, admin.yaml
 *
 * Roles: ADMIN, NCKH_STAFF
 */
@RestController
@RequestMapping("/api/v1/admin/nckh-cycles/{cycleId}/system-config")
@RequiredArgsConstructor
public class SystemConfigController {

    private final SystemConfigService configService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<List<SystemConfigResponse>>> getConfigs(
        @PathVariable Long cycleId
    ) {
        var configs = configService.getConfigsByCycle(cycleId);
        return ResponseEntity.ok(ApiResponse.success(configs));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<SystemConfigResponse>> updateConfig(
        @PathVariable Long cycleId,
        @Valid @RequestBody SystemConfigRequest request,
        Authentication auth
    ) {
        String actor = auth.getName();
        var updated = configService.updateConfig(cycleId, request, actor);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }
}
