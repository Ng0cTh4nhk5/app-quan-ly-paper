package com.rgms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

import java.util.TimeZone;

/**
 * Xác thực chỉ qua JWT (JwtAuthenticationFilter) — không dùng UserDetailsService mặc định của Boot
 * (tránh bean inMemoryUserDetailsManager với mật khẩu sinh ngẫu nhiên in ra log).
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class RgmsApplication {

    /** Mọi deadline nghiệp vụ tính theo giờ Việt Nam, không phụ thuộc múi giờ máy chủ. */
    public static final String APP_TIME_ZONE = "Asia/Ho_Chi_Minh";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
        SpringApplication.run(RgmsApplication.class, args);
    }
}
