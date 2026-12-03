package com.rgms.modules.detai.repo;

import com.rgms.modules.detai.entity.DeTai;
import com.rgms.shared.enums.TopicState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeTaiRepository extends JpaRepository<DeTai, Long> {

    @Query(value = "SELECT nextval('de_tai_ma_so_seq')", nativeQuery = true)
    Long nextMaSoSequence();

    List<DeTai> findAllByStatus(TopicState status);

    // Thống kê theo Kỳ NCKH (F-AD-06)
    long countByKyNckh_Id(Long kyNckhId);

    long countByKyNckh_IdAndStatusIn(Long kyNckhId, Collection<TopicState> statuses);

    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Page<DeTai> findByStatus(TopicState status, Pageable pageable);

    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Page<DeTai> findByChuNhiem_Id(Long chuNhiemId, Pageable pageable);

    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Page<DeTai> findByChuNhiem_IdAndStatus(Long chuNhiemId, TopicState status, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Page<DeTai> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Optional<DeTai> findById(Long id);
    // ── Phạm vi theo vai trò (TopicAccessPolicy) ─────────────────────────────

    /** TO_PHAN_BIEN: chỉ đề tài mình là thành viên tổ phản biện. */
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    @Query(value = "SELECT d FROM DeTai d WHERE EXISTS (SELECT 1 FROM ThanhVienToPhanBien tv "
            + "WHERE tv.toPhanBien.deTai.id = d.id AND tv.nguoiDung.id = :userId)",
           countQuery = "SELECT COUNT(d) FROM DeTai d WHERE EXISTS (SELECT 1 FROM ThanhVienToPhanBien tv "
            + "WHERE tv.toPhanBien.deTai.id = d.id AND tv.nguoiDung.id = :userId)")
    Page<DeTai> findAssignedToReviewer(@Param("userId") Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    @Query(value = "SELECT d FROM DeTai d WHERE d.status = :status AND EXISTS (SELECT 1 FROM ThanhVienToPhanBien tv "
            + "WHERE tv.toPhanBien.deTai.id = d.id AND tv.nguoiDung.id = :userId)",
           countQuery = "SELECT COUNT(d) FROM DeTai d WHERE d.status = :status AND EXISTS (SELECT 1 FROM ThanhVienToPhanBien tv "
            + "WHERE tv.toPhanBien.deTai.id = d.id AND tv.nguoiDung.id = :userId)")
    Page<DeTai> findAssignedToReviewerAndStatus(@Param("userId") Long userId,
                                                @Param("status") TopicState status, Pageable pageable);

    /** KE_TOAN: chỉ đề tài đã ký hợp đồng (có hoạt động tài chính). */
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    @Query(value = "SELECT d FROM DeTai d WHERE EXISTS (SELECT 1 FROM HopDong h "
            + "WHERE h.deTaiId = d.id AND h.trangThaiHopDong = 'DA_KY')",
           countQuery = "SELECT COUNT(d) FROM DeTai d WHERE EXISTS (SELECT 1 FROM HopDong h "
            + "WHERE h.deTaiId = d.id AND h.trangThaiHopDong = 'DA_KY')")
    Page<DeTai> findWithSignedContract(Pageable pageable);

    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    @Query(value = "SELECT d FROM DeTai d WHERE d.status = :status AND EXISTS (SELECT 1 FROM HopDong h "
            + "WHERE h.deTaiId = d.id AND h.trangThaiHopDong = 'DA_KY')",
           countQuery = "SELECT COUNT(d) FROM DeTai d WHERE d.status = :status AND EXISTS (SELECT 1 FROM HopDong h "
            + "WHERE h.deTaiId = d.id AND h.trangThaiHopDong = 'DA_KY')")
    Page<DeTai> findWithSignedContractAndStatus(@Param("status") TopicState status, Pageable pageable);
}
