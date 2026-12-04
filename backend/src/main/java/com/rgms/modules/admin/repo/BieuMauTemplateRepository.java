package com.rgms.modules.admin.repo;

import com.rgms.modules.admin.entity.BieuMauTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository: BieuMauTemplateRepository
 * Spec Ref: F-AD-02
 */
@Repository
public interface BieuMauTemplateRepository extends JpaRepository<BieuMauTemplate, Long> {

    boolean existsByMaBieuMau(String maBieuMau);

    List<BieuMauTemplate> findByMaBieuMauOrderByVersionDesc(String maBieuMau);

    @Query("SELECT MAX(t.version) FROM BieuMauTemplate t WHERE t.maBieuMau = ?1")
    Optional<Integer> findMaxVersionByMaBieuMau(String maBieuMau);

    /** Số biểu mẫu khác nhau (mỗi mã đếm một lần, bất kể số phiên bản). */
    @Query("SELECT COUNT(DISTINCT t.maBieuMau) FROM BieuMauTemplate t")
    long countDistinctMaBieuMau();
}
