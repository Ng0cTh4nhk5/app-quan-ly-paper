package com.rgms.shared.enums;

import java.util.EnumSet;

/**
 * Trạng thái vòng đời đề tài NCKH dùng trong FSM (Phase 1 — Luồng 1).
 * Khớp 100% với state-machine.md và sop-member-a.md.
 *
 * Quy tắc bất biến:
 *   - Mọi thay đổi trangThai phải đi qua FsmService.transition() — không bypass.
 *   - Terminal states (BI_TREO, BI_TU_CHOI, DA_RUT, DA_HUY) không có outgoing transition.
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

    // ── Nghiệm thu & Quyết toán ──────────────────────────────────────────────
    CHO_NGHIEM_THU,
    CHO_CHINH_SUA_SAU_NGHIEM_THU,
    CHO_QUYET_TOAN,
    DANG_QUYET_TOAN,
    CHO_HOAN_TRA_TAM_UNG,

    // ── Terminal — Ngoại lệ ──────────────────────────────────────────────────
    HOAN_TAT,
    BI_TREO,
    BI_TU_CHOI,
    DA_RUT,
    DA_HUY,
    KHONG_NGHIEM_THU,
    BI_THU_HOI;

    /**
     * EnumSet chứa tất cả terminal states — lookup O(1) thay vì O(n) với chuỗi ||.
     * Dùng EnumSet thay vì Set.of() vì EnumSet tối ưu hóa nội bộ bằng bit vector.
     */
    private static final EnumSet<TopicState> TERMINAL_STATES =
            EnumSet.of(HOAN_TAT, BI_TREO, BI_TU_CHOI, DA_RUT, DA_HUY,
                    KHONG_NGHIEM_THU, BI_THU_HOI);

    /**
     * Terminal state = không có outgoing transition nào.
     * FsmService dùng để kiểm tra trước khi cho phép bất kỳ transition nào.
     *
     * @return true nếu state là terminal (BI_TREO, BI_TU_CHOI, DA_RUT, DA_HUY)
     */
    public boolean isTerminal() {
        return TERMINAL_STATES.contains(this);
    }
}
