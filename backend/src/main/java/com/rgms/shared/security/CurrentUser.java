package com.rgms.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Người dùng của request hiện tại (đã qua JwtAuthenticationFilter). */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** id người dùng đang đăng nhập; {@code null} khi không có (scheduler, khởi động hệ thống). */
    public static Long idOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user.getId();
        }
        return null;
    }
}
