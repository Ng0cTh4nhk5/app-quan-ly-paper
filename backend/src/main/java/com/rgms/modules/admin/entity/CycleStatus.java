package com.rgms.modules.admin.entity;

/**
 * Enum: CycleStatus (Trạng thái Kỳ NCKH)
 * Spec Ref: admin.yaml
 *
 * Lifecycle: CHUAN_BI -> DANG_MO -> DA_DONG -> DA_KET_THUC
 */
public enum CycleStatus {
    CHUAN_BI,       // Chuẩn bị (created but not opened yet)
    DANG_MO,        // Đang mở (lecturers can register topics)
    DA_DONG,        // Đã đóng (no new registrations)
    DA_KET_THUC     // Đã kết thúc (completely finished)
}
