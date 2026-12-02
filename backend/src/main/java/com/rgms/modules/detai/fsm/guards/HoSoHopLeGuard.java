package com.rgms.modules.detai.fsm.guards;

import com.rgms.exception.BusinessException;
import com.rgms.modules.admin.entity.DocumentStage;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.PhanBienDeXuatRepository;
import com.rgms.modules.detai.service.HoSoRequirementService;
import com.rgms.modules.detai.service.HoSoRequirementService.Requirement;
import com.rgms.modules.detai.service.HoSoRequirementService.ResolvedRequirements;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.fsm.TransitionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Guard cho event GV_GUI_HO_SO — kiểm tra hồ sơ hợp lệ trước khi GV gửi đến P.NCKH.
 *
 * Bốn điều kiện (gd-1-2-gui-ho-so.md GUARD-1..4, F-AD-03 BR-01/BR-02):
 *   [1] Đề tài phải ở trạng thái DRAFT.
 *   [2] Người gửi phải là chủ nhiệm đề tài (IDOR protection — F-GV-04 GUARD-1).
 *   [3] Đủ mọi tài liệu bắt buộc giai đoạn DANG_KY theo Quy định hồ sơ của chương trình
 *       (khớp tai_lieu.loai_file với mã biểu mẫu). Đã có snapshot → dùng snapshot (BR-02).
 *       Đề tài chưa gắn chương trình / chương trình chưa cấu hình → bắt buộc THUYET_MINH.
 *   [4] Số phản biện đề xuất ≥ {@code phan_bien_de_xuat_toi_thieu} của Kỳ NCKH (mặc định 2).
 */
@Component
@RequiredArgsConstructor
public class HoSoHopLeGuard implements TransitionGuard {

    private final DeTaiRepository deTaiRepository;
    private final PhanBienDeXuatRepository phanBienDeXuatRepository;
    private final HoSoRequirementService hoSoRequirementService;

    @Override
    public void check(Long deTaiId, Long actorId) {

        var deTai = deTaiRepository.findById(deTaiId)
                .orElseThrow(() -> new BusinessException("GUARD_NOT_FOUND",
                        "Không tìm thấy đề tài."));

        // [1] Đề tài phải ở DRAFT
        if (deTai.getStatus() != TopicState.DRAFT) {
            throw new BusinessException("GUARD_WRONG_STATUS",
                    "Chỉ được gửi hồ sơ khi đề tài đang ở trạng thái DRAFT. " +
                    "Trạng thái hiện tại: " + deTai.getStatus());
        }

        // [2] Người gửi phải là chủ nhiệm (IDOR)
        if (!deTai.getChuNhiem().getId().equals(actorId)) {
            throw BusinessException.forbidden("GUARD_IDOR",
                    "Bạn không có quyền gửi hồ sơ cho đề tài này. " +
                    "Chỉ chủ nhiệm đề tài mới được thực hiện.");
        }

        // [3] Đủ tài liệu bắt buộc giai đoạn DANG_KY (BR-01, BR-02)
        ResolvedRequirements quyDinh = hoSoRequirementService.resolve(deTai, DocumentStage.DANG_KY);
        Map<String, Long> daNop = hoSoRequirementService.demTaiLieuTheoLoai(deTaiId);
        List<Requirement> thieu = hoSoRequirementService.thieuBatBuoc(quyDinh, daNop);
        if (!thieu.isEmpty()) {
            if (HoSoRequirementService.NGUON_MAC_DINH.equals(quyDinh.nguon())) {
                // Giữ mã lỗi cũ cho đề tài không có quy định động
                throw new BusinessException("GUARD_THIEU_THUYET_MINH",
                        "Hồ sơ chưa có file thuyết minh. Vui lòng upload thuyết minh trước khi gửi.");
            }
            String ds = thieu.stream()
                    .map(r -> r.tenBieuMau() + " (" + r.maBieuMau() + ")")
                    .collect(Collectors.joining(", "));
            throw new BusinessException("GUARD_THIEU_TAI_LIEU",
                    "Hồ sơ còn thiếu tài liệu bắt buộc: " + ds + ".");
        }

        // [4] Đủ số phản biện đề xuất theo cấu hình Kỳ NCKH
        int toiThieu = hoSoRequirementService.minPhanBienDeXuat(deTai);
        long soPhanBienDeXuat = phanBienDeXuatRepository.countByDeTaiId(deTaiId);
        if (soPhanBienDeXuat < toiThieu) {
            throw new BusinessException("GUARD_THIEU_PHAN_BIEN",
                    "Cần tối thiểu " + toiThieu + " chuyên gia trong danh sách người phản biện đề xuất. " +
                    "Hiện có: " + soPhanBienDeXuat + ".");
        }
    }
}
