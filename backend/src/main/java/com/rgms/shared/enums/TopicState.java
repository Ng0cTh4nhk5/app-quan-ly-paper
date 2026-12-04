package com.rgms.shared.enums;

import java.util.EnumSet;

/**
 * Trạng thái vòng đời đề tài NCKH dùng trong FSM (Luồng 1–3).
 * Khớp CHECK chk_de_tai_trang_thai (V003). Transition Luồng 2/3 chưa triển khai (xem FsmService).
 * Khớp 100% với state-machine.md và sop-member-a.md.
 *
 * Quy tắc bất biến:
 *   - Mọi thay đổi trangThai phải đi qua FsmService.transition() — không bypass.
 *   - Terminal states (T1–T7 trong state-machine.md) không có outgoing transition.
 */
public enum TopicState {

    // ── Khởi tạo ─────────────────────────────────────────────────────────────
    DRAFT,

    // ── Hồ sơ & Sơ thẩm ─────────────────────────────────────────────────────
    CHO_PNCKH_XEM_XET,
    DANG_XEM_XET_BOI_PNCKH,
    CHO_BO_SUNG_HO_SO,

    // ── Phản biện ────────────────────────────────────────────────────────────
    DANG_PHAN_BIEN,
    CHO_CHINH_SUA_THUYET_MINH,

    // ── Hợp đồng & Thực hiện ─────────────────────────────────────────────────
    DANG_LAP_HOP_DONG,
    DANG_THUC_HIEN,

    // ── Luồng 2 — Nghiệm thu ─────────────────────────────────────────────────
    /** GV đã nộp báo cáo, P.NCKH xác nhận đủ điều kiện nghiệm thu (S8) */
    CHO_NGHIEM_THU,
    /** GV sửa báo cáo sau phiên nghiệm thu; Chủ tịch + Phản biện duyệt lại (S9) */
    CHO_CHINH_SUA_SAU_NGHIEM_THU,

    // ── Luồng 3 — Quyết toán ─────────────────────────────────────────────────
    /** Đã nghiệm thu đạt, chờ chủ nhiệm nộp minh chứng quyết toán (S10) */
    CHO_QUYET_TOAN,
    /** Kế toán đang xử lý quyết toán (S11) */
    DANG_QUYET_TOAN,
    /** Chờ hoàn trả / thu hồi tạm ứng; rẽ nhánh theo de_tai.nguon_cho_hoan_tra (S12) */
    CHO_HOAN_TRA_TAM_UNG,

    // ── Terminal ─────────────────────────────────────────────────────────────
    /** Kết thúc thành công (T1) */
    HOAN_TAT,
    BI_TREO,
    BI_TU_CHOI,
    DA_RUT,
    DA_HUY,
    /** Hội đồng không nghiệm thu (T4) */
    KHONG_NGHIEM_THU,
    /** Vi phạm học thuật — Admin đóng thủ công từ bất kỳ trạng thái nào (T7, E23) */
    BI_THU_HOI;

    /**
     * EnumSet chứa tất cả terminal states — lookup O(1) thay vì O(n) với chuỗi ||.
     * Dùng EnumSet thay vì Set.of() vì EnumSet tối ưu hóa nội bộ bằng bit vector.
     */
    private static final EnumSet<TopicState> TERMINAL_STATES =
            EnumSet.of(HOAN_TAT, BI_TREO, BI_TU_CHOI, DA_RUT, DA_HUY, KHONG_NGHIEM_THU, BI_THU_HOI);

    /**
     * Terminal state = không có outgoing transition nào.
     * FsmService dùng để kiểm tra trước khi cho phép bất kỳ transition nào.
     *
     * @return true nếu state là terminal (T1–T7)
     */
    /** Bản sao tập trạng thái kết thúc — dùng cho truy vấn thống kê. */
    public static EnumSet<TopicState> terminalStates() {
        return EnumSet.copyOf(TERMINAL_STATES);
    }

    public boolean isTerminal() {
        return TERMINAL_STATES.contains(this);
    }
}
