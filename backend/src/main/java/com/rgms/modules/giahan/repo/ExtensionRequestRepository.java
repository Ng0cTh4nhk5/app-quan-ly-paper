package com.rgms.modules.giahan.repo;

import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExtensionRequestRepository extends JpaRepository<ExtensionRequest, Long> {

    List<ExtensionRequest> findByTopicIdOrderByRequestedAtDesc(Long topicId);

    Optional<ExtensionRequest> findByTopicIdAndStatus(Long topicId, ExtensionStatus status);

    /** Tất cả PENDING — dùng cho NCKH xem queue */
    List<ExtensionRequest> findByStatusOrderByRequestedAtAsc(ExtensionStatus status);
}
