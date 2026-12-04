package com.rgms.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO: TemplateResponse
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateResponse {

    private Long id;
    private String maBieuMau;
    private String tenBieuMau;
    private String moTa;
    private String fileUrl;
    private String loaiFile;
    private Integer version;
    private LocalDateTime uploadedAt;
}
