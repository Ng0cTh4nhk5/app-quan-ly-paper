package com.rgms.modules.tamung.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.DetaiNguoiDungRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.tamung.dto.*;
import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import com.rgms.modules.tamung.mapper.AdvanceMapper;
import com.rgms.modules.tamung.repo.AdvanceRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class AdvanceService {

    private static final String ROLE_GV = "GIANG_VIEN";
    private static final String ROLE_NCKH = "NCKH";
    private static final String ROLE_ACCOUNTING = "PHONG_KE_TOAN";

    private final AdvanceRequestRepository advanceRepository;
    private final DeTaiRepository deTaiRepository;
    private final HopDongRepository hopDongRepository;
    private final DetaiNguoiDungRepository nguoiDungRepository;
    private final AuditLogRepository auditLogRepository;
    private final AdvanceMapper mapper;
    private final AfterCommitEmailService emailService;

    @Transactional(readOnly = true)
    public List<AdvanceResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireAnyRole(actor, Set.of(ROLE_GV, ROLE_NCKH, ROLE_ACCOUNTING));
        if (ROLE_GV.equals(actor.getRole())) requireOwner(topic, actor.getId());
        return advanceRepository.findByTopicIdOrderByCreatedAtDesc(topicId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    public AdvanceResponse createAdvance(Long topicId, CreateAdvanceRequest request, CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireRole(actor, ROLE_GV);
        requireTopicState(topic, TopicState.DANG_THUC_HIEN);
        requireOwner(topic, actor.getId());

        HopDong contract = hopDongRepository.findByDeTaiId(topicId)
                .orElseThrow(() -> new BusinessException("CONTRACT_NOT_FOUND",
                        "Đề tài chưa có hợp đồng để xác định hạn mức tạm ứng.", HttpStatus.CONFLICT));
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Số tiền tạm ứng phải lớn hơn 0.", HttpStatus.BAD_REQUEST);
        }
        if (advanceRepository.existsByTopicIdAndStatus(topicId, AdvanceStatus.CHO_DUYET)) {
            throw new BusinessException("ADVANCE_PENDING_EXISTS",
                    "Đang có đề nghị tạm ứng chờ Kế toán duyệt. Vui lòng chờ kết quả.", HttpStatus.CONFLICT);
        }

        BigDecimal disbursed = topic.getTongTamUngDaGiaiNgan() == null
                ? BigDecimal.ZERO : topic.getTongTamUngDaGiaiNgan();
        BigDecimal limit = contract.getKinhPhi().multiply(contract.getTyLeTamUng());
        if (disbursed.add(request.amount()).compareTo(limit) > 0) {
            throw new BusinessException("ADVANCE_EXCEEDS_LIMIT",
                    "Số tiền đề nghị vượt quá hạn mức tạm ứng của hợp đồng.", HttpStatus.BAD_REQUEST);
        }

        AdvanceRequest entity = AdvanceRequest.builder()
                .topicId(topicId)
                .dotThu(advanceRepository.findMaxDotThuByTopicId(topicId) + 1)
                .amount(request.amount())
                .purpose(trimToNull(request.purpose()))
                .status(AdvanceStatus.CHO_DUYET)
                .build();
        try {
            entity = advanceRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("ADVANCE_PENDING_EXISTS",
                    "Đang có đề nghị tạm ứng chờ Kế toán duyệt. Vui lòng chờ kết quả.", HttpStatus.CONFLICT);
        }

        recordAudit(topic, actor.getId(), "TAO_TAM_UNG", "INFO",
                "dotThu=" + entity.getDotThu() + ", amount=" + entity.getAmount());
        notifyAccounting(topic, "QLNCKH - Đề nghị tạm ứng mới",
                "Đề tài " + topic.getMaSo() + " có đề nghị tạm ứng mới: "
                        + entity.getAmount() + " VNĐ (Đợt " + entity.getDotThu() + ").");
        return mapper.toResponse(entity);
    }

    public AdvanceResponse reviewAdvance(Long advanceId, ReviewAdvanceRequest request, CustomUserDetails actor) {
        AdvanceRequest entity = advanceRepository.findById(advanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Đề nghị tạm ứng", "id", advanceId));
        DeTai topic = loadTopic(entity.getTopicId());
        requireRole(actor, ROLE_ACCOUNTING);
        if (entity.getStatus() != AdvanceStatus.CHO_DUYET) {
            throw new BusinessException("ADVANCE_ALREADY_REVIEWED",
                    "Đề nghị tạm ứng đã được xử lý.", HttpStatus.CONFLICT);
        }

        String feedback = trimToNull(request.feedback());
        if (request.decision() == AdvanceDecision.REJECTED && feedback == null) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Vui lòng nhập lý do khi từ chối tạm ứng.", HttpStatus.BAD_REQUEST);
        }

        NguoiDung reviewer = nguoiDungRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", actor.getId()));
        String auditAction;
        String severity = "INFO";
        if (request.decision() == AdvanceDecision.APPROVED) {
            HopDong contract = hopDongRepository.findByDeTaiId(topic.getId())
                    .orElseThrow(() -> new BusinessException("CONTRACT_NOT_FOUND",
                            "Đề tài chưa có hợp đồng.", HttpStatus.CONFLICT));
            BigDecimal current = topic.getTongTamUngDaGiaiNgan() == null
                    ? BigDecimal.ZERO : topic.getTongTamUngDaGiaiNgan();
            BigDecimal next = current.add(entity.getAmount());
            BigDecimal limit = contract.getKinhPhi().multiply(contract.getTyLeTamUng());
            if (next.compareTo(limit) > 0) {
                throw new BusinessException("ADVANCE_EXCEEDS_LIMIT",
                        "Tổng giải ngân sẽ vượt hạn mức tạm ứng của hợp đồng.", HttpStatus.BAD_REQUEST);
            }
            entity.setStatus(AdvanceStatus.DA_GIAI_NGAN);
            topic.setTongTamUngDaGiaiNgan(next);
            deTaiRepository.save(topic);
            auditAction = "DUYET_TAM_UNG";
        } else {
            entity.setStatus(AdvanceStatus.BI_TU_CHOI);
            entity.setFeedback(feedback);
            auditAction = "TU_CHOI_TAM_UNG";
            severity = "WARNING";
        }
        entity.setReviewedBy(reviewer);
        entity.setReviewedAt(LocalDateTime.now());
        entity = advanceRepository.saveAndFlush(entity);

        recordAudit(topic, actor.getId(), auditAction, severity,
                "dotThu=" + entity.getDotThu() + ", amount=" + entity.getAmount()
                        + (feedback == null ? "" : ", feedback=" + feedback));
        notifyOwner(topic, "QLNCKH - Kết quả tạm ứng",
                request.decision() == AdvanceDecision.APPROVED
                        ? "Đề nghị tạm ứng đợt " + entity.getDotThu() + " đã được phê duyệt."
                        : "Đề nghị tạm ứng đợt " + entity.getDotThu() + " bị từ chối. Lý do: " + feedback);
        return mapper.toResponse(entity);
    }

    private DeTai loadTopic(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private void requireRole(CustomUserDetails actor, String role) {
        requireAnyRole(actor, Set.of(role));
    }

    private void requireAnyRole(CustomUserDetails actor, Set<String> roles) {
        if (actor == null || !roles.contains(actor.getRole())) {
            throw new BusinessException("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireTopicState(DeTai topic, TopicState expected) {
        if (topic.getStatus() != expected) {
            throw new BusinessException("INVALID_STATE",
                    "Chỉ được tạo đề nghị tạm ứng khi đề tài đang thực hiện.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireOwner(DeTai topic, Long actorId) {
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actorId)) {
            throw new BusinessException("FORBIDDEN", "Chỉ chủ nhiệm đề tài mới được thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void recordAudit(DeTai topic, Long actorId, String action, String severity, String meta) {
        NguoiDung actor = new NguoiDung();
        actor.setId(actorId);
        auditLogRepository.save(AuditLog.builder()
                .deTai(topic)
                .actor(actor)
                .hanhDong(action)
                .trangThaiTruoc(topic.getStatus().name())
                .trangThaiSau(topic.getStatus().name())
                .severity(severity)
                .meta(meta)
                .build());
    }

    private void notifyAccounting(DeTai topic, String subject, String message) {
        nguoiDungRepository.findByVaiTro(ROLE_ACCOUNTING)
                .forEach(user -> send(user, topic, subject, message));
    }

    private void notifyOwner(DeTai topic, String subject, String message) {
        if (topic.getChuNhiem() != null) send(topic.getChuNhiem(), topic, subject, message);
    }

    private void send(NguoiDung recipient, DeTai topic, String subject, String message) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("recipientName", recipient.getHoTen());
        variables.put("title", subject);
        variables.put("message", message);
        variables.put("maSo", topic.getMaSo());
        variables.put("tenDeTai", topic.getTenDeTai());
        emailService.send(recipient.getEmail(), subject, "generic", variables);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
