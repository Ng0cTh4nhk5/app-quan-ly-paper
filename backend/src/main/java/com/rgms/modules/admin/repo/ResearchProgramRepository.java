package com.rgms.modules.admin.repo;

import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository: ResearchProgramRepository
 * Spec Ref: F-AD-01
 */
@Repository
public interface ResearchProgramRepository extends JpaRepository<ResearchProgram, Long> {

    boolean existsByMaChuongTrinh(String maChuongTrinh);

    Optional<ResearchProgram> findByMaChuongTrinh(String maChuongTrinh);

    List<ResearchProgram> findByStatus(ResearchProgramStatus status);

    long countByStatus(ResearchProgramStatus status);

    /** F-AD-01 GUARD-2: chương trình đã có đề tài thuộc về (de_tai.chuong_trinh_id). */
    @Query("SELECT COUNT(d) > 0 FROM DeTai d WHERE d.chuongTrinh.id = :programId")
    boolean hasTopics(@Param("programId") Long programId);
}
