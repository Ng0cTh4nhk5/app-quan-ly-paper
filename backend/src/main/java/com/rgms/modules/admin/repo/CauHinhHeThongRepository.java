package com.rgms.modules.admin.repo;

import com.rgms.modules.admin.entity.CauHinhHeThong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository: CauHinhHeThongRepository
 * Spec Ref: F-AD-10
 */
@Repository
public interface CauHinhHeThongRepository extends JpaRepository<CauHinhHeThong, Long> {

    List<CauHinhHeThong> findByCycleId(Long cycleId);

    Optional<CauHinhHeThong> findByCycleIdAndConfigKey(Long cycleId, String configKey);

    boolean existsByCycleIdAndConfigKey(Long cycleId, String configKey);
}
