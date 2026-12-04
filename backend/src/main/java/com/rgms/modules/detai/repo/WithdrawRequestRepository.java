package com.rgms.modules.detai.repo;

import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WithdrawRequestRepository extends JpaRepository<WithdrawRequest, Long> {

    Optional<WithdrawRequest> findByTopicId(Long topicId);

    List<WithdrawRequest> findByStatusOrderByRequestedAtAsc(WithdrawStatus status);

    boolean existsByTopicIdAndStatus(Long topicId, WithdrawStatus status);

    List<WithdrawRequest> findByTopicIdOrderByRequestedAtDesc(Long topicId);

    Optional<WithdrawRequest> findFirstByTopicIdAndStatusOrderByRequestedAtDesc(Long topicId,
                                                                         WithdrawStatus status);
}
