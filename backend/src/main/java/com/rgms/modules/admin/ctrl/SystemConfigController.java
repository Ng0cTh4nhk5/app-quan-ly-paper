package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller: SystemConfigController
 * Spec Ref: F-AD-10, admin.yaml
 *
 * Roles: ADMIN (GET, PUT), NCKH (GET)
 */
@RestController
@RequestMapping("/api/v1/admin/nckh-cycles/{cycleId}/system-config")
@RequiredArgsConstructor
public class SystemConfigController {

    private final SystemConfigService configService;

    // Response theo admin.yaml SystemConfigResponse (object phẳng theo key)
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConfigs(
        @PathVariable Long cycleId
    ) {
        return ResponseEntity.ok(ApiResponse.success(configService.getConfigMap(cycleId)));
    }

    // admin.yaml: NCKH chỉ được xem, không được sửa tham số hệ thống
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateConfig(
        @PathVariable Long cycleId,
        @RequestBody Map<String, Integer> request,   // admin.yaml UpdateSystemConfigRequest
        Authentication auth
    ) {
        var updated = configService.updateConfigs(cycleId, request, auth.getName());
        return ResponseEntity.ok(ApiResponse.success(updated));
    }
}
