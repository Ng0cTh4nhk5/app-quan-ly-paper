package com.rgms.modules.admin.service;

import com.rgms.modules.admin.dto.AdminDashboardStatsResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.KyNckhRepository;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminDashboardService — getStats")
class AdminDashboardServiceTest {

    @Mock ResearchProgramRepository programRepo;
    @Mock BieuMauTemplateRepository templateRepo;
    @Mock KyNckhRepository cycleRepo;

    @InjectMocks AdminDashboardService service;

    @Test
    @DisplayName("Tong hop so lieu tu cac repository")
    void aggregatesCounts() {
        when(programRepo.count()).thenReturn(3L);
        when(programRepo.countByStatus(ResearchProgramStatus.ACTIVE)).thenReturn(2L);
        when(templateRepo.countDistinctMaBieuMau()).thenReturn(5L);
        when(cycleRepo.countByTrangThai(CycleStatus.DANG_MO)).thenReturn(1L);

        AdminDashboardStatsResponse stats = service.getStats();

        assertThat(stats.getTotalPrograms()).isEqualTo(3);
        assertThat(stats.getActivePrograms()).isEqualTo(2);
        assertThat(stats.getTotalTemplates()).isEqualTo(5);
        assertThat(stats.getActiveCycles()).isEqualTo(1);
    }
}
