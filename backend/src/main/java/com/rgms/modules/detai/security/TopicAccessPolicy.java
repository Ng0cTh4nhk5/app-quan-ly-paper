package com.rgms.modules.detai.security;

import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.detai.repo.ThanhVienToPhanBienRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Một chỗ duy nhất quyết định "ai được xem / thao tác đề tài nào"
 * (docs/reality/analysis/use-case-permission.md — ma trận nhóm A–F).
 *
 * <ul>
 *   <li>GIANG_VIEN: chỉ đề tài mình là chủ nhiệm.</li>
 *   <li>NCKH, ADMIN, LANH_DAO: xem mọi đề tài (LANH_DAO chỉ đọc — quyền ghi do @PreAuthorize).</li>
 *   <li>TO_PHAN_BIEN: chỉ đề tài mình được phân công phản biện.</li>
 *   <li>KE_TOAN: chỉ đề tài đã ký hợp đồng (có hoạt động tài chính).</li>
 *   <li>HOI_DONG: đề tài được phân công nghiệm thu — chưa có ở Stage 0 (Luồng 2) nên không thấy gì.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TopicAccessPolicy {

    private static final String HD_DA_KY = "DA_KY";

    private final DeTaiRepository deTaiRepository;
    private final HopDongRepository hopDongRepository;
    private final ThanhVienToPhanBienRepository thanhVienRepository;

    public boolean isOwner(DeTai topic, CustomUserDetails user) {
        return user != null && topic.getChuNhiem() != null
                && topic.getChuNhiem().getId().equals(user.getId());
    }

    public boolean canView(DeTai topic, CustomUserDetails user) {
        if (user == null || user.getRole() == null) return false;
        return switch (user.getRole()) {
            case Roles.GIANG_VIEN -> isOwner(topic, user);
            case Roles.NCKH, Roles.ADMIN, Roles.LANH_DAO -> true;
            case Roles.TO_PHAN_BIEN -> thanhVienRepository
                    .existsByToPhanBien_DeTaiIdAndNguoiDung_Id(topic.getId(), user.getId());
            case Roles.KE_TOAN -> hopDongRepository
                    .existsByDeTaiIdAndTrangThaiHopDong(topic.getId(), HD_DA_KY);
            default -> false;
        };
    }

    public void requireView(DeTai topic, CustomUserDetails user) {
        if (!canView(topic, user)) {
            throw new AccessDeniedException("Bạn không có quyền xem đề tài này.");
        }
    }

    public void requireOwner(DeTai topic, CustomUserDetails user) {
        if (!isOwner(topic, user)) {
            throw new AccessDeniedException("Bạn không phải chủ nhiệm đề tài này.");
        }
    }

    /** Danh sách đề tài trong phạm vi vai trò, có thể lọc theo trạng thái. */
    public Page<DeTai> listVisible(CustomUserDetails user, TopicState status, Pageable pg) {
        String role = user == null ? null : user.getRole();
        if (role == null) return Page.empty(pg);
        return switch (role) {
            case Roles.GIANG_VIEN -> status == null
                    ? deTaiRepository.findByChuNhiem_Id(user.getId(), pg)
                    : deTaiRepository.findByChuNhiem_IdAndStatus(user.getId(), status, pg);
            case Roles.NCKH, Roles.ADMIN, Roles.LANH_DAO -> status == null
                    ? deTaiRepository.findAll(pg)
                    : deTaiRepository.findByStatus(status, pg);
            case Roles.TO_PHAN_BIEN -> status == null
                    ? deTaiRepository.findAssignedToReviewer(user.getId(), pg)
                    : deTaiRepository.findAssignedToReviewerAndStatus(user.getId(), status, pg);
            case Roles.KE_TOAN -> status == null
                    ? deTaiRepository.findWithSignedContract(pg)
                    : deTaiRepository.findWithSignedContractAndStatus(status, pg);
            default -> Page.empty(pg);
        };
    }
}
