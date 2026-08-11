package com.rgms.modules.admin.repo;

import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.entity.DocumentStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository: DocumentRequirementConfigRepository
 * Spec Ref: F-AD-03
 */
@Repository
public interface DocumentRequirementConfigRepository extends JpaRepository<DocumentRequirementConfig, Long> {

    List<DocumentRequirementConfig> findByChuongTrinhIdOrderByGiaiDoanAscThuTuHienThiAsc(Long chuongTrinhId);

    List<DocumentRequirementConfig> findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(
        Long chuongTrinhId, DocumentStage giaiDoan);

    boolean existsByChuongTrinhIdAndBieuMauIdAndGiaiDoan(
        Long chuongTrinhId, Long bieuMauId, DocumentStage giaiDoan);

    boolean existsByChuongTrinhIdAndGiaiDoan(Long chuongTrinhId, DocumentStage giaiDoan);
}
