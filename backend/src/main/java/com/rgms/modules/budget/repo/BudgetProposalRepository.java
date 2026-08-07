package com.rgms.modules.budget.repo;

import com.rgms.modules.budget.entity.BudgetProposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BudgetProposalRepository extends JpaRepository<BudgetProposal, Long> {

    /**
     * Lay version moi nhat (hien tai) cua du toan cho mot de tai.
     */
    @Query("SELECT p FROM BudgetProposal p WHERE p.topicId = :topicId ORDER BY p.version DESC LIMIT 1")
    Optional<BudgetProposal> findLatestByTopicId(@Param("topicId") Long topicId);

    /**
     * Kiem tra version hien tai — dung cho Optimistic Locking check.
     */
    @Query("SELECT COALESCE(MAX(p.version), 0) FROM BudgetProposal p WHERE p.topicId = :topicId")
    int findCurrentVersion(@Param("topicId") Long topicId);
}
