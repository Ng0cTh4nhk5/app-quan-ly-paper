package com.rgms.modules.detai.repo;

import com.rgms.modules.detai.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    // AuditLog.deTai là ManyToOne entity, Spring Data sẽ tự join deTai.id
    // AuditLog.thoiGian (không phải createdAt)
    List<AuditLog> findByDeTai_IdOrderByThoiGianAsc(Long deTaiId);

    /**
     * Thời điểm gần nhất đề tài chuyển VÀO trạng thái này (mốc tính hạn — SYS-01).
     * Bỏ qua bản ghi không đổi trạng thái (trước = sau, vd NOP_BO_SUNG chưa chuyển, TAO_TAM_UNG).
     */
    @Query("""
            SELECT MAX(a.thoiGian) FROM AuditLog a
            WHERE a.deTai.id = :deTaiId AND a.trangThaiSau = :state
              AND (a.trangThaiTruoc IS NULL OR a.trangThaiTruoc <> :state)
            """)
    Optional<LocalDateTime> findLastEnteredAt(@Param("deTaiId") Long deTaiId, @Param("state") String state);
}
