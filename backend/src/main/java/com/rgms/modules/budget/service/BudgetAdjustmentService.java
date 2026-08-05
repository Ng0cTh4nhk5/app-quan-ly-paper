package com.rgms.modules.budget.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.budget.entity.*;
import com.rgms.modules.budget.repo.BudgetAdjustmentRepository;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * BudgetAdjustmentService — Module 1E: Điều chỉnh dự toán.
 *
 * Optimistic Locking:
 *   - GV gửi basedOnProposalVersion khi tạo.
 *   - Service so với version hiện tại của BudgetProposal.
 *   - Nếu không khớp → 409 CONFLICT (version stale).
 *
 * ⚠️ Q-03: BudgetProposal entity chưa có trong codebase hiện tại.
 *   TODO: Khi BudgetProposal entity sẵn sàng, inject BudgetProposalRepository
 *   và thay thế comment placeholder bên dưới.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BudgetAdjustmentService {

    private final BudgetAdjustmentRepository adjRepo;
    private final DeTaiRepository deTaiRepo;

    @Transactional(readOnly = true)
    public List<BudgetAdjustmentRequest> listByTopic(Long topicId, CustomUserDetails actor) {
        findTopicOrThrow(topicId);
        return adjRepo.findByTopicIdOrderByCreatedAtDesc(topicId);
    }

    /**
     * GV tạo yêu cầu điều chỉnh dự toán.
     * Guards: 404 → 409(status) → 403(ownership) → 409(pending) → 409(OL)
     *
     * @param basedOnVersion  Version BudgetProposal GV đang nhìn — dùng cho Optimistic Locking
     * @param reason          Lý do điều chỉnh
     * @param items           List mục điều chỉnh [{itemName, oldAmount, newAmount}]
     */
    public BudgetAdjustmentRequest createAdjustment(
            Long topicId,
            Integer basedOnVersion,
            String reason,
            List<ItemDto> items,
            CustomUserDetails actor) {

        DeTai topic = findTopicOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict("Chỉ điều chỉnh dự toán được khi đề tài đang thực hiện.");

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo yêu cầu điều chỉnh.");

        adjRepo.findByTopicIdAndStatus(topicId, AdjustmentStatus.PENDING).ifPresent(e -> {
            throw BusinessException.conflict("Đang có yêu cầu điều chỉnh dự toán chờ P.NCKH duyệt.");
        });

        // ── Optimistic Locking check ────────────────────────────────────────────
        // TODO Q-03: Inject BudgetProposalRepository và lấy currentVersion thật.
        // int currentVersion = budgetProposalRepo.findCurrentVersionByTopicId(topicId)
        //     .orElseThrow(() -> new BusinessException("Chưa có dự toán cho đề tài này.", HttpStatus.NOT_FOUND));
        // if (!basedOnVersion.equals(currentVersion))
        //     throw BusinessException.conflict("Dự toán đã thay đổi. Vui lòng tải lại và thử lại.");
        // ── Tạm dùng version 0 mặc định khi chưa có BudgetProposal entity ──────

        BudgetAdjustmentRequest entity = new BudgetAdjustmentRequest();
        entity.setTopicId(topicId);
        entity.setBasedOnProposalVersion(basedOnVersion != null ? basedOnVersion : 0);
        entity.setReason(reason);
        entity.setStatus(AdjustmentStatus.PENDING);

        if (items != null) {
            for (ItemDto dto : items) {
                BudgetAdjustmentItem item = new BudgetAdjustmentItem();
                item.setAdjustment(entity);
                item.setItemName(dto.itemName());
                item.setOldAmount(dto.oldAmount());
                item.setNewAmount(dto.newAmount());
                entity.getItems().add(item);
            }
        }
        adjRepo.save(entity);

        // TODO: auditLog + notification.notifyNckhNewAdjustment(topic, entity)
        return entity;
    }

    /** GV rút yêu cầu điều chỉnh (khi chưa được duyệt) */
    public BudgetAdjustmentRequest withdrawAdjustment(Long adjId, CustomUserDetails actor) {
        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        if (!AdjustmentStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Chỉ rút được yêu cầu đang ở trạng thái chờ duyệt.");

        DeTai topic = findTopicOrThrow(entity.getTopicId());
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được rút yêu cầu điều chỉnh.");

        entity.setStatus(AdjustmentStatus.WITHDRAWN);
        adjRepo.save(entity);
        return entity;
    }

    /** NCKH duyệt/từ chối điều chỉnh dự toán */
    public BudgetAdjustmentRequest reviewAdjustment(
            Long adjId, boolean approved, String feedback, CustomUserDetails actor) {

        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chỉ P.NCKH mới được duyệt điều chỉnh dự toán.");

        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        if (!AdjustmentStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Yêu cầu điều chỉnh này đã được xử lý.");

        if (!approved && (feedback == null || feedback.isBlank()))
            throw new BusinessException("Vui lòng nhập lý do từ chối. (BR-14)");

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        if (approved) {
            entity.setStatus(AdjustmentStatus.APPROVED);
            // TODO Q-03: tạo BudgetProposal version mới, bump version
        } else {
            entity.setStatus(AdjustmentStatus.REJECTED);
            entity.setFeedback(feedback);
        }
        adjRepo.save(entity);

        // TODO: notification.notifyGvAdjustmentResult(entity)
        return entity;
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private BudgetAdjustmentRequest findAdjOrThrow(Long adjId) {
        return adjRepo.findById(adjId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu điều chỉnh #" + adjId + ".", HttpStatus.NOT_FOUND));
    }

    /** DTO nội bộ — item trong yêu cầu điều chỉnh */
    public record ItemDto(String itemName, BigDecimal oldAmount, BigDecimal newAmount) {}
}
