package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.dto.TopicSummary;
import com.rgms.modules.detai.dto.WithdrawResponse;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Rút đề tài (docs/specs/luong-1/ngoai-le.md §3, state-machine.md §5.6, E09/E10).
 *
 * <ol>
 *   <li>F-GV-13: chủ nhiệm gửi yêu cầu rút kèm lý do — chỉ trước Cho_Nghiem_Thu.</li>
 *   <li>F-NK-15: Phòng NCKH xác nhận → FSM {@link TopicEvent#NCKH_XAC_NHAN_RUT}:
 *       chưa tạm ứng → Da_Rut; đã giải ngân tạm ứng → Cho_Hoan_Tra_Tam_Ung (nguon RUT) + báo Kế toán.</li>
 * </ol>
 * Trạng thái được FSM kiểm lại tại thời điểm xác nhận (đề tài có thể đã đổi trạng thái sau khi GV gửi yêu cầu).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class WithdrawService {

    private final WithdrawRequestRepository withdrawRepo;
    private final DeTaiRepository deTaiRepo;
    private final FsmService fsmService;
    private final AuditLogWriter auditLogWriter;
    private final TopicNotifier notifier;

    @Transactional(readOnly = true)
    public List<WithdrawResponse> listByStatus(WithdrawStatus status) {
        return withdrawRepo.findByStatusOrderByRequestedAtAsc(status).stream()
                .map(w -> WithdrawResponse.of(w, TopicSummary.of(findTopicOrThrow(w.getTopicId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WithdrawResponse> listByTopic(Long topicId) {
        TopicSummary summary = TopicSummary.of(findTopicOrThrow(topicId));
        return withdrawRepo.findByTopicIdOrderByRequestedAtDesc(topicId).stream()
                .map(w -> WithdrawResponse.of(w, summary))
                .toList();
    }

    /** F-GV-13 — GUARD-1: trước Cho_Nghiem_Thu và chưa kết thúc; GUARD-2: chủ nhiệm. */
    public WithdrawResponse requestWithdraw(Long topicId, String reason, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo yêu cầu rút đề tài.");
        }
        if (!fsmService.canTransition(topic, TopicEvent.NCKH_XAC_NHAN_RUT)) {
            throw BusinessException.conflict("Không thể rút đề tài ở trạng thái " + topic.getStatus()
                    + ". Chỉ rút được trước giai đoạn nghiệm thu.");
        }
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException("Lý do rút đề tài là bắt buộc.", HttpStatus.BAD_REQUEST);
        }
        if (withdrawRepo.existsByTopicIdAndStatus(topicId, WithdrawStatus.PENDING)) {
            throw BusinessException.conflict("Đề tài đã có yêu cầu rút đang chờ Phòng NCKH xử lý.");
        }

        WithdrawRequest entity = new WithdrawRequest();
        entity.setTopicId(topicId);
        entity.setReason(reason.trim());
        entity.setStatus(WithdrawStatus.PENDING);
        withdrawRepo.save(entity);

        auditLogWriter.writeNoTransition(topic, actor.getId(), "YEU_CAU_RUT", AuditLogWriter.WARNING,
                AuditLogWriter.meta("lyDo", entity.getReason()));
        notifier.toRole(Roles.NCKH, topic, "QLNCKH - Yêu cầu rút đề tài",
                "Giảng viên " + topic.getChuNhiem().getHoTen() + " gửi yêu cầu rút đề tài ["
                        + topic.getMaSo() + "]. Lý do: " + entity.getReason());
        return WithdrawResponse.of(entity, TopicSummary.of(topic));
    }

    /** F-NK-15 — NCKH xác nhận / từ chối yêu cầu rút. */
    public WithdrawResponse processWithdraw(Long withdrawId, boolean approved, String feedback, CustomUserDetails actor) {
        WithdrawRequest entity = withdrawRepo.findById(withdrawId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu rút #" + withdrawId + ".",
                        HttpStatus.NOT_FOUND));
        if (entity.getStatus() != WithdrawStatus.PENDING) {
            throw BusinessException.conflict("Yêu cầu rút này đã được xử lý (trạng thái: " + entity.getStatus() + ").");
        }
        if (!approved && !StringUtils.hasText(feedback)) {
            throw new BusinessException("Vui lòng nhập lý do từ chối yêu cầu rút.", HttpStatus.BAD_REQUEST);
        }

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());
        entity.setFeedback(StringUtils.hasText(feedback) ? feedback.trim() : null);

        DeTai topic;
        if (approved) {
            entity.setStatus(WithdrawStatus.APPROVED);
            withdrawRepo.save(entity);
            topic = fsmService.transition(entity.getTopicId(), TopicEvent.NCKH_XAC_NHAN_RUT, actor.getId(),
                    AuditLogWriter.meta("lyDo", entity.getReason(), "yeuCauRutId", entity.getId()));
            notifier.toOwner(topic, "QLNCKH - Yêu cầu rút đề tài được xác nhận",
                    "Yêu cầu rút đề tài [" + topic.getMaSo() + "] đã được Phòng NCKH xác nhận.");
            if (topic.getStatus() == TopicState.CHO_HOAN_TRA_TAM_UNG) {
                notifier.toRole(Roles.KE_TOAN, topic, "QLNCKH - Cần thu hồi tạm ứng",
                        "Đề tài [" + topic.getMaSo() + "] đã có quyết định rút nhưng đã thực hiện tạm ứng. "
                                + "Vui lòng xử lý thu hồi kinh phí.");
            }
        } else {
            entity.setStatus(WithdrawStatus.REJECTED);
            withdrawRepo.save(entity);
            topic = findTopicOrThrow(entity.getTopicId());
            auditLogWriter.writeNoTransition(topic, actor.getId(), "TU_CHOI_YEU_CAU_RUT", AuditLogWriter.INFO,
                    AuditLogWriter.meta("lyDo", entity.getFeedback(), "yeuCauRutId", entity.getId()));
            notifier.toOwner(topic, "QLNCKH - Yêu cầu rút đề tài bị từ chối",
                    "Yêu cầu rút đề tài [" + topic.getMaSo() + "] không được chấp nhận. Lý do: " + entity.getFeedback());
        }
        return WithdrawResponse.of(entity, TopicSummary.of(topic));
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }
}
