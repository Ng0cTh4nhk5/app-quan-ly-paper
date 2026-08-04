package com.rgms.modules.detai.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record TopicLifecycleResponse(
        Long id,
        String maSo,
        String tenDeTai,
        String status,
        Long chuNhiemId,
        String chuNhiemTen,
        Long kyNckhId,
        String kyNckhTen,
        String linhVucTen,
        LocalDate ngayBatDau,
        LocalDate ngayKetThuc,
        BigDecimal tongKinhPhi,
        BigDecimal tongTamUngDaGiaiNgan,
        Long hopDongId,
        LocalDateTime createdAt) {
}
