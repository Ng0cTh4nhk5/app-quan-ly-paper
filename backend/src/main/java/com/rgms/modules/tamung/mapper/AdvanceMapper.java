package com.rgms.modules.tamung.mapper;

import com.rgms.modules.tamung.dto.AdvanceResponse;
import com.rgms.modules.tamung.entity.AdvanceRequest;
import org.springframework.stereotype.Component;

@Component
public class AdvanceMapper {

    public AdvanceResponse toResponse(AdvanceRequest entity) {
        return new AdvanceResponse(
                entity.getId(),
                entity.getTopicId(),
                entity.getDotThu(),
                entity.getAmount(),
                entity.getPurpose(),
                entity.getStatus().name(),
                entity.getFeedback(),
                entity.getReviewedBy() != null ? entity.getReviewedBy().getHoTen() : null,
                entity.getReviewedAt(),
                entity.getCreatedAt());
    }
}
