package com.rgms.modules.detai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Chương trình NCKH cho dropdown chọn chương trình khi tạo đề tài. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChuongTrinhOptionResponse {
    private Long id;
    private String ma;
    private String ten;
    /** CO_SO | CAP_BO | QUOC_GIA */
    private String capQuanLy;
}
