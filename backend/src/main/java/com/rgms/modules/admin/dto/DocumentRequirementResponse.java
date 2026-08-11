package com.rgms.modules.admin.dto;

import com.rgms.modules.admin.entity.DocumentStage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: DocumentRequirementResponse
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentRequirementResponse {

    private Long id;
    private Long chuongTrinhId;
    private Long bieuMauId;
    private String tenBieuMau;
    private DocumentStage giaiDoan;
    private Boolean isRequired;
    private Boolean isMultiple;
    private Integer thuTuHienThi;
}
