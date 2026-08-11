package com.rgms.shared.util;

import com.rgms.modules.admin.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Utility: SystemConfigReader
 * Provides static-like helper methods for reading system config
 *
 * Usage:
 *   int maxDays = configReader.getInt(cycleId, "max_extension_days", 90);
 *   BigDecimal rate = configReader.getDecimal(cycleId, "max_advance_rate", BigDecimal.valueOf(0.70));
 */
@Component
@RequiredArgsConstructor
public class SystemConfigReader {

    private final SystemConfigService configService;

    public String getString(Long cycleId, String key, String defaultValue) {
        return configService.getConfigValue(cycleId, key, defaultValue);
    }

    public Integer getInt(Long cycleId, String key, Integer defaultValue) {
        return configService.getConfigInt(cycleId, key, defaultValue);
    }

    public BigDecimal getDecimal(Long cycleId, String key, BigDecimal defaultValue) {
        return configService.getConfigDecimal(cycleId, key, defaultValue);
    }

    public Boolean getBoolean(Long cycleId, String key, Boolean defaultValue) {
        String value = configService.getConfigValue(cycleId, key, null);
        if (value == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value);
    }
}
