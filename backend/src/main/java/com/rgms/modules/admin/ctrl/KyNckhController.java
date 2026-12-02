package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.dto.CreateNckhCycleRequest;
import com.rgms.modules.admin.dto.NckhCycleDetailResponse;
import com.rgms.modules.admin.dto.NckhCycleResponse;
import com.rgms.modules.admin.dto.NckhCycleStatsResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.service.KyNckhService;
import com.rgms.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller: KyNckhController
 * Spec Ref: F-AD-04/05/06, admin.yaml
 *
 * Roles: ADMIN, NCKH (most endpoints), LANH_DAO (list/detail only)
 */
@RestController
@RequestMapping("/api/v1/admin/nckh-cycles")
@RequiredArgsConstructor
public class KyNckhController {

    private final KyNckhService cycleService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH', 'LANH_DAO')")
    public ResponseEntity<ApiResponse<List<NckhCycleResponse>>> listCycles(
        @RequestParam(required = false) CycleStatus status,
        @RequestParam(required = false) Integer namHoc
    ) {
        var cycles = cycleService.listCycles(status, namHoc);
        return ResponseEntity.ok(ApiResponse.success(cycles));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<NckhCycleResponse>> createCycle(
        @Valid @RequestBody CreateNckhCycleRequest request
    ) {
        var created = cycleService.createCycle(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(created));
    }

    @GetMapping("/{cycleId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH', 'LANH_DAO')")
    public ResponseEntity<ApiResponse<NckhCycleDetailResponse>> getCycleDetail(
        @PathVariable Long cycleId
    ) {
        var detail = cycleService.getCycleDetail(cycleId);
        return ResponseEntity.ok(ApiResponse.success(detail));
    }

    @GetMapping("/{cycleId}/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH', 'LANH_DAO')")
    public ResponseEntity<ApiResponse<NckhCycleStatsResponse>> getCycleStats(
        @PathVariable Long cycleId
    ) {
        return ResponseEntity.ok(ApiResponse.success(cycleService.getCycleStats(cycleId)));
    }

    @PatchMapping("/{cycleId}/open")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<NckhCycleResponse>> openCycle(
        @PathVariable Long cycleId
    ) {
        var opened = cycleService.openCycle(cycleId);
        return ResponseEntity.ok(ApiResponse.success(opened));
    }

    @PatchMapping("/{cycleId}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<NckhCycleResponse>> closeCycle(
        @PathVariable Long cycleId
    ) {
        var closed = cycleService.closeCycle(cycleId);
        return ResponseEntity.ok(ApiResponse.success(closed));
    }
}
