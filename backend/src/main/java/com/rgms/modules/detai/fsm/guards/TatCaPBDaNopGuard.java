package com.rgms.modules.detai.fsm.guards;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.repo.ToPhanBienRepository;
import com.rgms.shared.fsm.TransitionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Guard cho event PNCKH_ACCEPT_PB (P.NCKH chấp nhận kết quả phản biện).
 *
 * Điều kiện (gd-1-5 GUARD-3, review-council.yaml "hết hạn hoặc đã đủ phiếu"):
 * tất cả thành viên tổ phản biện đã nộp kết quả, HOẶC đã quá hạn nộp phản biện
 * (để một phản biện không nộp không làm đề tài kẹt mãi ở Dang_Phan_Bien).
 *
 * FIX (edge case): nếu tổ phản biện chưa có ai (tongSo = 0),
 * guard phải báo lỗi thay vì pass (0 < 0 = false là sai về nghiệp vụ).
 *
 * Tham chiếu: er-diagram.md BR-07, state-machine.md T09.
 */
@Component
@RequiredArgsConstructor
public class TatCaPBDaNopGuard implements TransitionGuard {

    private final ToPhanBienRepository toPhanBienRepository;

    @Override
    public void check(Long deTaiId, Long actorId) {
        long tongSo   = toPhanBienRepository.countThanhVienByDeTaiId(deTaiId);
        long soChuaNop = toPhanBienRepository.countPhanBienChuaNopByDeTaiId(deTaiId);

        // Edge case: tổ phản biện rỗng → không được phép xét duyệt
        if (tongSo == 0) {
            throw new BusinessException("GUARD_CHUA_CO_TO_PB",
                    "Chưa có tổ phản biện nào được lập. Không thể xét duyệt kết quả phản biện.");
        }

        // Guard chính: còn thành viên chưa nộp và vẫn còn trong hạn
        if (soChuaNop > 0 && !daQuaHanNop(deTaiId)) {
            throw new BusinessException("GUARD_PB_CHUA_NOP",
                    "Còn " + soChuaNop + " thành viên trong tổ phản biện chưa nộp kết quả. " +
                    "Vui lòng đợi đủ kết quả hoặc hết hạn nộp phản biện trước khi xét duyệt.");
        }
    }

    /** Cùng điều kiện với {@link #check} nhưng không ném lỗi — dùng cho can-actions (ẩn nút khi chưa xét duyệt được). */
    public boolean duDieuKien(Long deTaiId) {
        if (toPhanBienRepository.countThanhVienByDeTaiId(deTaiId) == 0) return false;
        return toPhanBienRepository.countPhanBienChuaNopByDeTaiId(deTaiId) == 0 || daQuaHanNop(deTaiId);
    }

    private boolean daQuaHanNop(Long deTaiId) {
        return toPhanBienRepository.findByDeTaiId(deTaiId)
                .map(tpb -> tpb.getDeadlineNop() != null && LocalDate.now().isAfter(tpb.getDeadlineNop()))
                .orElse(false);
    }
}
