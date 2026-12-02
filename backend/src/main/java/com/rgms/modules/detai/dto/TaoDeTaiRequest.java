package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request DTO cho tạo đề tài mới (F-GV-01).
 */
@Data
public class TaoDeTaiRequest {

    @NotBlank(message = "Tên đề tài không được để trống")
    @Size(max = 500, message = "Tên đề tài không được vượt quá 500 ký tự")
    private String tenDeTai;

    private String moTa;

    @Size(max = 255, message = "Lĩnh vực không được vượt quá 255 ký tự")
    private String linhVuc;

    @NotNull(message = "Kỳ NCKH không được để trống")
    private Long kyNckhId;

    /** Chương trình NCKH (F-AD-01) — quyết định Quy định hồ sơ áp dụng (F-AD-03 BR-01). */
    @NotNull(message = "Chương trình NCKH không được để trống")
    private Long chuongTrinhId;
}
