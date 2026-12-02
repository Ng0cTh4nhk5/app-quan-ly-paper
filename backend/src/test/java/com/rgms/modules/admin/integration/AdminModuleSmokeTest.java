package com.rgms.modules.admin.integration;

import com.rgms.modules.admin.dto.CreateNckhCycleRequest;
import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.NckhCycleResponse;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.dto.SystemConfigResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.ResearchProgramLevel;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.service.KyNckhService;
import com.rgms.modules.admin.service.ResearchProgramService;
import com.rgms.modules.admin.service.SystemConfigService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sprint N+2 Integration Smoke Test
 * Verifies the complete admin module workflow from the plan:
 * 1. Seed data loaded
 * 2. Create program → create cycle → open cycle
 * 3. Verify cannot open 2nd cycle
 * 4. SystemConfig reads correctly per-cycle
 */
@SpringBootTest
@Testcontainers
@Transactional
@DisplayName("Admin Module — Integration Smoke Test")
class AdminModuleSmokeTest {

    // Dùng PostgreSQL thật (Testcontainers) giống ResearchTopicIntegrationTest — Flyway chạy đủ V001..V0xx
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rgms_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired ResearchProgramService programService;
    @Autowired KyNckhService cycleService;
    @Autowired SystemConfigService configService;

    @Test
    @DisplayName("Smoke Test: Complete admin workflow from seed to open cycle")
    void smokeTest_CompleteAdminWorkflow() {
        // 1. Verify seed data loaded — research programs exist
        List<ResearchProgramResponse> programs = programService.listPrograms(null);
        assertThat(programs).isNotEmpty();

        // 2. Create new research program
        CreateResearchProgramRequest programReq = CreateResearchProgramRequest.builder()
                .maChuongTrinh("SMOKE_TEST_2026")
                .tenChuongTrinh("Chương trình Smoke Test 2026")
                .capQuanLy(ResearchProgramLevel.CO_SO)
                .build();

        ResearchProgramResponse program = programService.createProgram(programReq);
        assertThat(program).isNotNull();
        assertThat(program.getMaChuongTrinh()).isEqualTo("SMOKE_TEST_2026");
        assertThat(program.getStatus()).isEqualTo(ResearchProgramStatus.ACTIVE);

        // 3. Create NCKH cycle
        CreateNckhCycleRequest cycleReq = CreateNckhCycleRequest.builder()
                .tenKy("Kỳ Smoke Test 2026-2027")
                .namHoc(2026)
                .ngayBatDauNhanDangKy(LocalDate.of(2026, 9, 1))
                .ngayKetThucNhanDangKy(LocalDate.of(2027, 8, 31))
                .tongKinhPhiDot(new BigDecimal("5000000000"))
                .moTa("Kỳ NCKH test")
                .build();

        NckhCycleResponse cycle = cycleService.createCycle(cycleReq);
        assertThat(cycle).isNotNull();
        assertThat(cycle.getTenKy()).isEqualTo("Kỳ Smoke Test 2026-2027");
        assertThat(cycle.getTrangThai()).isEqualTo(CycleStatus.CHUAN_BI);

        // 4. Open the cycle
        NckhCycleResponse openedCycle = cycleService.openCycle(cycle.getId());
        assertThat(openedCycle.getTrangThai()).isEqualTo(CycleStatus.DANG_MO);

        // 5. Verify cannot open 2nd cycle (conflict guard)
        CreateNckhCycleRequest cycle2Req = CreateNckhCycleRequest.builder()
                .tenKy("Kỳ 2027-2028")
                .namHoc(2027)
                .ngayBatDauNhanDangKy(LocalDate.of(2027, 9, 1))
                .ngayKetThucNhanDangKy(LocalDate.of(2028, 8, 31))
                .tongKinhPhiDot(new BigDecimal("6000000000"))
                .build();

        NckhCycleResponse cycle2 = cycleService.createCycle(cycle2Req);
        assertThatThrownBy(() -> cycleService.openCycle(cycle2.getId()))
                .hasMessageContaining("Đang có kỳ NCKH khác đang mở");

        // 6. SystemConfig reads correctly per-cycle
        List<SystemConfigResponse> configs = configService.getConfigsByCycle(cycle.getId());
        assertThat(configs).isNotEmpty();

        // Verify default values are returned
        String maxAdvanceRate = configService.getConfigValue(cycle.getId(), "max_advance_rate", "70");
        assertThat(maxAdvanceRate).isEqualTo("70");

        Integer maxExtensionDays = configService.getConfigInt(cycle.getId(), "max_extension_days", 90);
        assertThat(maxExtensionDays).isEqualTo(90);

        Integer councilMinMembers = configService.getConfigInt(cycle.getId(), "council_min_members", 3);
        assertThat(councilMinMembers).isEqualTo(3);
    }
}
