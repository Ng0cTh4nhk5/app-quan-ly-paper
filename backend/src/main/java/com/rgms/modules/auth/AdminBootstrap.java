package com.rgms.modules.auth;

import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.security.Roles;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Tạo tài khoản ADMIN đầu tiên cho môi trường thật (tài khoản seed đã bị khoá ở V025).
 *
 * Chỉ chạy khi đặt {@code app.bootstrap.admin-password} (vd biến môi trường BOOTSTRAP_ADMIN_PASSWORD)
 * VÀ hệ thống chưa có ADMIN nào đang hoạt động. Sau lần chạy đầu nên bỏ biến môi trường này.
 */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String email;

    public AdminBootstrap(NguoiDungRepository nguoiDungRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap.admin-username:admin}") String username,
                          @Value("${app.bootstrap.admin-password:}") String password,
                          @Value("${app.bootstrap.admin-email:admin@rgms.local}") String email) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
        this.email = email;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(password)) return;
        if (nguoiDungRepository.existsByVaiTroAndTrangThai(Roles.ADMIN, "HOAT_DONG")) {
            log.info("AdminBootstrap: đã có ADMIN hoạt động — bỏ qua.");
            return;
        }
        if (password.length() < 12) {
            throw new IllegalStateException("app.bootstrap.admin-password phải có ít nhất 12 ký tự.");
        }
        NguoiDung admin = nguoiDungRepository.findByUsername(username).orElseGet(() -> {
            NguoiDung u = new NguoiDung();
            u.setUsername(username);
            u.setEmail(email);
            u.setHoTen("Quản trị viên");
            u.setLoaiTaiKhoan("CHINH_THUC");
            return u;
        });
        admin.setVaiTro(Roles.ADMIN);
        admin.setTrangThai("HOAT_DONG");
        admin.setPasswordHash(passwordEncoder.encode(password));
        nguoiDungRepository.save(admin);
        log.warn("AdminBootstrap: đã tạo/kích hoạt tài khoản ADMIN '{}'. Hãy bỏ app.bootstrap.admin-password.", username);
    }
}
