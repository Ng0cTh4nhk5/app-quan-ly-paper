package com.rgms.shared.security;

import jakarta.annotation.PostConstruct;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-ms}")
    private long jwtExpirationMs;

    /** Fail-fast khi khởi động: không chạy với secret rỗng / quá ngắn (HS256 cần ≥ 32 byte). */
    @PostConstruct
    void validateSecret() {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "Thiếu cấu hình JWT_SECRET (app.jwt.secret) hoặc ngắn hơn 32 byte. "
                            + "Đặt biến môi trường JWT_SECRET trước khi chạy.");
        }
    }

    public String generateToken(Long userId, String username, String role) {
        return generateToken(userId, username, role, null);
    }

    public String generateToken(Long userId, String username, String role, Long donViId) {
        return generateToken(userId, username, role, donViId, null);
    }

    /** {@code hoTen} chỉ để giao diện hiển thị lời chào; không dùng cho phân quyền. */
    public String generateToken(Long userId, String username, String role, Long donViId, String hoTen) {
        Date now = new Date();
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + jwtExpirationMs));

        if (donViId != null) {
            builder.claim("donViId", donViId);
        }
        if (hoTen != null && !hoTen.isBlank()) {
            builder.claim("hoTen", hoTen);
        }

        return builder.signWith(getSigningKey(), Jwts.SIG.HS256).compact();
    }

    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public CustomUserDetails toUserDetails(String token) {
        Claims claims = parseClaims(token);
        Long userId = Long.valueOf(claims.getSubject());
        String username = claims.get("username", String.class);
        String role = claims.get("role", String.class);
        return new CustomUserDetails(userId, username, "", role, true, false);
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
