package com.rgms.modules.detai.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** GĐ 1.3 — GV nộp lại hồ sơ bổ sung; ghi chú (tuỳ chọn) gửi kèm cho Phòng NCKH, lưu trong AuditLog. */
@Data
public class NopBoSungRequest {
    @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
    private String ghiChu;
}
