package com.rgms.modules.detai.fsm.guards;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.repo.ToPhanBienRepository;
import com.rgms.shared.fsm.TransitionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Guard cho event PNCKH_LAP_TO_PB.
 *
 * Kiểm tra điều kiện trước khi P.NCKH lập tổ phản biện:
 *   1. Tổ phản biện phải có ít nhất 1 thành viên đã được thêm vào.
 *
 * Tham chiếu: gd-1-4-phan-bien.md GUARD-4
 */
@Component
@RequiredArgsConstructor
public class ToPhanBienHopLeGuard implements TransitionGuard {

    private final ToPhanBienRepository toPhanBienRepository;

    @Override
    public void check(Long deTaiId, Long actorId) {
        long soThanhVien = toPhanBienRepository.countThanhVienByDeTaiId(deTaiId);
        if (soThanhVien < 1) {
            throw new BusinessException("GUARD_THIEU_THANH_VIEN_PB",
                    "Tổ phản biện cần ít nhất 1 thành viên. Hiện có: " + soThanhVien + ".");
        }
    }
}
