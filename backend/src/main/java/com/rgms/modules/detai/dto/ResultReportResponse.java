package com.rgms.modules.detai.dto;

import java.util.List;

public record ResultReportResponse(
        Long topicId,
        List<ResultReportFileResponse> uploadedFiles,
        String message) {
}
