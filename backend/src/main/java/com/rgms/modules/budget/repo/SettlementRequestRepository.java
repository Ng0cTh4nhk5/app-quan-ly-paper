package com.rgms.modules.budget.repo;

import com.rgms.modules.budget.entity.SettlementRequest;
import com.rgms.modules.budget.entity.SettlementStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;

public interface SettlementRequestRepository extends JpaRepository<SettlementRequest, Long> {
    boolean existsByDeTai_IdAndStatusIn(Long topicId, Collection<SettlementStatus> statuses);
}
