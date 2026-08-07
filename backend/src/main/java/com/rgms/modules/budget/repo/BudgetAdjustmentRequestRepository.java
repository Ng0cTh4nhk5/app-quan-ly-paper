package com.rgms.modules.budget.repo;

import com.rgms.modules.budget.entity.BudgetAdjustmentRequest;
import com.rgms.modules.budget.entity.BudgetAdjustmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetAdjustmentRequestRepository extends JpaRepository<BudgetAdjustmentRequest, Long> {

    boolean existsByDeTai_IdAndStatus(Long topicId, BudgetAdjustmentStatus status);

    @EntityGraph(attributePaths = {"deTai", "requestedBy", "reviewedBy", "baseProposal", "items", "items.lineItem"})
    List<BudgetAdjustmentRequest> findByDeTai_IdOrderByRequestedAtDesc(Long topicId);

    @Override
    @EntityGraph(attributePaths = {"deTai", "deTai.chuNhiem", "requestedBy", "reviewedBy",
            "baseProposal", "items", "items.lineItem"})
    Optional<BudgetAdjustmentRequest> findById(Long id);
}
