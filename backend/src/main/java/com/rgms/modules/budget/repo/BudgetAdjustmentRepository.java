package com.rgms.modules.budget.repo;

import com.rgms.modules.budget.entity.BudgetAdjustmentRequest;
import com.rgms.modules.budget.entity.AdjustmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetAdjustmentRepository extends JpaRepository<BudgetAdjustmentRequest, Long> {

    List<BudgetAdjustmentRequest> findByTopicIdOrderByCreatedAtDesc(Long topicId);

    Optional<BudgetAdjustmentRequest> findByTopicIdAndStatus(Long topicId, AdjustmentStatus status);

    List<BudgetAdjustmentRequest> findByStatusOrderByCreatedAtAsc(AdjustmentStatus status);
}
