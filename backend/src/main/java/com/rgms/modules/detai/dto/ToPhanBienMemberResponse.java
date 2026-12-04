package com.rgms.modules.detai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thành viên tổ phản biện và kết quả của từng người (hiển thị ở trang chi tiết NCKH/GV).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToPhanBienMemberResponse {

    /** NguoiDung.id (thành viên PB) */
    private Long id;

    private String hoTen;

    /** CHUA_NOP | CHAP_NHAN | CAN_SUA | TU_CHOI */
    private String ketQua;

    private String nhanXet;
}
