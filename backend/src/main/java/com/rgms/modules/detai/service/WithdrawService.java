package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * WithdrawService — Module 1D: Rút đề tài.
 *
 * Khi NCKH APPROVED:
 *   - Chuyển topic.status → DA_RUT (qua FsmService hoặc direct nếu chưa có event mapping).
 *   - ⚠️ Q-02: Phải hoàn trả tạm ứng trước hay có thể rút khi còn dư tạm ứng?
 *     Tạm thời: cho phép rút bất kể tongTamUngDaGiaiNgan.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class WithdrawService {

    private final WithdrawRequestRepository withdrawRepo;
    private final DeTaiRepository deTaiRepo;

    @Transactional(readOnly = true)
    public List<WithdrawRequest> listPending() {
        return withdrawRepo.findByStatusOrderByRequestedAtAsc(WithdrawStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<WithdrawRequest> listPending(WithdrawStatus status) {
        return withdrawRepo.findByStatusOrderByRequestedAtAsc(status);
    }

    /**
     * GV tạo yêu cầu rút đề tài.
     * Guards: 404 → 409(terminal) → 403(ownership) → 409(đã có pending/approved)
     */
    public WithdrawRequest requestWithdraw(Long topicId, String reason, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);

        if (topic.getStatus().isTerminal()) {
            throw BusinessException.conflict("Không thể rút đề tài ở trạng thái " + topic.getStatus() + ".");
        }
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo yêu cầu rút đề tài.");
        }

        withdrawRepo.findByTopicId(topicId).ifPresent(existing -> {
            throw BusinessException.conflict(
                    "Đã có yêu cầu rút đề tài (trạng thái: " + existing.getStatus() + "). "
                    + "Mỗi đề tài chỉ được tạo 1 yêu cầu rút.");
        });

        WithdrawRequest entity = new WithdrawRequest();
        entity.setTopicId(topicId);
        entity.setReason(reason);
        entity.setStatus(WithdrawStatus.PENDING);
        withdrawRepo.save(entity);

        // TODO: auditLog + notification.notifyNckhWithdrawRequest(topic, entity)
        return entity;
    }

    /**
     * NCKH duyệt/từ chối yêu cầu rút.
     * APPROVED → DA_RUT (direct set — Q-02 pending).
     * ⚠️ Q-02: Nếu có tạm ứng chưa hoàn trả cần báo lỗi. TODO khi BA xác nhận.
     */
    public WithdrawRequest processWithdraw(Long withdrawId, boolean approved, String feedback, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chỉ P.NCKH mới được duyệt yêu cầu rút đề tài.");

        WithdrawRequest entity = withdrawRepo.findById(withdrawId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu rút #" + withdrawId + ".", HttpStatus.NOT_FOUND));

        if (!WithdrawStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Yêu cầu rút này đã được xử lý (trạng thái: " + entity.getStatus() + ").");

        if (!approved && (feedback == null || feedback.isBlank()))
            throw new BusinessException("Vui lòng nhập lý do từ chối yêu cầu rút. (BR-14)");

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        if (approved) {
            entity.setStatus(WithdrawStatus.APPROVED);
            // Chuyển topic → DA_RUT
            // ⚠️ TODO Q-02: kiểm tra tongTamUngDaGiaiNgan trước khi approve
            DeTai topic = findTopicOrThrow(entity.getTopicId());
            topic.setStatus(TopicState.DA_RUT);
            deTaiRepo.save(topic);
        } else {
            entity.setStatus(WithdrawStatus.REJECTED);
            entity.setFeedback(feedback);
        }
        withdrawRepo.save(entity);

        // TODO: auditLog + notification.notifyGvWithdrawResult(entity)
        return entity;
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }
}
