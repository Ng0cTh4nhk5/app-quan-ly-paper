package com.rgms.modules.admin.repo;

import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.entity.CycleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository: KyNckhRepository
 * Spec Ref: F-AD-04/05/06
 */
@Repository
public interface KyNckhRepository extends JpaRepository<KyNckh, Long> {

    List<KyNckh> findByTrangThaiOrderByNamHocDesc(CycleStatus trangThai);

    List<KyNckh> findByNamHocOrderByCreatedAtDesc(Integer namHoc);

    Optional<KyNckh> findByTrangThai(CycleStatus trangThai);

    boolean existsByTrangThai(CycleStatus trangThai);

    long countByTrangThai(CycleStatus trangThai);

    List<KyNckh> findAllByOrderByNamHocDesc();
}
