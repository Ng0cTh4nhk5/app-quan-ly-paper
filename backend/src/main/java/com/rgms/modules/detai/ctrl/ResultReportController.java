package com.rgms.modules.detai.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.service.ResultReportService;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * ResultReportController — Module 1C: Báo cáo kết quả.
 *
 * POST  /api/v1/topics/{id}/result-report           → GV nộp báo cáo (201)
 * POST  /api/v1/topics/{id}/confirm-eligible        → P.NCKH xác nhận đủ ĐK (200)
 */
@RestController
@RequestMapping("/api/v1/topics")
@RequiredArgsConstructor
public class ResultReportController {

    private final ResultReportService resultReportService;

    @PreAuthorize("hasRole('GIANG_VIEN')")
    @PostMapping("/{id}/result-report")
    public ResponseEntity<Map<String, Object>> submitReport(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails actor) {

        String note = body != null ? body.get("note") : null;
        resultReportService.submitReport(id, note, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Đã ghi nhận nộp báo cáo kết quả cho đề tài #" + id + "."));
    }

    @PreAuthorize("hasRole('NCKH')")
    @PostMapping("/{id}/confirm-eligible")
    public ResponseEntity<DeTai> confirmEligible(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor) {
        return ResponseEntity.ok(resultReportService.confirmEligible(id, actor));
    }
}
