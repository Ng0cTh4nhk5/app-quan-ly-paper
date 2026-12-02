package com.rgms.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO: NckhCycleStatsResponse
 * Spec Ref: F-AD-06, admin.yaml GET /admin/nckh-cycles/{cycleId}/stats
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NckhCycleStatsResponse {

    /** Tổng số đề tài thuộc kỳ. */
    private Integer tongDeTai;

    /** Đề tài chưa ở trạng thái kết thúc. */
    private Integer dangXuLy;

    /** Đề tài kết thúc thành công (HOAN_TAT). */
    private Integer hoanTat;

    /** Đề tài kết thúc không thành công (BI_TREO, BI_TU_CHOI, DA_RUT, DA_HUY, ...). */
    private Integer biHuy;
}
