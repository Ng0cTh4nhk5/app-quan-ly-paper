package com.rgms.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO: CreateNckhCycleRequest
 * Spec Ref: admin.yaml
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateNckhCycleRequest {

    @NotBlank(message = "Tên kỳ không được để trống")
    private String tenKy;

    @NotNull(message = "Năm học không được để trống")
    private Integer namHoc;

    @NotNull(message = "Ngày bắt đầu nhận đăng ký không được để trống")
    private LocalDate ngayBatDauNhanDangKy;

    @NotNull(message = "Ngày kết thúc nhận đăng ký không được để trống")
    private LocalDate ngayKetThucNhanDangKy;

    private BigDecimal tongKinhPhiDot;

    private String moTa;
}
