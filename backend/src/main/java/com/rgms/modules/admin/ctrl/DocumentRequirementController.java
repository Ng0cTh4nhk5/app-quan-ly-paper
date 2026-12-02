package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.dto.CreateDocumentRequirementRequest;
import com.rgms.modules.admin.dto.DocumentRequirementResponse;
import com.rgms.modules.admin.service.DocumentRequirementService;
import com.rgms.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller: DocumentRequirementController
 * Spec Ref: F-AD-03, admin.yaml
 *
 * Roles: ADMIN, NCKH
 */
@RestController
@RequestMapping("/api/v1/admin/research-programs/{programId}/document-requirements")
@RequiredArgsConstructor
public class DocumentRequirementController {

    private final DocumentRequirementService docReqService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<List<DocumentRequirementResponse>>> listRequirements(
        @PathVariable Long programId
    ) {
        var requirements = docReqService.listRequirements(programId);
        return ResponseEntity.ok(ApiResponse.success(requirements));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<ApiResponse<DocumentRequirementResponse>> createRequirement(
        @PathVariable Long programId,
        @Valid @RequestBody CreateDocumentRequirementRequest request
    ) {
        var created = docReqService.createRequirement(programId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(created));
    }

    @DeleteMapping("/{requirementId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH')")
    public ResponseEntity<Void> deleteRequirement(
        @PathVariable Long programId,
        @PathVariable Long requirementId
    ) {
        docReqService.deleteRequirement(programId, requirementId);
        return ResponseEntity.noContent().build();
    }
}
