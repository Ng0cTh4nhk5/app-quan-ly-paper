package com.rgms.modules.admin.service;

import com.rgms.modules.admin.dto.AdminDashboardStatsResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.KyNckhRepository;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service: AdminDashboardService
 * Spec Ref: admin.yaml GET /admin/dashboard/stats
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final ResearchProgramRepository programRepo;
    private final BieuMauTemplateRepository templateRepo;
    private final KyNckhRepository cycleRepo;

    public AdminDashboardStatsResponse getStats() {
        return AdminDashboardStatsResponse.builder()
            .totalPrograms(Math.toIntExact(programRepo.count()))
            .activePrograms(Math.toIntExact(programRepo.countByStatus(ResearchProgramStatus.ACTIVE)))
            .totalTemplates(Math.toIntExact(templateRepo.countDistinctMaBieuMau()))
            .activeCycles(Math.toIntExact(cycleRepo.countByTrangThai(CycleStatus.DANG_MO)))
            .build();
    }
}
