package com.rgms.modules.admin.dto;

import com.rgms.modules.admin.entity.ResearchProgramLevel;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: CreateResearchProgramRequest
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateResearchProgramRequest {

    @NotBlank(message = "Mã chương trình không được để trống")
    private String maChuongTrinh;

    @NotBlank(message = "Tên chương trình không được để trống")
    private String tenChuongTrinh;

    @NotNull(message = "Cấp quản lý không được để trống")
    private ResearchProgramLevel capQuanLy;

    private ResearchProgramStatus status;
}
