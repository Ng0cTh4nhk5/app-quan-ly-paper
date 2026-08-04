package com.rgms.modules.giahan.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import com.rgms.modules.giahan.mapper.ExtensionMapper;
import com.rgms.modules.giahan.repo.ExtensionRequestRepository;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ExtensionService {

    private static final String ROLE_GV = "GIANG_VIEN";
    private static final String ROLE_NCKH = "NCKH";

    private final ExtensionRequestRepository extensionRepository;
    private final DeTaiRepository deTaiRepository;
    private final HopDongRepository hopDongRepository;
    private final DetaiNguoiDungRepository nguoiDungRepository;
    private final AuditLogRepository auditLogRepository;
    private final ExtensionMapper mapper;
    private final AfterCommitEmailService emailService;

    @Transactional(readOnly = true)
    public List<ExtensionSummaryResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireAnyRole(actor, Set.of(ROLE_GV, ROLE_NCKH));
        if (ROLE_GV.equals(actor.getRole())) requireOwner(topic, actor.getId());
        return extensionRepository.findByTopicIdOrderByRequestedAtDesc(topicId).stream()
                .map(mapper::toSummary)
                .toList();
    }

    public ExtensionDetailResponse createExtension(
            Long topicId, CreateExtensionRequest request, CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireRole(actor, ROLE_GV);
        requireTopicState(topic);
        requireOwner(topic, actor.getId());

        HopDong contract = loadContract(topicId);
        if (!request.proposedEndDate().isAfter(contract.getNgayKetThuc())) {
            throw new BusinessException("INVALID_DATE",
                    "Ngày gia hạn đề xuất phải sau ngày kết thúc hợp đồng hiện tại.", HttpStatus.BAD_REQUEST);
        }
        if (extensionRepository.existsByTopicIdAndStatus(topicId, ExtensionStatus.PENDING)) {
            throw new BusinessException("EXTENSION_CONFLICT",
                    "Đang có đề nghị gia hạn chờ duyệt. Vui lòng chờ kết quả trước khi tạo mới.", HttpStatus.CONFLICT);
        }

        NguoiDung requester = nguoiDungRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", actor.getId()));
        ExtensionRequest entity = ExtensionRequest.builder()
                .topicId(topicId)
                .proposedEndDate(request.proposedEndDate())
                .previousEndDate(contract.getNgayKetThuc())
                .reason(request.reason().trim())
                .status(ExtensionStatus.PENDING)
                .requestedBy(requester)
                .build();
        try {
            entity = extensionRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("EXTENSION_CONFLICT",
                    "Đang có đề nghị gia hạn chờ duyệt. Vui lòng chờ kết quả trước khi tạo mới.", HttpStatus.CONFLICT);
        }

        recordAudit(topic, actor.getId(), "TAO_GIA_HAN", "INFO",
                "oldEndDate=" + entity.getPreviousEndDate() + ", proposedEndDate=" + entity.getProposedEndDate());
        notifyNckh(topic, "QLNCKH - Đề nghị gia hạn mới",
                "Giảng viên đề nghị gia hạn đề tài " + topic.getMaSo() + " từ "
                        + entity.getPreviousEndDate() + " đến " + entity.getProposedEndDate()
                        + ". Lý do: " + entity.getReason());
        return mapper.toDetail(entity);
    }

    public ExtensionDetailResponse reviewExtension(
            Long extensionId, ReviewExtensionRequest request, CustomUserDetails actor) {
        ExtensionRequest entity = extensionRepository.findById(extensionId)
                .orElseThrow(() -> new ResourceNotFoundException("Đề nghị gia hạn", "id", extensionId));
        DeTai topic = loadTopic(entity.getTopicId());
        requireRole(actor, ROLE_NCKH);
        if (entity.getStatus() != ExtensionStatus.PENDING) {
            throw new BusinessException("EXTENSION_ALREADY_REVIEWED",
                    "Đề nghị gia hạn đã được xử lý.", HttpStatus.CONFLICT);
        }
        requireTopicState(topic);
        HopDong contract = loadContract(entity.getTopicId());

        String feedback = trimToNull(request.feedback());
        if (request.decision() == ExtensionDecision.REJECTED && feedback == null) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Vui lòng nhập lý do khi từ chối gia hạn.", HttpStatus.BAD_REQUEST);
        }

        NguoiDung reviewer = nguoiDungRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", actor.getId()));
        String action;
        if (request.decision() == ExtensionDecision.APPROVED) {
            LocalDate approvedDate = request.newEndDate() == null
                    ? entity.getProposedEndDate() : request.newEndDate();
            if (!approvedDate.isAfter(contract.getNgayKetThuc())) {
                throw new BusinessException("INVALID_DATE",
                        "Ngày kết thúc được duyệt phải sau ngày kết thúc hợp đồng hiện tại.", HttpStatus.BAD_REQUEST);
            }
            entity.setStatus(ExtensionStatus.APPROVED);
            entity.setApprovedEndDate(approvedDate);
            contract.setNgayKetThuc(approvedDate);
            topic.setNgayKetThuc(approvedDate);
            hopDongRepository.save(contract);
            deTaiRepository.save(topic);
            action = "DUYET_GIA_HAN";
        } else {
            entity.setStatus(ExtensionStatus.REJECTED);
            entity.setFeedback(feedback);
            action = "TU_CHOI_GIA_HAN";
        }
        entity.setReviewedBy(reviewer);
        entity.setReviewedAt(LocalDateTime.now());
        entity = extensionRepository.saveAndFlush(entity);

        recordAudit(topic, actor.getId(), action, "INFO",
                request.decision() == ExtensionDecision.APPROVED
                        ? "approvedEndDate=" + entity.getApprovedEndDate()
                        : "feedback=" + feedback);
        notifyOwner(topic, "QLNCKH - Kết quả đề nghị gia hạn",
                request.decision() == ExtensionDecision.APPROVED
                        ? "Đề nghị gia hạn đã được phê duyệt. Hạn hoàn thành mới: " + entity.getApprovedEndDate() + "."
                        : "Đề nghị gia hạn bị từ chối. Lý do: " + feedback);
        return mapper.toDetail(entity);
    }

    public BulkExtensionResponse bulkExtend(BulkExtensionRequest request, CustomUserDetails actor) {
        requireRole(actor, ROLE_NCKH);
        List<DeTai> topics = deTaiRepository.findAllByStatus(TopicState.DANG_THUC_HIEN);
        for (DeTai topic : topics) {
            HopDong contract = loadContract(topic.getId());
            LocalDate newEndDate = contract.getNgayKetThuc().plusDays(request.additionalDays());
            contract.setNgayKetThuc(newEndDate);
            topic.setNgayKetThuc(newEndDate);
            hopDongRepository.save(contract);
            deTaiRepository.save(topic);
            recordAudit(topic, actor.getId(), "GIA_HAN_HANG_LOAT", "WARNING",
                    "additionalDays=" + request.additionalDays() + ", reason=" + request.reason().trim());
            notifyOwner(topic, "QLNCKH - Gia hạn thời gian thực hiện",
                    "Đề tài được gia hạn thêm " + request.additionalDays() + " ngày. Hạn mới: "
                            + newEndDate + ". Lý do: " + request.reason().trim());
        }
        return new BulkExtensionResponse(topics.size(),
                "Đã gia hạn " + topics.size() + " đề tài thêm " + request.additionalDays() + " ngày.");
    }

    private DeTai loadTopic(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private HopDong loadContract(Long topicId) {
        return hopDongRepository.findByDeTaiId(topicId)
                .orElseThrow(() -> new BusinessException("CONTRACT_NOT_FOUND",
                        "Đề tài chưa có hợp đồng.", HttpStatus.CONFLICT));
    }

    private void requireRole(CustomUserDetails actor, String role) {
        requireAnyRole(actor, Set.of(role));
    }

    private void requireAnyRole(CustomUserDetails actor, Set<String> roles) {
        if (actor == null || !roles.contains(actor.getRole())) {
            throw new BusinessException("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireTopicState(DeTai topic) {
        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw new BusinessException("INVALID_STATE",
                    "Chỉ được gia hạn khi đề tài đang thực hiện.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireOwner(DeTai topic, Long actorId) {
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actorId)) {
            throw new BusinessException("FORBIDDEN", "Chỉ chủ nhiệm đề tài mới được thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void recordAudit(DeTai topic, Long actorId, String action, String severity, String meta) {
        NguoiDung auditActor = new NguoiDung();
        auditActor.setId(actorId);
        auditLogRepository.save(AuditLog.builder()
                .deTai(topic).actor(auditActor).hanhDong(action)
                .trangThaiTruoc(topic.getStatus().name()).trangThaiSau(topic.getStatus().name())
                .severity(severity).meta(meta).build());
    }

    private void notifyNckh(DeTai topic, String subject, String message) {
        nguoiDungRepository.findByVaiTro(ROLE_NCKH).forEach(user -> send(user, topic, subject, message));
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
