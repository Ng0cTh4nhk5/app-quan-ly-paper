package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.service.ResearchProgramService;
import com.rgms.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller: ResearchProgramController
 * Spec Ref: F-AD-01, admin.yaml
 *
 * Roles: ADMIN, NCKH_STAFF
 */
@RestController
@RequestMapping("/api/v1/admin/research-programs")
@RequiredArgsConstructor
public class ResearchProgramController {

    private final ResearchProgramService programService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<List<ResearchProgramResponse>>> listPrograms(
        @RequestParam(required = false) ResearchProgramStatus status
    ) {
        var programs = programService.listPrograms(status);
        return ResponseEntity.ok(ApiResponse.success(programs));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<ResearchProgramResponse>> createProgram(
        @Valid @RequestBody CreateResearchProgramRequest request
    ) {
        var created = programService.createProgram(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(created));
    }

    @PutMapping("/{programId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<ResearchProgramResponse>> updateProgram(
        @PathVariable Long programId,
        @Valid @RequestBody CreateResearchProgramRequest request
    ) {
        var updated = programService.updateProgram(programId, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{programId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<Void> deleteProgram(@PathVariable Long programId) {
        programService.deleteProgram(programId);
        return ResponseEntity.noContent().build();
    }
}
