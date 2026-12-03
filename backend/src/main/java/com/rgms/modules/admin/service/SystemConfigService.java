package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final AuditLogWriter audit;

    /**
     * Bộ tham số mặc định cho mỗi Kỳ NCKH — gd-0-1-cau-hinh-chuong-trinh.md F-AD-10
     * (cùng giá trị với seed V022). Tham số không được xoá, chỉ được cập nhật (GUARD-2),
     * nên kỳ mới luôn được khởi tạo đủ bộ này.
     */
    public static final Map<String, String> DEFAULT_CONFIGS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("deadline_treo_draft_ngay", "90");
        m.put("deadline_treo_bo_sung_ngay", "30");
        m.put("deadline_treo_sua_thuyet_minh_ngay", "30");
        m.put("deadline_treo_lap_hop_dong_ngay", "30");
        m.put("phan_bien_de_xuat_toi_thieu", "2");
        m.put("han_chinh_sua_sau_nghiem_thu_ngay", "30");
        DEFAULT_CONFIGS = Map.copyOf(m);
    }

    /**
     * Tỷ lệ tạm ứng tối đa mặc định (luong-ngang/admin-config.md: max_advance_rate = 0.7).
     * Cấu hình toàn hệ thống cho tham số này thuộc Luồng ngang (Stage 3); tới lúc đó dùng hằng số này.
     */
    public static final BigDecimal DEFAULT_MAX_ADVANCE_RATE = new BigDecimal("0.70");

    /** Tạo các tham số mặc định còn thiếu cho một kỳ (idempotent). */
    @Transactional
    public void initDefaultsForCycle(Long cycleId, String actor) {
        DEFAULT_CONFIGS.forEach((key, value) -> {
            if (!configRepo.existsByCycleIdAndConfigKey(cycleId, key)) {
                configRepo.save(CauHinhHeThong.builder()
                    .cycleId(cycleId)
                    .configKey(key)
                    .valueStr(value)
                    .updatedBy(actor)
                    .build());
            }
        });
    }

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
        // gd-0-1 F-AD-10: CAP_NHAT_CAU_HINH mức INFO, ghi giá trị cũ và mới (mã/mức theo spec từng giai đoạn).
        if (!request.getValueStr().equals(oldValue)) {
            audit.writeSystem("CAP_NHAT_CAU_HINH", AuditLogWriter.INFO, AuditLogWriter.meta(
                "kyNckhId", cycleId, "configKey", request.getConfigKey(),
                "giaTriCu", oldValue, "giaTriMoi", request.getValueStr()));
        }

        return toResponse(saved);
    }

    /**
     * admin.yaml SystemConfigResponse: object phẳng {cycleId, <key>: integer..., updatedBy, updatedAt}.
     * Key thiếu trong DB trả về giá trị mặc định F-AD-10.
     */
    public Map<String, Object> getConfigMap(Long cycleId) {
        if (!cycleRepo.existsById(cycleId)) {
            throw new ResourceNotFoundException("Không tìm thấy Kỳ NCKH");
        }
        var rows = configRepo.findByCycleId(cycleId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cycleId", cycleId);
        DEFAULT_CONFIGS.keySet().stream().sorted().forEach(key -> {
            String raw = rows.stream().filter(r -> key.equals(r.getConfigKey()))
                .map(CauHinhHeThong::getValueStr).findFirst().orElse(DEFAULT_CONFIGS.get(key));
            result.put(key, Integer.valueOf(raw));
        });
        rows.stream()
            .filter(r -> r.getUpdatedAt() != null)
            .max(java.util.Comparator.comparing(CauHinhHeThong::getUpdatedAt))
            .ifPresent(latest -> {
                result.put("updatedBy", latest.getUpdatedBy());
                result.put("updatedAt", latest.getUpdatedAt());
            });
        return result;
    }

    /** admin.yaml UpdateSystemConfigRequest: chỉ truyền các key cần đổi; key lạ → 422. */
    @Transactional
    public Map<String, Object> updateConfigs(Long cycleId, Map<String, Integer> values, String actor) {
        if (values == null || values.isEmpty()) {
            throw new BusinessException("INVALID_CONFIG_VALUE", "Không có tham số nào để cập nhật.");
        }
        values.forEach((key, value) -> {
            if (!DEFAULT_CONFIGS.containsKey(key)) {
                throw new BusinessException("UNKNOWN_CONFIG_KEY", "Tham số không hợp lệ: " + key);
            }
            updateConfig(cycleId,
                SystemConfigRequest.builder().configKey(key)
                    .valueStr(value == null ? "" : String.valueOf(value)).build(),
                actor);
        });
        return getConfigMap(cycleId);
    }

    private void validateConfigValue(String key, String value) {
        // F-AD-10 GUARD-1: các tham số chuẩn là số nguyên dương (> 0)
        if (DEFAULT_CONFIGS.containsKey(key)) {
            try {
                if (Integer.parseInt(value) > 0) return;
            } catch (NumberFormatException ignored) {
                // rơi xuống throw bên dưới
            }
            throw new BusinessException("INVALID_CONFIG_VALUE",
                "Giá trị không hợp lệ. Vui lòng nhập số nguyên dương.");
        }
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
