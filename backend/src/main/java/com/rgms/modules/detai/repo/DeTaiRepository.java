package com.rgms.modules.detai.repo;

import com.rgms.modules.detai.entity.DeTai;
import com.rgms.shared.enums.TopicState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeTaiRepository extends JpaRepository<DeTai, Long>, JpaSpecificationExecutor<DeTai> {

    @Query(value = "SELECT nextval('de_tai_ma_so_seq')", nativeQuery = true)
    Long nextMaSoSequence();

    List<DeTai> findAllByStatus(TopicState status);

    // Thống kê theo Kỳ NCKH (F-AD-06)
    long countByKyNckh_Id(Long kyNckhId);

    long countByKyNckh_IdAndStatusIn(Long kyNckhId, Collection<TopicState> statuses);

    /** Danh sách theo phạm vi vai trò + bộ lọc (TopicAccessPolicy.listVisible). */
    @Override
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Page<DeTai> findAll(Specification<DeTai> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"chuNhiem", "chuNhiem.donVi", "kyNckh", "donVi"})
    Optional<DeTai> findById(Long id);
}
