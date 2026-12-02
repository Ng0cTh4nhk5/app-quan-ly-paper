package com.rgms.modules.admin.mapper;

import com.rgms.modules.admin.dto.DocumentRequirementResponse;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import org.springframework.stereotype.Component;

/**
 * Mapper: DocumentRequirementMapper
 */
@Component
public class DocumentRequirementMapper {

    public DocumentRequirementResponse toResponse(DocumentRequirementConfig entity, String tenBieuMau) {
        return DocumentRequirementResponse.builder()
            .id(entity.getId())
            .chuongTrinhId(entity.getChuongTrinhId())
            .bieuMauId(entity.getBieuMauId())
            .tenBieuMau(tenBieuMau)
            .giaiDoan(entity.getGiaiDoan())
            .isRequired(entity.getIsRequired())
            .isMultiple(entity.getIsMultiple())
            .thuTuHienThi(entity.getThuTuHienThi())
            .build();
    }
}
