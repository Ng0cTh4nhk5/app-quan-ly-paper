package com.rgms.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Bật tác vụ định kỳ (SYS-01 tự treo đề tài). Tắt bằng {@code app.scheduler.enabled=false}
 * (vd test tích hợp không muốn cron chạy nền).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
