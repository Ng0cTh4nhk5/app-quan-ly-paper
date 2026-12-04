package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.SystemConfigRequest;
import com.rgms.modules.admin.dto.SystemConfigResponse;
import com.rgms.modules.admin.entity.CauHinhHeThong;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.repo.CauHinhHeThongRepository;
import com.rgms.modules.admin.repo.KyNckhRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SystemConfigService — Unit Tests")
class SystemConfigServiceTest {

    @Mock CauHinhHeThongRepository configRepo;
    @Mock KyNckhRepository cycleRepo;
    @Mock com.rgms.modules.auditlog.service.AuditLogWriter audit;

    @InjectMocks SystemConfigService configService;

    private KyNckh cycle;
    private CauHinhHeThong maxAdvanceRateConfig;

    @BeforeEach
    void setUp() {
        cycle = KyNckh.builder()
                .id(1L)
                .tenKy("Kỳ 2026-2027")
                .build();

        maxAdvanceRateConfig = CauHinhHeThong.builder()
                .id(1L)
                .cycleId(1L)
                .configKey("max_advance_rate")
                .valueStr("0.7")
                .updatedBy("admin")
                .build();
    }

    @Test
    @DisplayName("Get config with default value")
    void testGetConfig_WithDefault() {
        when(configRepo.findByCycleIdAndConfigKey(1L, "max_advance_rate"))
                .thenReturn(Optional.empty());

        String value = configService.getConfigValue(1L, "max_advance_rate", "0.7");

        assertThat(value).isEqualTo("0.7");
    }

    @Test
    @DisplayName("Get config returns stored value")
    void testGetConfig_ReturnsStoredValue() {
        when(configRepo.findByCycleIdAndConfigKey(1L, "max_advance_rate"))
                .thenReturn(Optional.of(maxAdvanceRateConfig));

        String value = configService.getConfigValue(1L, "max_advance_rate", "0.7");

        assertThat(value).isEqualTo("0.7");
    }

    @Test
    @DisplayName("Update config successfully")
    void testUpdateConfig_Success() {
        SystemConfigRequest request = SystemConfigRequest.builder()
                .configKey("max_advance_rate")
                .valueStr("0.8")
                .build();

        when(cycleRepo.existsById(1L)).thenReturn(true);
        when(configRepo.findByCycleIdAndConfigKey(1L, "max_advance_rate"))
                .thenReturn(Optional.of(maxAdvanceRateConfig));
        when(configRepo.save(any(CauHinhHeThong.class))).thenReturn(maxAdvanceRateConfig);

        configService.updateConfig(1L, request, "admin");

        verify(configRepo).save(argThat(config ->
                config.getValueStr().equals("0.8") &&
                config.getUpdatedBy().equals("admin")
        ));
    }

    @Test
    @DisplayName("Update config creates new entry if not exists")
    void testUpdateConfig_CreatesNew() {
        SystemConfigRequest request = SystemConfigRequest.builder()
                .configKey("council_min_members")
                .valueStr("5")
                .build();

        when(cycleRepo.existsById(1L)).thenReturn(true);
        when(configRepo.findByCycleIdAndConfigKey(1L, "council_min_members"))
                .thenReturn(Optional.empty());
        when(configRepo.save(any(CauHinhHeThong.class))).thenReturn(new CauHinhHeThong());

        configService.updateConfig(1L, request, "admin");

        verify(configRepo).save(argThat(config ->
                config.getConfigKey().equals("council_min_members") &&
                config.getValueStr().equals("5") &&
                config.getCycleId().equals(1L)
        ));
    }

    @Test
    @DisplayName("Update config validates positive integer")
    void testUpdateConfig_ValidatesPositiveInteger() {
        SystemConfigRequest request = SystemConfigRequest.builder()
                .configKey("max_extension_days")
                .valueStr("-10")
                .build();

        when(cycleRepo.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> configService.updateConfig(1L, request, "admin"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Giá trị phải là số nguyên dương");

        verify(configRepo, never()).save(any());
    }

    @Test
    @DisplayName("Update config validates rate range")
    void testUpdateConfig_ValidatesRateRange() {
        SystemConfigRequest request = SystemConfigRequest.builder()
                .configKey("max_advance_rate")
                .valueStr("1.5")
                .build();

        when(cycleRepo.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> configService.updateConfig(1L, request, "admin"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Tỷ lệ phải trong khoảng 0.0 - 1.0");

        verify(configRepo, never()).save(any());
    }

    @Test
    @DisplayName("Update config throws when cycle not found")
    void testUpdateConfig_CycleNotFound() {
        SystemConfigRequest request = SystemConfigRequest.builder()
                .configKey("max_advance_rate")
                .valueStr("0.7")
                .build();

        when(cycleRepo.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> configService.updateConfig(999L, request, "admin"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Không tìm thấy Kỳ NCKH");

        verify(configRepo, never()).save(any());
    }

    @Test
    @DisplayName("Get config throws when cycle not found")
    void testGetConfig_CycleNotFound() {
        when(cycleRepo.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> configService.getConfigsByCycle(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Không tìm thấy Kỳ NCKH");
    }

    @Test
    @DisplayName("Get all configs by cycle")
    void testGetConfigsByCycle() {
        when(cycleRepo.existsById(1L)).thenReturn(true);
        when(configRepo.findByCycleId(1L)).thenReturn(List.of(maxAdvanceRateConfig));

        List<SystemConfigResponse> configs = configService.getConfigsByCycle(1L);

        assertThat(configs).hasSize(1);
        assertThat(configs.get(0).getConfigKey()).isEqualTo("max_advance_rate");
        verify(configRepo).findByCycleId(1L);
    }

    @Test
    @DisplayName("Init defaults: tao du 6 tham so F-AD-10, bo qua key da ton tai")
    void testInitDefaultsForCycle() {
        when(configRepo.existsByCycleIdAndConfigKey(eq(5L), any())).thenReturn(false);
        when(configRepo.existsByCycleIdAndConfigKey(5L, "phan_bien_de_xuat_toi_thieu")).thenReturn(true);

        configService.initDefaultsForCycle(5L, "system");

        verify(configRepo, times(SystemConfigService.DEFAULT_CONFIGS.size() - 1)).save(any(CauHinhHeThong.class));
        verify(configRepo, never()).save(argThat(c -> "phan_bien_de_xuat_toi_thieu".equals(c.getConfigKey())));
    }

    @Test
    @DisplayName("Config map: tra object phang theo admin.yaml, key thieu dung gia tri mac dinh")
    void testGetConfigMap() {
        when(cycleRepo.existsById(1L)).thenReturn(true);
        when(configRepo.findByCycleId(1L)).thenReturn(List.of(CauHinhHeThong.builder()
                .cycleId(1L).configKey("deadline_treo_draft_ngay").valueStr("60")
                .updatedBy("admin").updatedAt(java.time.LocalDateTime.of(2026, 12, 1, 9, 0)).build()));

        var map = configService.getConfigMap(1L);

        assertThat(map.get("cycleId")).isEqualTo(1L);
        assertThat(map.get("deadline_treo_draft_ngay")).isEqualTo(60);
        assertThat(map.get("phan_bien_de_xuat_toi_thieu")).isEqualTo(2);
        assertThat(map.get("updatedBy")).isEqualTo("admin");
        assertThat(map).containsKeys(SystemConfigService.DEFAULT_CONFIGS.keySet().toArray(new String[0]));
    }

    @Test
    @DisplayName("Update configs: key la bi tu choi")
    void testUpdateConfigs_UnknownKey() {
        assertThatThrownBy(() -> configService.updateConfigs(1L, java.util.Map.of("khong_ton_tai", 5), "admin"))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", "UNKNOWN_CONFIG_KEY");
        verify(configRepo, never()).save(any());
    }

    @Test
    @DisplayName("Update configs: gia tri 0 vi pham F-AD-10 GUARD-1")
    void testUpdateConfigs_ZeroRejected() {
        when(cycleRepo.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> configService.updateConfigs(1L, java.util.Map.of("deadline_treo_draft_ngay", 0), "admin"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("số nguyên dương");
        verify(configRepo, never()).save(any());
    }
}
