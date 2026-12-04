package com.rgms.modules.admin.mapper;

import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import org.springframework.stereotype.Component;

/**
 * Mapper: ResearchProgramMapper
 */
@Component
public class ResearchProgramMapper {

    public ResearchProgram toEntity(CreateResearchProgramRequest request) {
        return ResearchProgram.builder()
            .maChuongTrinh(request.getMaChuongTrinh())
            .tenChuongTrinh(request.getTenChuongTrinh())
            .capQuanLy(request.getCapQuanLy())
            .status(request.getStatus() != null ? request.getStatus() : ResearchProgramStatus.ACTIVE)
            .build();
    }

    public ResearchProgramResponse toResponse(ResearchProgram entity) {
        return ResearchProgramResponse.builder()
            .id(entity.getId())
            .maChuongTrinh(entity.getMaChuongTrinh())
            .tenChuongTrinh(entity.getTenChuongTrinh())
            .capQuanLy(entity.getCapQuanLy())
            .status(entity.getStatus())
            .createdAt(entity.getCreatedAt())
            .build();
    }
}
