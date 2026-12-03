package com.rgms.modules.detai.security;

import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.entity.ThanhVienToPhanBien;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.detai.repo.ThanhVienToPhanBienRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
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

    /**
     * Danh sách đề tài trong phạm vi vai trò, lọc tuỳ chọn theo một hoặc nhiều trạng thái và cờ đã nộp báo cáo.
     * Mặc định sắp xếp cập nhật gần nhất trước (nếu caller không truyền sort).
     */
    public Page<DeTai> listVisible(CustomUserDetails user, java.util.Set<TopicState> statuses, Boolean baoCaoDaNop,
                                   Pageable pg) {
        Specification<DeTai> scope = scopeOf(user);
        if (scope == null) return Page.empty(pg);
        Specification<DeTai> spec = scope;
        if (statuses != null && !statuses.isEmpty()) {
            spec = spec.and((root, q, cb) -> root.get("status").in(statuses));
        }
        if (baoCaoDaNop != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("baoCaoDaNop"), baoCaoDaNop));
        }
        Pageable sorted = pg.getSort().isSorted() ? pg
                : PageRequest.of(pg.getPageNumber(), pg.getPageSize(), Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        return deTaiRepository.findAll(spec, sorted);
    }

    /** Điều kiện phạm vi theo vai trò; null = vai trò không được xem đề tài nào. */
    private static Specification<DeTai> scopeOf(CustomUserDetails user) {
        String role = user == null ? null : user.getRole();
        if (role == null) return null;
        return switch (role) {
            case Roles.GIANG_VIEN -> (root, q, cb) -> cb.equal(root.get("chuNhiem").get("id"), user.getId());
            case Roles.NCKH, Roles.ADMIN, Roles.LANH_DAO -> (root, q, cb) -> cb.conjunction();
            case Roles.TO_PHAN_BIEN -> (root, q, cb) -> {
                Subquery<Long> sq = q.subquery(Long.class);
                Root<ThanhVienToPhanBien> tv = sq.from(ThanhVienToPhanBien.class);
                sq.select(tv.get("id")).where(
                        cb.equal(tv.get("toPhanBien").get("deTai").get("id"), root.get("id")),
                        cb.equal(tv.get("nguoiDung").get("id"), user.getId()));
                return cb.exists(sq);
            };
            case Roles.KE_TOAN -> (root, q, cb) -> {
                Subquery<Long> sq = q.subquery(Long.class);
                Root<HopDong> h = sq.from(HopDong.class);
                sq.select(h.get("id")).where(
                        cb.equal(h.get("deTaiId"), root.get("id")),
                        cb.equal(h.get("trangThaiHopDong"), HD_DA_KY));
                return cb.exists(sq);
            };
            default -> null;
        };
    }
}
