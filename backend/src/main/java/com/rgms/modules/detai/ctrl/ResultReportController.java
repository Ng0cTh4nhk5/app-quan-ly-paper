package com.rgms.modules.detai.ctrl;

import com.rgms.modules.detai.dto.ConfirmEligibleRequest;
import com.rgms.modules.detai.dto.DeTaiDetailResponse;
import com.rgms.modules.detai.service.ResearchTopicService;
import com.rgms.modules.detai.service.ResultReportService;
import com.rgms.modules.files.dto.TaiLieuResponse;
import com.rgms.modules.files.mapper.TaiLieuMapper;
import com.rgms.shared.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GĐ 1.7 — báo cáo kết quả (docs/contracts/api/modules/topic-lifecycle.yaml).
 *
 * <pre>
 * POST  /api/v1/topics/{id}/result-reports   multipart: reportFile, evidenceFiles[]  → 201 (F-GV-12)
 * PATCH /api/v1/topics/{id}/confirm-eligible {action, feedback}                     → 200 (F-NK-14)
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/topics")
@RequiredArgsConstructor
public class ResultReportController {

    private final ResultReportService resultReportService;
    private final ResearchTopicService researchTopicService;
    private final TaiLieuMapper taiLieuMapper;

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping(value = "/{id}/result-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitReport(
            @PathVariable Long id,
            @RequestPart("reportFile") MultipartFile reportFile,
            @RequestPart(value = "evidenceFiles", required = false) List<MultipartFile> evidenceFiles,
            @AuthenticationPrincipal CustomUserDetails actor) {

        List<TaiLieuResponse> files = resultReportService.submitReport(id, reportFile, evidenceFiles, actor)
                .stream().map(taiLieuMapper::toResponse).toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("topicId", id);
        body.put("uploadedFiles", files);
        body.put("message", "Đã nộp báo cáo kết quả.");
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PreAuthorize("hasRole('NCKH')")
    @PatchMapping("/{id}/confirm-eligible")
    public ResponseEntity<DeTaiDetailResponse> confirmEligible(
            @PathVariable Long id,
            @Valid @RequestBody ConfirmEligibleRequest req,
            @AuthenticationPrincipal CustomUserDetails actor) {

        if (req.getAction() == ConfirmEligibleRequest.Action.CONFIRM_ELIGIBLE) {
            resultReportService.confirmEligible(id, actor);
        } else {
            resultReportService.requestSupplement(id, req.getFeedback(), actor);
        }
        return ResponseEntity.ok(researchTopicService.layChiTiet(id, actor));
    }
}
