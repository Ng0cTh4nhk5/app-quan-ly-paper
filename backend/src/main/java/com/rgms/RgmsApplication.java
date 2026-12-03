package com.rgms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class RgmsApplication {

    /** Mọi deadline nghiệp vụ tính theo giờ Việt Nam, không phụ thuộc múi giờ máy chủ. */
    public static final String APP_TIME_ZONE = "Asia/Ho_Chi_Minh";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
        SpringApplication.run(RgmsApplication.class, args);
    }
}
