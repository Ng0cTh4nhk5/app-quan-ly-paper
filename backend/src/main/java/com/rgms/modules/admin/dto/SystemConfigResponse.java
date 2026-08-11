package com.rgms.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO: SystemConfigResponse
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemConfigResponse {

    private Long id;
    private Long cycleId;
    private String configKey;
    private String valueStr;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
