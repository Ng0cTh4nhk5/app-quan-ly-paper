package com.rgms.modules.admin.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.admin.dto.TemplateResponse;
import com.rgms.modules.admin.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Kho biểu mẫu cho mọi người dùng đã đăng nhập (UC-002 "Tải biểu mẫu từ kho mẫu").
 * Quản lý biểu mẫu (upload phiên bản mới) vẫn ở /api/v1/admin/templates (ADMIN).
 */
@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class TemplateLibraryController {

    private final TemplateService templateService;

    @GetMapping
    public ResponseEntity<List<TemplateResponse>> list() {
        return ResponseEntity.ok(templateService.listLatestTemplates());
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        TemplateService.TemplateFile f = templateService.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(f.resource());
    }
}
