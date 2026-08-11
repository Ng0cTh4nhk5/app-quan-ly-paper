package com.rgms.modules.admin.entity;

/**
 * Enum: DocumentStage (Giai đoạn hồ sơ)
 * Spec Ref: admin.yaml
 */
public enum DocumentStage {
    DANG_KY,        // Đăng ký (registration)
    NGHIEM_THU,     // Nghiệm thu (acceptance)
    QUYET_TOAN      // Quyết toán (settlement)
}
