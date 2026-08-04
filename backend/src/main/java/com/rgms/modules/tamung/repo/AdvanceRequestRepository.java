package com.rgms.modules.tamung.repo;

import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AdvanceRequestRepository extends JpaRepository<AdvanceRequest, Long> {

    @EntityGraph(attributePaths = "reviewedBy")
    List<AdvanceRequest> findByTopicIdOrderByCreatedAtDesc(Long topicId);

    boolean existsByTopicIdAndStatus(Long topicId, AdvanceStatus status);

    @Query("select coalesce(max(a.dotThu), 0) from AdvanceRequest a where a.topicId = :topicId")
    int findMaxDotThuByTopicId(@Param("topicId") Long topicId);

    @Override
    @EntityGraph(attributePaths = "reviewedBy")
    Optional<AdvanceRequest> findById(Long id);
}
