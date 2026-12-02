package com.rgms.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: AdminDashboardStatsResponse
 * Spec Ref: admin.yaml GET /admin/dashboard/stats
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardStatsResponse {

    private Integer totalPrograms;
    private Integer activePrograms;
    private Integer totalTemplates;
    private Integer activeCycles;
}
