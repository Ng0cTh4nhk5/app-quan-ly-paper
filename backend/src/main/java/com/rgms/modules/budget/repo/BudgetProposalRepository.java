package com.rgms.modules.budget.repo;

import com.rgms.modules.budget.entity.BudgetProposal;
import com.rgms.modules.budget.entity.BudgetProposalStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BudgetProposalRepository extends JpaRepository<BudgetProposal, Long> {

    @EntityGraph(attributePaths = {"deTai", "items"})
    Optional<BudgetProposal> findFirstByDeTai_IdAndStatusOrderByVersionDesc(
            Long topicId, BudgetProposalStatus status);
}
