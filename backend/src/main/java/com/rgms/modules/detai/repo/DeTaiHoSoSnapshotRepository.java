package com.rgms.modules.detai.repo;

import com.rgms.modules.admin.entity.DocumentStage;
import com.rgms.modules.detai.entity.DeTaiHoSoSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Snapshot Quy định hồ sơ theo đề tài × giai đoạn (F-AD-03 BR-02). */
public interface DeTaiHoSoSnapshotRepository extends JpaRepository<DeTaiHoSoSnapshot, Long> {

    List<DeTaiHoSoSnapshot> findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(Long deTaiId, DocumentStage giaiDoan);

    boolean existsByDeTaiIdAndGiaiDoan(Long deTaiId, DocumentStage giaiDoan);
}
