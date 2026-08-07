package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.dto.*;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawRequestStatus;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
@RequiredArgsConstructor
public class TopicLifecycleService {

    private static final String ROLE_GIANG_VIEN = "GIANG_VIEN";
    private static final String ROLE_NCKH = "NCKH";
    private static final String ROLE_KE_TOAN = "PHONG_KE_TOAN";

    private static final Set<TopicState> WITHDRAWABLE_STATES = Set.of(
            TopicState.DRAFT,
            TopicState.CHO_PNCKH_XEM_XET,
            TopicState.DANG_XEM_XET_BOI_PNCKH,
            TopicState.CHO_BO_SUNG_HO_SO,
            TopicState.DANG_PHAN_BIEN,
            TopicState.CHO_CHINH_SUA_THUYET_MINH,
            TopicState.DANG_LAP_HOP_DONG,
            TopicState.DANG_THUC_HIEN
    );

    private final DeTaiRepository deTaiRepository;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final AuditLogRepository auditLogRepository;
    private final FsmService fsmService;
    private final EmailService emailService;

    public WithdrawMessageResponse requestWithdraw(Long topicId, CreateWithdrawRequest request, Long actorId) {
        DeTai topic = loadTopic(topicId);
        NguoiDung actor = loadUser(actorId);

        requireRole(actor, ROLE_GIANG_VIEN, "Chỉ giảng viên mới được tạo yêu cầu rút đề tài.");
        requireOwner(topic, actorId);
        requireWithdrawable(topic);

        String reason = requireText(request.getReason(), "Lý do rút đề tài là bắt buộc.");

        WithdrawRequest entity = new WithdrawRequest();
        entity.setDeTai(topic);
        entity.setReason(reason);
        entity.setStatus(WithdrawRequestStatus.PENDING);
        entity.setRequestedBy(actor);
        withdrawRequestRepository.save(entity);

        recordAudit(topic, actor, "YEU_CAU_RUT", topic.getStatus(), topic.getStatus(),
                "WARNING", reason);

        String message = "Giảng viên " + actor.getHoTen() + " gửi yêu cầu rút đề tài "
                + topic.getMaSo() + ". Lý do: " + reason + ".";
        notifyRole(ROLE_NCKH, topic, "QLNCKH - Yêu cầu rút đề tài", message);

        return new WithdrawMessageResponse("Yêu cầu rút đề tài đã được gửi đến Phòng NCKH.");
    }

    public WithdrawRequestResponse processWithdraw(Long requestId, ReviewWithdrawRequest request, Long actorId) {
        WithdrawRequest entity = withdrawRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Yêu cầu rút đề tài", "id", requestId));
        NguoiDung actor = loadUser(actorId);

        requireRole(actor, ROLE_NCKH, "Chỉ Phòng NCKH mới được xử lý yêu cầu rút đề tài.");
        if (entity.getStatus() != WithdrawRequestStatus.PENDING) {
            throw new BusinessException("WITHDRAW_REQUEST_PROCESSED",
                    "Yêu cầu rút đề tài đã được xử lý.", HttpStatus.CONFLICT);
        }
        if (request.getDecision() == null) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Quyết định xử lý là bắt buộc.", HttpStatus.BAD_REQUEST);
        }

        DeTai topic = entity.getDeTai();
        entity.setReviewedBy(actor);
        entity.setReviewedAt(LocalDateTime.now());
        entity.setFeedback(trimToNull(request.getFeedback()));

        if (request.getDecision() == WithdrawDecision.REJECTED) {
            entity.setStatus(WithdrawRequestStatus.REJECTED);
            withdrawRequestRepository.save(entity);
            recordAudit(topic, actor, "TU_CHOI_RUT", topic.getStatus(), topic.getStatus(),
                    "WARNING", entity.getFeedback());
            notifyUser(topic.getChuNhiem(), topic, "QLNCKH - Yêu cầu rút đề tài bị từ chối",
                    "Yêu cầu rút đề tài " + topic.getMaSo() + " bị từ chối. Lý do: "
                            + (entity.getFeedback() == null ? "Không có phản hồi." : entity.getFeedback()));
            return toResponse(entity);
        }

        requireWithdrawable(topic);
        boolean hasDisbursedAdvance = topic.getTongTamUngDaGiaiNgan() != null
                && topic.getTongTamUngDaGiaiNgan().compareTo(BigDecimal.ZERO) > 0;

        TopicEvent event;
        if (hasDisbursedAdvance) {
            topic.setNguonChoHoanTra("RUT");
            event = TopicEvent.XAC_NHAN_RUT_CO_TAM_UNG;
        } else {
            event = TopicEvent.XAC_NHAN_RUT;
        }

        DeTai transitioned = fsmService.transition(topic.getId(), event, actorId,
                "WARNING", "withdrawRequestId=" + entity.getId());
        entity.setStatus(WithdrawRequestStatus.APPROVED);
        entity.setDeTai(transitioned);
        withdrawRequestRepository.save(entity);

        notifyUser(transitioned.getChuNhiem(), transitioned, "QLNCKH - Xác nhận rút đề tài",
                "Yêu cầu rút đề tài " + transitioned.getMaSo()
                        + " đã được Phòng NCKH xác nhận.");
        if (hasDisbursedAdvance) {
            notifyRole(ROLE_KE_TOAN, transitioned, "QLNCKH - Thu hồi tạm ứng do rút đề tài",
                    "Đề tài " + transitioned.getMaSo()
                            + " đã có quyết định rút nhưng đã thực hiện tạm ứng. Vui lòng xử lý thu hồi kinh phí.");
        }

        return toResponse(entity);
    }

    private DeTai loadTopic(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private NguoiDung loadUser(Long id) {
        return nguoiDungRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", id));
    }

    private void requireRole(NguoiDung user, String role, String message) {
        if (!role.equals(user.getVaiTro())) {
            throw new BusinessException("FORBIDDEN", message, HttpStatus.FORBIDDEN);
        }
    }

    private void requireOwner(DeTai topic, Long actorId) {
        if (topic.getChuNhiem() == null || !actorId.equals(topic.getChuNhiem().getId())) {
            throw new BusinessException("FORBIDDEN", "Bạn không phải chủ nhiệm đề tài này.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireWithdrawable(DeTai topic) {
        if (!WITHDRAWABLE_STATES.contains(topic.getStatus())) {
            throw new BusinessException("WITHDRAW_NOT_ALLOWED",
                    "Không thể rút đề tài ở trạng thái hiện tại.", HttpStatus.FORBIDDEN);
        }
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException("VALIDATION_ERROR", message, HttpStatus.BAD_REQUEST);
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void recordAudit(DeTai topic, NguoiDung actor, String action,
                             TopicState before, TopicState after, String severity, String meta) {
        auditLogRepository.save(AuditLog.builder()
                .deTai(topic)
                .actor(actor)
                .hanhDong(action)
                .trangThaiTruoc(before.name())
                .trangThaiSau(after.name())
                .severity(severity)
                .meta(meta)
                .build());
    }

    private void notifyRole(String role, DeTai topic, String subject, String message) {
        nguoiDungRepository.findByVaiTro(role)
                .forEach(user -> notifyUser(user, topic, subject, message));
    }

    private void notifyUser(NguoiDung recipient, DeTai topic, String subject, String message) {
        if (recipient == null) return;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("recipientName", recipient.getHoTen());
        variables.put("title", subject);
        variables.put("message", message);
        variables.put("maSo", topic.getMaSo());
        variables.put("tenDeTai", topic.getTenDeTai());
        emailService.guiEmail(recipient.getEmail(), subject, "generic", variables);
    }

    private WithdrawRequestResponse toResponse(WithdrawRequest entity) {
        return WithdrawRequestResponse.builder()
                .id(entity.getId())
                .topicId(entity.getDeTai().getId())
                .reason(entity.getReason())
                .status(entity.getStatus())
                .feedback(entity.getFeedback())
                .requestedBy(entity.getRequestedBy().getHoTen())
                .reviewedBy(entity.getReviewedBy() == null ? null : entity.getReviewedBy().getHoTen())
                .requestedAt(entity.getRequestedAt())
                .reviewedAt(entity.getReviewedAt())
                .topicStatus(entity.getDeTai().getStatus())
                .build();
    }
}
