package com.rgms.modules.admin.dto;

import com.rgms.modules.admin.entity.DocumentStage;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: CreateDocumentRequirementRequest
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDocumentRequirementRequest {

    @NotNull(message = "Biểu mẫu không được để trống")
    private Long bieuMauId;

    @NotNull(message = "Giai đoạn không được để trống")
    private DocumentStage giaiDoan;

    @NotNull(message = "Trường isRequired không được để trống")
    private Boolean isRequired;

    @Builder.Default
    private Boolean isMultiple = false;

    @Builder.Default
    private Integer thuTuHienThi = 0;
}
