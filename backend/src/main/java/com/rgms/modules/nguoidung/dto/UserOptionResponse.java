package com.rgms.modules.nguoidung.dto;

import com.rgms.modules.nguoidung.entity.NguoiDung;

/** Người dùng rút gọn để chọn trong form (vd NCKH chọn thành viên tổ phản biện). Không có thông tin nhạy cảm. */
public record UserOptionResponse(Long id, String username, String hoTen, String email, String role, String donVi) {

    public static UserOptionResponse of(NguoiDung u) {
        return new UserOptionResponse(u.getId(), u.getUsername(), u.getHoTen(), u.getEmail(), u.getVaiTro(),
                u.getDonVi() != null ? u.getDonVi().getTen() : null);
    }
}
