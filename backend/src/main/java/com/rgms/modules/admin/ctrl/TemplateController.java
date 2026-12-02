package com.rgms.modules.admin.ctrl;

import com.rgms.modules.admin.dto.TemplateResponse;
import com.rgms.modules.admin.service.TemplateService;
import com.rgms.shared.dto.ApiResponse;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Controller: TemplateController
 * Spec Ref: F-AD-02, admin.yaml
 *
 * Roles: ADMIN (upload), ADMIN+NCKH_STAFF (list)
 */
@RestController
@RequestMapping("/api/v1/admin/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'NCKH_STAFF')")
    public ResponseEntity<ApiResponse<List<TemplateResponse>>> listTemplates() {
        var templates = templateService.listTemplates();
        return ResponseEntity.ok(ApiResponse.success(templates));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<TemplateResponse>> uploadTemplate(
        @RequestParam String maBieuMau,
        @RequestParam String tenBieuMau,
        @RequestParam(required = false) String moTa,
        @RequestParam("file") MultipartFile file,
        @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        var uploaded = templateService.uploadTemplate(
            maBieuMau,
            tenBieuMau,
            moTa,
            file,
            userDetails.getUsername()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(uploaded));
    }
}
