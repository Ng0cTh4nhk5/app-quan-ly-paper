package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Body chung cho thao tác bắt buộc ghi lý do (treo, huỷ, thu hồi đề tài). */
@Getter
@Setter
public class LyDoRequest {

    @NotBlank(message = "Lý do là bắt buộc")
    @Size(max = 2000, message = "Lý do tối đa 2000 ký tự")
    private String lyDo;
}
