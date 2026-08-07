package com.rgms.modules.detai.repo;

import com.rgms.modules.detai.entity.WithdrawRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WithdrawRequestRepository extends JpaRepository<WithdrawRequest, Long> {

    @Override
    @EntityGraph(attributePaths = {"deTai", "deTai.chuNhiem", "requestedBy", "reviewedBy"})
    Optional<WithdrawRequest> findById(Long id);
}
