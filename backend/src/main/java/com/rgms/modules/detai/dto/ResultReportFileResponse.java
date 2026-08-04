package com.rgms.modules.detai.dto;

import java.time.LocalDateTime;

public record ResultReportFileResponse(
        Long id,
        String loai,
        String fileName,
        String fileUrl,
        LocalDateTime uploadedAt) {
}
