package com.rgms.modules.giahan.mapper;

import com.rgms.modules.giahan.dto.ExtensionDetailResponse;
import com.rgms.modules.giahan.dto.ExtensionSummaryResponse;
import com.rgms.modules.giahan.entity.ExtensionRequest;
import org.springframework.stereotype.Component;

@Component
public class ExtensionMapper {

    public ExtensionSummaryResponse toSummary(ExtensionRequest entity) {
        return new ExtensionSummaryResponse(
                entity.getId(), entity.getProposedEndDate(), entity.getApprovedEndDate(),
                entity.getStatus().name(), entity.getRequestedAt());
    }

    public ExtensionDetailResponse toDetail(ExtensionRequest entity) {
        return new ExtensionDetailResponse(
                entity.getId(), entity.getTopicId(), entity.getStatus().name(),
                entity.getProposedEndDate(), entity.getApprovedEndDate(), entity.getReason(),
                entity.getFeedback(), entity.getPreviousEndDate(), entity.getRequestedAt(), entity.getReviewedAt());
    }
}
