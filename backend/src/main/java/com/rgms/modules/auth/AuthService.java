package com.rgms.modules.auth;

import com.rgms.exception.BusinessException;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Xác thực người dùng (NFR §6): mật khẩu bcrypt, chặn tài khoản khoá / tài khoản tạm hết hiệu lực.
 * Đăng nhập bằng tên đăng nhập hoặc email (admin-user.md: email dùng để đăng nhập).
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    static final String MSG_BAD_CREDENTIALS = "Tên đăng nhập hoặc mật khẩu không đúng.";
    static final String MSG_LOCKED = "Tài khoản đã bị khoá. Vui lòng liên hệ quản trị viên.";
    static final String MSG_EXPIRED = "Tài khoản tạm thời đã hết hiệu lực.";

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public LoginResult login(String login, String rawPassword) {
        if (login == null || login.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            throw new BusinessException("Vui lòng nhập tên đăng nhập và mật khẩu.", HttpStatus.BAD_REQUEST);
        }
        String key = login.trim();
        Optional<NguoiDung> found = nguoiDungRepository.findByUsername(key)
                .or(() -> nguoiDungRepository.findByEmail(key));

        // Cùng một thông báo cho "không có user" và "sai mật khẩu" để không lộ tên đăng nhập tồn tại.
        NguoiDung user = found
                .filter(u -> passwordMatches(rawPassword, u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(MSG_BAD_CREDENTIALS, HttpStatus.UNAUTHORIZED));

        String inactiveReason = inactiveReason(user, LocalDateTime.now());
        if (inactiveReason != null) {
            throw new BusinessException(inactiveReason, HttpStatus.FORBIDDEN);
        }

        Long donViId = user.getDonVi() != null ? user.getDonVi().getId() : null;
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getVaiTro(), donViId,
                user.getHoTen());
        return new LoginResult(token, user.getId(), user.getUsername(), user.getHoTen(), user.getVaiTro());
    }

    /** null nếu tài khoản đang được phép dùng; ngược lại là lý do bị chặn. */
    public static String inactiveReason(NguoiDung user, LocalDateTime now) {
        if (!"HOAT_DONG".equals(user.getTrangThai())) return MSG_LOCKED;
        if ("TAM_THOI".equals(user.getLoaiTaiKhoan())
                && user.getHieuLucDen() != null && now.isAfter(user.getHieuLucDen())) {
            return MSG_EXPIRED;
        }
        return null;
    }

    private boolean passwordMatches(String raw, String hash) {
        try {
            return hash != null && passwordEncoder.matches(raw, hash);
        } catch (IllegalArgumentException e) {
            // Hash không đúng định dạng (vd tài khoản seed đã bị vô hiệu ở V025) → coi như sai mật khẩu.
            return false;
        }
    }

    public record LoginResult(String token, Long userId, String username, String hoTen, String role) {
    }
}
