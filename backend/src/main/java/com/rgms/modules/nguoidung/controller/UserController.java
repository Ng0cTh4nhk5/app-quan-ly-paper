package com.rgms.modules.nguoidung.controller;

import com.rgms.exception.BusinessException;
import com.rgms.modules.nguoidung.dto.UserOptionResponse;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * GET /api/v1/users?role=TO_PHAN_BIEN — danh sách tài khoản đang hoạt động theo vai trò, để Phòng NCKH
 * chọn thành viên tổ phản biện (GĐ 1.4). Quản lý người dùng đầy đủ thuộc Luồng ngang (Stage 3).
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    /** Vai trò được phép tra cứu qua endpoint này (không lộ danh sách Admin/Kế toán...). */
    private static final Set<String> LOOKUP_ROLES = Set.of(Roles.TO_PHAN_BIEN);

    private final NguoiDungRepository nguoiDungRepository;

    @PreAuthorize("hasAnyRole('NCKH','ADMIN')")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<UserOptionResponse>> listByRole(@RequestParam String role) {
        if (!LOOKUP_ROLES.contains(role)) {
            throw new BusinessException("Không hỗ trợ tra cứu vai trò " + role + ".", HttpStatus.BAD_REQUEST);
        }
        return ResponseEntity.ok(nguoiDungRepository.findByVaiTroAndTrangThai(role, "HOAT_DONG").stream()
                .sorted(Comparator.comparing(u -> u.getHoTen() == null ? "" : u.getHoTen()))
                .map(UserOptionResponse::of)
                .toList());
    }
}
