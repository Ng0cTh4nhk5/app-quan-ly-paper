package com.rgms.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * DTO: NckhCycleDetailResponse
 * Spec Ref: admin.yaml
 *
 * Extends NckhCycleResponse with aggregated statistics
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class NckhCycleDetailResponse extends NckhCycleResponse {

    private Integer tongDeTai;
    private Integer dangXuLy;
    private Integer hoanTat;
    private Integer biHuy;

    @Builder(builderMethodName = "detailBuilder")
    public NckhCycleDetailResponse(
        Long id,
        String tenKy,
        Integer namHoc,
        java.time.LocalDate ngayBatDauNhanDangKy,
        java.time.LocalDate ngayKetThucNhanDangKy,
        java.math.BigDecimal tongKinhPhiDot,
        String moTa,
        com.rgms.modules.admin.entity.CycleStatus trangThai,
        java.time.LocalDateTime createdAt,
        Integer tongDeTai,
        Integer dangXuLy,
        Integer hoanTat,
        Integer biHuy
    ) {
        super(id, tenKy, namHoc, ngayBatDauNhanDangKy, ngayKetThucNhanDangKy,
            tongKinhPhiDot, moTa, trangThai, createdAt);
        this.tongDeTai = tongDeTai;
        this.dangXuLy = dangXuLy;
        this.hoanTat = hoanTat;
        this.biHuy = biHuy;
    }
}
