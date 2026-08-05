package com.rgms.modules.tamung.entity;

/**
 * Trạng thái đề nghị tạm ứng kinh phí.
 * - CHO_DUYET:   Mới tạo, chờ Kế toán duyệt. Tại 1 thời điểm chỉ có 1 per topic.
 * - DA_GIAI_NGAN: Kế toán đã duyệt, tiền đã được giải ngân.
 * - BI_TU_CHOI:  Kế toán từ chối, bắt buộc có feedback.
 */
public enum AdvanceStatus {
    CHO_DUYET,
    DA_GIAI_NGAN,
    BI_TU_CHOI
}
