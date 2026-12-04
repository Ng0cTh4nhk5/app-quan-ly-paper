package com.rgms.modules.detai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeTaiResponse {

    private Long id;
    private String maSo;
    private String tenDeTai;
    private String trangThai;
    private String chuNhiem;
    private Long chuNhiemId;
    private String kyNckh;
    private BigDecimal kinhPhi;
    private Boolean baoCaoDaNop;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
