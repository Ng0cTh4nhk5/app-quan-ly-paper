package com.rgms.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: SystemConfigRequest
 * Spec Ref: F-AD-10, admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemConfigRequest {

    @NotBlank(message = "Config key không được để trống")
    private String configKey;

    @NotNull(message = "Giá trị không được để trống")
    private String valueStr;
}
