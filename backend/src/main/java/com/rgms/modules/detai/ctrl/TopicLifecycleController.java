package com.rgms.modules.detai.ctrl;

import com.rgms.modules.detai.dto.ConfirmEligibilityRequest;
import com.rgms.modules.detai.dto.ResultReportResponse;
import com.rgms.modules.detai.dto.TopicLifecycleResponse;
import com.rgms.modules.detai.service.ExecutionReportService;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/topics")
@RequiredArgsConstructor
public class TopicLifecycleController {

    private final ExecutionReportService service;

    @PostMapping(value = "/{id}/result-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('GIANG_VIEN')")
    public ResponseEntity<ResultReportResponse> submitReport(
            @PathVariable Long id,
            @RequestPart("reportFile") MultipartFile reportFile,
            @RequestPart(value = "evidenceFiles", required = false) List<MultipartFile> evidenceFiles,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.submitReport(id, reportFile, evidenceFiles, actor));
    }

    @PatchMapping("/{id}/confirm-eligible")
    @PreAuthorize("hasRole('NCKH')")
    public ResponseEntity<TopicLifecycleResponse> confirmEligible(
            @PathVariable Long id,
            @Valid @RequestBody ConfirmEligibilityRequest request,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(service.confirmEligible(id, request, actor));
    }
}
