package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.SystemConfigRequest;
import com.rgms.modules.admin.dto.SystemConfigResponse;
import com.rgms.modules.admin.entity.CauHinhHeThong;
import com.rgms.modules.admin.repo.CauHinhHeThongRepository;
import com.rgms.modules.admin.repo.KyNckhRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service: SystemConfigService
 * Spec Ref: F-AD-10, admin.yaml
 *
 * Manages per-cycle system configuration parameters
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemConfigService {

    private final CauHinhHeThongRepository configRepo;
    private final KyNckhRepository cycleRepo;

    public List<SystemConfigResponse> getConfigsByCycle(Long cycleId) {
        if (!cycleRepo.existsById(cycleId)) {
            throw new ResourceNotFoundException("Không tìm thấy Kỳ NCKH");
        }

        return configRepo.findByCycleId(cycleId).stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    public String getConfigValue(Long cycleId, String key, String defaultValue) {
        return configRepo.findByCycleIdAndConfigKey(cycleId, key)
            .map(CauHinhHeThong::getValueStr)
            .orElse(defaultValue);
    }

    public Integer getConfigInt(Long cycleId, String key, Integer defaultValue) {
        String value = getConfigValue(cycleId, key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            log.warn("⚠️ Invalid integer config: cycleId={}, key={}, value={}", cycleId, key, value);
            return defaultValue;
        }
    }

    public BigDecimal getConfigDecimal(Long cycleId, String key, BigDecimal defaultValue) {
        String value = getConfigValue(cycleId, key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            log.warn("⚠️ Invalid decimal config: cycleId={}, key={}, value={}", cycleId, key, value);
            return defaultValue;
        }
    }

    @Transactional
    public SystemConfigResponse updateConfig(Long cycleId, SystemConfigRequest request, String actor) {
        if (!cycleRepo.existsById(cycleId)) {
            throw new ResourceNotFoundException("Không tìm thấy Kỳ NCKH");
        }

        // Validate numeric values
        validateConfigValue(request.getConfigKey(), request.getValueStr());

        var configOpt = configRepo.findByCycleIdAndConfigKey(cycleId, request.getConfigKey());

        CauHinhHeThong config;
        String oldValue = null;

        if (configOpt.isPresent()) {
            config = configOpt.get();
            oldValue = config.getValueStr();
            config.setValueStr(request.getValueStr());
            config.setUpdatedBy(actor);
            config.setUpdatedAt(LocalDateTime.now());
        } else {
            config = CauHinhHeThong.builder()
                .cycleId(cycleId)
                .configKey(request.getConfigKey())
                .valueStr(request.getValueStr())
                .updatedBy(actor)
                .updatedAt(LocalDateTime.now())
                .build();
        }

        var saved = configRepo.save(config);

        // Log the change
        String changeDetail = oldValue != null
            ? String.format("Updated %s: %s → %s", request.getConfigKey(), oldValue, request.getValueStr())
            : String.format("Created %s: %s", request.getConfigKey(), request.getValueStr());

        log.info("✅ SystemConfig change: cycleId={}, key={}, detail={}, actor={}",
            cycleId, request.getConfigKey(), changeDetail, actor);

        return toResponse(saved);
    }

    private void validateConfigValue(String key, String value) {
        // Validate based on key type
        if (key.endsWith("_days") || key.endsWith("_members") || key.endsWith("_minimum")
            || key.equals("deadline_treo_draft_ngay")
            || key.equals("phan_bien_de_xuat_toi_thieu")) {
            try {
                int intValue = Integer.parseInt(value);
                if (intValue < 0) {
                    throw new BusinessException("INVALID_CONFIG_VALUE",
                        "Giá trị phải là số nguyên dương");
                }
            } catch (NumberFormatException e) {
                throw new BusinessException("INVALID_CONFIG_VALUE",
                    "Giá trị phải là số nguyên");
            }
        } else if (key.endsWith("_rate") || key.endsWith("_ty_le")) {
            try {
                BigDecimal decimalValue = new BigDecimal(value);
                if (decimalValue.compareTo(BigDecimal.ZERO) < 0
                    || decimalValue.compareTo(BigDecimal.ONE) > 0) {
                    throw new BusinessException("INVALID_CONFIG_VALUE",
                        "Tỷ lệ phải trong khoảng 0.0 - 1.0");
                }
            } catch (NumberFormatException e) {
                throw new BusinessException("INVALID_CONFIG_VALUE",
                    "Giá trị phải là số thập phân");
            }
        }
    }

    private SystemConfigResponse toResponse(CauHinhHeThong entity) {
        return SystemConfigResponse.builder()
            .id(entity.getId())
            .cycleId(entity.getCycleId())
            .configKey(entity.getConfigKey())
            .valueStr(entity.getValueStr())
            .updatedBy(entity.getUpdatedBy())
            .updatedAt(entity.getUpdatedAt())
            .build();
    }
}
