package com.rgms.modules.giahan.repo;

import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExtensionRequestRepository extends JpaRepository<ExtensionRequest, Long> {

    @EntityGraph(attributePaths = {"requestedBy", "reviewedBy"})
    List<ExtensionRequest> findByTopicIdOrderByRequestedAtDesc(Long topicId);

    boolean existsByTopicIdAndStatus(Long topicId, ExtensionStatus status);

    @Override
    @EntityGraph(attributePaths = {"requestedBy", "reviewedBy"})
    Optional<ExtensionRequest> findById(Long id);
}
