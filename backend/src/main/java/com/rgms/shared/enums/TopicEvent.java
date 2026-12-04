package com.rgms.shared.enums;

/**
 * Sự kiện kích hoạt chuyển trạng thái đề tài — Luồng 1 + ngoại lệ
 * (docs/reality/analysis/state-machine.md §3, docs/specs/luong-1/ngoai-le.md).
 *
 * Mỗi sự kiện mang mã hành động AuditLog và mức độ theo đặc tả từng giai đoạn
 * (vd gd-1-2: GUI_HO_SO / INFO). Sự kiện có hai kết quả tuỳ tạm ứng (rút, huỷ) có thêm
 * mã cho nhánh "đã giải ngân tạm ứng".
 */
public enum TopicEvent {

    // ── Hồ sơ & sơ thẩm ─────────────────────────────────────────────────────
    /** T02: DRAFT → CHO_PNCKH_XEM_XET */
    GV_GUI_HO_SO("GUI_HO_SO", "INFO"),
    /** T03: CHO_PNCKH_XEM_XET → DANG_XEM_XET_BOI_PNCKH */
    PNCKH_TIEP_NHAN("TIEP_NHAN_HO_SO", "INFO"),
    /** T04: DANG_XEM_XET_BOI_PNCKH → CHO_BO_SUNG_HO_SO */
    PNCKH_YEU_CAU_BO_SUNG("YEU_CAU_BO_SUNG", "INFO"),
    /** T05: CHO_BO_SUNG_HO_SO → DANG_XEM_XET_BOI_PNCKH */
    GV_NOP_BO_SUNG("NOP_BO_SUNG", "INFO"),
    /** E03: DANG_XEM_XET_BOI_PNCKH → BI_TU_CHOI (meta = lý do) */
    PNCKH_TU_CHOI_HO_SO("TU_CHOI_HO_SO", "WARNING"),

    // ── Phản biện ────────────────────────────────────────────────────────────
    /** T06: DANG_XEM_XET_BOI_PNCKH → DANG_PHAN_BIEN */
    PNCKH_LAP_TO_PB("LAP_TO_PHAN_BIEN", "INFO"),
    /** T09: DANG_PHAN_BIEN → DANG_LAP_HOP_DONG */
    PNCKH_ACCEPT_PB("CHAP_THUAN_PHAN_BIEN", "INFO"),
    /** T07: DANG_PHAN_BIEN → CHO_CHINH_SUA_THUYET_MINH */
    PNCKH_YEU_CAU_SUA_TM("YEU_CAU_SUA_THUYET_MINH", "INFO"),
    /** E04: DANG_PHAN_BIEN → BI_TU_CHOI (meta = lý do) */
    PNCKH_TU_CHOI_SAU_PB("TU_CHOI_SAU_PHAN_BIEN", "WARNING"),
    /** T08: CHO_CHINH_SUA_THUYET_MINH → DANG_PHAN_BIEN */
    GV_NOP_SUA_TM("NOP_LAI_THUYET_MINH", "INFO"),

    // ── Hợp đồng & thực hiện ─────────────────────────────────────────────────
    /** T10: DANG_LAP_HOP_DONG → DANG_THUC_HIEN */
    HAI_BEN_KY_HD("KY_HOP_DONG", "INFO"),
    /** T11: DANG_THUC_HIEN → CHO_NGHIEM_THU */
    PNCKH_XAC_NHAN_DU_DK_NT("XAC_NHAN_DU_DIEU_KIEN_NT", "INFO"),

    // ── Ngoại lệ ─────────────────────────────────────────────────────────────
    /** E01/E02/E05/E06 (SYS-01): hệ thống tự treo khi quá hạn không phản hồi → BI_TREO */
    HE_THONG_TREO("AUTO_TREO", "WARNING"),
    /** E02/E05/E06: Phòng NCKH treo thủ công khi GV không phản hồi → BI_TREO (meta = lý do) */
    PNCKH_TREO("NCKH_TREO_DE_TAI", "WARNING"),
    /** E09/E10 + §5.6: NCKH xác nhận yêu cầu rút của GV → DA_RUT, hoặc CHO_HOAN_TRA_TAM_UNG (nguon RUT) nếu đã tạm ứng */
    NCKH_XAC_NHAN_RUT("XAC_NHAN_RUT", "WARNING", "XAC_NHAN_RUT_CO_TAM_UNG"),
    /** E07/E08: NCKH huỷ đề tài đang thực hiện → DA_HUY, hoặc CHO_HOAN_TRA_TAM_UNG (nguon HUY) nếu đã tạm ứng */
    PNCKH_HUY_DE_TAI("HUY_DE_TAI", "CRITICAL", "HUY_DE_TAI_CO_TAM_UNG"),
    /** E18: Admin thu hồi do vi phạm học thuật — từ bất kỳ trạng thái nào → BI_THU_HOI */
    ADMIN_THU_HOI("THU_HOI_VI_PHAM", "CRITICAL");

    private final String auditAction;
    private final String severity;
    private final String auditActionWithAdvance;

    TopicEvent(String auditAction, String severity) {
        this(auditAction, severity, auditAction);
    }

    TopicEvent(String auditAction, String severity, String auditActionWithAdvance) {
        this.auditAction = auditAction;
        this.severity = severity;
        this.auditActionWithAdvance = auditActionWithAdvance;
    }

    /** Mã hành động AuditLog theo đặc tả. */
    public String auditAction() {
        return auditAction;
    }

    /** Mã hành động khi nhánh "đã giải ngân tạm ứng" (→ CHO_HOAN_TRA_TAM_UNG). */
    public String auditActionWithAdvance() {
        return auditActionWithAdvance;
    }

    /** INFO | WARNING | CRITICAL (CHECK chk_audit_log_severity — V025). */
    public String severity() {
        return severity;
    }
}
