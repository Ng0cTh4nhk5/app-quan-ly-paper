package com.rgms.modules.admin.dto;

import com.rgms.modules.admin.entity.CycleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO: NckhCycleResponse
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NckhCycleResponse {

    private Long id;
    private String tenKy;
    private Integer namHoc;
    private LocalDate ngayBatDauNhanDangKy;
    private LocalDate ngayKetThucNhanDangKy;
    private BigDecimal tongKinhPhiDot;
    private String moTa;
    private CycleStatus trangThai;
    private LocalDateTime createdAt;
}
