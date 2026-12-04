package com.rgms.modules.admin.mapper;

import com.rgms.modules.admin.dto.TemplateResponse;
import com.rgms.modules.admin.entity.BieuMauTemplate;
import org.springframework.stereotype.Component;

/**
 * Mapper: TemplateMapper
 */
@Component
public class TemplateMapper {

    public TemplateResponse toResponse(BieuMauTemplate entity) {
        return TemplateResponse.builder()
            .id(entity.getId())
            .maBieuMau(entity.getMaBieuMau())
            .tenBieuMau(entity.getTenBieuMau())
            .moTa(entity.getMoTa())
            .fileUrl("/api/v1/templates/" + entity.getId() + "/download")
            .loaiFile(entity.getLoaiFile())
            .version(entity.getVersion())
            .uploadedAt(entity.getUploadedAt())
            .build();
    }
}
