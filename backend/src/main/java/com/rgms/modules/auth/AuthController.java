package com.rgms.modules.auth;

import com.rgms.exception.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Đăng nhập lấy JWT")
public class AuthController {

    private final AuthService authService;
    private final LoginRateLimiter rateLimiter;

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập",
            description = "Đăng nhập bằng tên đăng nhập hoặc email + mật khẩu. Trả JWT (hết hạn theo app.jwt.expiration-ms, mặc định 8 giờ).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đăng nhập thành công"),
            @ApiResponse(responseCode = "400", description = "Thiếu tên đăng nhập hoặc mật khẩu"),
            @ApiResponse(responseCode = "401", description = "Sai tên đăng nhập hoặc mật khẩu"),
            @ApiResponse(responseCode = "403", description = "Tài khoản bị khoá hoặc tài khoản tạm hết hiệu lực"),
            @ApiResponse(responseCode = "429", description = "Quá 60 lần đăng nhập/phút từ cùng địa chỉ IP")
    })
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request, HttpServletRequest http) {
        if (!rateLimiter.tryAcquire(http.getRemoteAddr())) {
            throw new BusinessException("Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau 1 phút.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
        AuthService.LoginResult result = authService.login(
                request == null ? null : request.getUsername(),
                request == null ? null : request.getPassword());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", result.token());
        body.put("userId", result.userId());
        body.put("username", result.username());
        body.put("hoTen", result.hoTen());
        body.put("role", result.role());
        return ResponseEntity.ok(body);
    }

    @Getter
    @Setter
    public static class LoginRequest {
        /** Tên đăng nhập hoặc email. */
        private String username;
        private String password;
    }
}
