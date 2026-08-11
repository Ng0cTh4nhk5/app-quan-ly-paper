package com.rgms.modules.admin.dto;

import com.rgms.modules.admin.entity.ResearchProgramLevel;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO: ResearchProgramResponse
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResearchProgramResponse {

    private Long id;
    private String maChuongTrinh;
    private String tenChuongTrinh;
    private ResearchProgramLevel capQuanLy;
    private ResearchProgramStatus status;
    private LocalDateTime createdAt;
}
