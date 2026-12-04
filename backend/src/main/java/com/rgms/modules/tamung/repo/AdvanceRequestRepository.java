package com.rgms.modules.tamung.repo;

import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdvanceRequestRepository extends JpaRepository<AdvanceRequest, Long> {

    /** Danh sách tạm ứng của 1 đề tài, mới nhất lên đầu */
    List<AdvanceRequest> findByTopicIdOrderByCreatedAtDesc(Long topicId);

    /** Tìm đề nghị đang ở trạng thái cụ thể — dùng để check "đang có CHO_DUYET" */
    Optional<AdvanceRequest> findByTopicIdAndStatus(Long topicId, AdvanceStatus status);

    /** Đếm số đợt đã có để tính dotThu tiếp theo */
    int countByTopicId(Long topicId);

    List<AdvanceRequest> findByStatusOrderByCreatedAtAsc(AdvanceStatus status);
}
