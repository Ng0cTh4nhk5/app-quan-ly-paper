package com.rgms.modules.budget.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.budget.dto.*;
import com.rgms.modules.budget.entity.*;
import com.rgms.modules.budget.mapper.BudgetMapper;
import com.rgms.modules.budget.repo.BudgetAdjustmentRequestRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.budget.repo.SettlementRequestRepository;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicState;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class BudgetAdjustmentService {

    private static final String ROLE_GIANG_VIEN = "GIANG_VIEN";
    private static final String ROLE_NCKH = "NCKH";
    private static final Set<SettlementStatus> PENDING_SETTLEMENT_STATUSES =
            EnumSet.of(SettlementStatus.SUBMITTED, SettlementStatus.UNDER_REVIEW);

    private final DeTaiRepository deTaiRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final BudgetProposalRepository budgetProposalRepository;
    private final BudgetAdjustmentRequestRepository adjustmentRepository;
    private final SettlementRequestRepository settlementRequestRepository;
    private final AuditLogRepository auditLogRepository;
    private final EmailService emailService;
    private final BudgetMapper budgetMapper;

    @Transactional(readOnly = true)
    public List<BudgetAdjustmentSummary> listBudgetAdjustments(Long topicId, Long actorId) {
        DeTai topic = loadTopic(topicId);
        NguoiDung actor = loadUser(actorId);
        requireReadAccess(topic, actor);
        return adjustmentRepository.findByDeTai_IdOrderByRequestedAtDesc(topicId).stream()
                .map(budgetMapper::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public BudgetAdjustmentDetail getBudgetAdjustment(Long adjustmentId, Long actorId) {
        BudgetAdjustmentRequest entity = loadAdjustment(adjustmentId);
        NguoiDung actor = loadUser(actorId);
        requireReadAccess(entity.getDeTai(), actor);
        return budgetMapper.toDetail(entity);
    }

    public BudgetAdjustmentDetail createAdjustment(
            Long topicId, CreateAdjustmentRequest request, Long actorId) {
        DeTai topic = loadTopic(topicId);
        NguoiDung actor = loadUser(actorId);

        requireRole(actor, ROLE_GIANG_VIEN, "Chỉ giảng viên mới được tạo yêu cầu điều chỉnh dự toán.");
        requireOwner(topic, actorId);
        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw new BusinessException("ADJUSTMENT_NOT_ALLOWED",
                    "Không thể điều chỉnh dự toán ở trạng thái này.", HttpStatus.FORBIDDEN);
        }
        if (adjustmentRepository.existsByDeTai_IdAndStatus(topicId, BudgetAdjustmentStatus.PENDING)) {
            throw adjustmentConflict();
        }
        if (settlementRequestRepository.existsByDeTai_IdAndStatusIn(topicId, PENDING_SETTLEMENT_STATUSES)) {
            throw new BusinessException("SETTLEMENT_CONFLICT",
                    "Không thể điều chỉnh dự toán khi đã có hồ sơ quyết toán đang xử lý.",
                    HttpStatus.CONFLICT);
        }

        BudgetProposal proposal = loadCurrentProposal(topicId);
        if (request.getBasedOnProposalVersion() == null
                || !request.getBasedOnProposalVersion().equals(proposal.getVersion())) {
            throw optimisticConflict();
        }

        String reason = requireText(request.getReason(), "Lý do điều chỉnh là bắt buộc.");
        List<AdjustmentLineItemRequest> requestedLines = request.getLines();
        if (requestedLines == null || requestedLines.isEmpty()) {
            throw validation("Vui lòng thay đổi ít nhất một khoản chi.");
        }

        Map<Long, BudgetProposalItem> proposalItems = proposal.getItems().stream()
                .collect(Collectors.toMap(BudgetProposalItem::getId, Function.identity()));
        Set<Long> uniqueLineIds = new HashSet<>();
        List<BudgetAdjustmentItem> changedItems = new ArrayList<>();

        for (AdjustmentLineItemRequest line : requestedLines) {
            if (line == null || line.getBudgetLineItemId() == null
                    || !uniqueLineIds.add(line.getBudgetLineItemId())) {
                throw validation("Danh sách khoản chi điều chỉnh không hợp lệ hoặc bị trùng.");
            }
            BudgetProposalItem baseItem = proposalItems.get(line.getBudgetLineItemId());
            if (baseItem == null) {
                throw validation("Khoản chi không thuộc dự toán hiện hành.");
            }
            if (line.getNewAmount() == null || line.getNewAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw validation("Số tiền mới đề nghị không được âm.");
            }

            BigDecimal oldAmount = currentAmount(baseItem);
            BigDecimal newAmount = money(line.getNewAmount());
            if (oldAmount.compareTo(newAmount) == 0) continue;

            BudgetAdjustmentItem item = new BudgetAdjustmentItem();
            item.setLineItem(baseItem);
            item.setOldAmount(oldAmount);
            item.setNewAmount(newAmount);
            item.setJustification(trimToNull(line.getJustification()));
            changedItems.add(item);
        }

        if (changedItems.isEmpty()) {
            throw validation("Vui lòng thay đổi ít nhất một khoản chi.");
        }

        BudgetAdjustmentRequest entity = new BudgetAdjustmentRequest();
        entity.setDeTai(topic);
        entity.setBaseProposal(proposal);
        entity.setReason(reason);
        entity.setStatus(BudgetAdjustmentStatus.PENDING);
        entity.setRequestedBy(actor);
        changedItems.forEach(entity::addItem);

        try {
            adjustmentRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw adjustmentConflict();
        }

        recordAudit(topic, actor, "TAO_DIEU_CHINH_DU_TOAN",
                "adjustmentId=" + entity.getId() + ",baseProposalVersion=" + proposal.getVersion());
        notifyRole(ROLE_NCKH, topic, "QLNCKH - Yêu cầu điều chỉnh dự toán",
                "Chủ nhiệm " + actor.getHoTen() + " đề nghị điều chỉnh dự toán đề tài "
                        + topic.getMaSo() + ". Vui lòng xem xét và phê duyệt.");

        return budgetMapper.toDetail(entity);
    }

    public BudgetMessageResponse withdrawAdjustment(Long adjustmentId, Long actorId) {
        BudgetAdjustmentRequest entity = loadAdjustment(adjustmentId);
        NguoiDung actor = loadUser(actorId);
        requireRole(actor, ROLE_GIANG_VIEN, "Chỉ giảng viên mới được rút yêu cầu điều chỉnh.");
        requireOwner(entity.getDeTai(), actorId);
        requirePending(entity);

        entity.setStatus(BudgetAdjustmentStatus.WITHDRAWN);
        adjustmentRepository.saveAndFlush(entity);
        recordAudit(entity.getDeTai(), actor, "RUT_DIEU_CHINH_DU_TOAN",
                "adjustmentId=" + entity.getId());

        return new BudgetMessageResponse("Yêu cầu điều chỉnh đã được rút lại.");
    }

    public BudgetAdjustmentDetail reviewAdjustment(
            Long adjustmentId, ReviewAdjustmentRequest request, Long actorId) {
        BudgetAdjustmentRequest entity = loadAdjustment(adjustmentId);
        NguoiDung actor = loadUser(actorId);
        requireRole(actor, ROLE_NCKH, "Chỉ Phòng NCKH mới được duyệt yêu cầu điều chỉnh.");
        requirePending(entity);

        if (request.getDecision() == null) {
            throw validation("Quyết định xử lý là bắt buộc.");
        }

        String feedback = trimToNull(request.getFeedback());
        if (request.getDecision() == AdjustmentDecision.REJECTED) {
            if (feedback == null) {
                throw validation("Vui lòng nhập ý kiến phản hồi khi từ chối điều chỉnh dự toán.");
            }
            entity.setStatus(BudgetAdjustmentStatus.REJECTED);
            entity.setFeedback(feedback);
            markReviewed(entity, actor);
            adjustmentRepository.saveAndFlush(entity);
            recordAudit(entity.getDeTai(), actor, "TU_CHOI_DIEU_CHINH_DU_TOAN",
                    "adjustmentId=" + entity.getId() + ",feedback=" + feedback);
            notifyUser(entity.getDeTai().getChuNhiem(), entity.getDeTai(),
                    "QLNCKH - Từ chối điều chỉnh dự toán",
                    "Yêu cầu điều chỉnh dự toán đề tài " + entity.getDeTai().getMaSo()
                            + " bị từ chối. Lý do: " + feedback
                            + ". Dự toán hiện tại vẫn có hiệu lực.");
            return budgetMapper.toDetail(entity);
        }

        BudgetProposal baseProposal = entity.getBaseProposal();
        BudgetProposal currentProposal = loadCurrentProposal(entity.getDeTai().getId());
        if (!currentProposal.getId().equals(baseProposal.getId())
                || !currentProposal.getVersion().equals(baseProposal.getVersion())) {
            throw optimisticConflict();
        }

        Map<Long, BudgetAdjustmentItem> changes = entity.getItems().stream()
                .collect(Collectors.toMap(item -> item.getLineItem().getId(), Function.identity()));
        BigDecimal newTotal = baseProposal.getItems().stream()
                .map(item -> changes.containsKey(item.getId())
                        ? changes.get(item.getId()).getNewAmount()
                        : currentAmount(item))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        newTotal = money(newTotal);

        if (baseProposal.getTotalApproved() != null
                && newTotal.compareTo(baseProposal.getTotalApproved()) > 0) {
            throw new BusinessException("BUDGET_EXCEEDS_APPROVED",
                    "Tổng điều chỉnh vượt kinh phí được duyệt.", HttpStatus.BAD_REQUEST);
        }

        BudgetProposal newProposal = cloneProposal(baseProposal, changes, newTotal);
        try {
            budgetProposalRepository.saveAndFlush(newProposal);
        } catch (DataIntegrityViolationException ex) {
            throw optimisticConflict();
        }

        entity.setStatus(BudgetAdjustmentStatus.APPROVED);
        entity.setFeedback(feedback);
        entity.setNewProposalVersion(newProposal.getVersion());
        markReviewed(entity, actor);
        adjustmentRepository.saveAndFlush(entity);

        recordAudit(entity.getDeTai(), actor, "DUYET_DIEU_CHINH_DU_TOAN",
                "adjustmentId=" + entity.getId() + ",newProposalVersion=" + newProposal.getVersion());
        notifyUser(entity.getDeTai().getChuNhiem(), entity.getDeTai(),
                "QLNCKH - Duyệt điều chỉnh dự toán",
                "Yêu cầu điều chỉnh dự toán đề tài " + entity.getDeTai().getMaSo()
                        + " đã được phê duyệt. Dự toán mới (phiên bản " + newProposal.getVersion()
                        + ") có hiệu lực từ " + newProposal.getApprovedAt().toLocalDate() + ".");

        return budgetMapper.toDetail(entity);
    }

    private BudgetProposal cloneProposal(BudgetProposal base,
                                          Map<Long, BudgetAdjustmentItem> changes,
                                          BigDecimal newTotal) {
        BudgetProposal clone = new BudgetProposal();
        clone.setDeTai(base.getDeTai());
        clone.setBasedOnTemplateId(base.getBasedOnTemplateId());
        clone.setTotalProposed(newTotal);
        clone.setTotalApproved(base.getTotalApproved());
        clone.setStatus(BudgetProposalStatus.APPROVED);
        clone.setVersion(base.getVersion() + 1);
        clone.setApprovedAt(LocalDateTime.now());

        for (BudgetProposalItem oldItem : base.getItems()) {
            BudgetProposalItem item = new BudgetProposalItem();
            item.setTemplateItemCode(oldItem.getTemplateItemCode());
            item.setCategory(oldItem.getCategory());
            item.setItemName(oldItem.getItemName());
            item.setUnit(oldItem.getUnit());
            item.setQuantity(oldItem.getQuantity());
            item.setUnitPrice(oldItem.getUnitPrice());
            item.setCustom(oldItem.getCustom());
            item.setNote(oldItem.getNote());

            BudgetAdjustmentItem change = changes.get(oldItem.getId());
            BigDecimal amount = change == null ? currentAmount(oldItem) : change.getNewAmount();
            item.setProposedAmount(amount);
            item.setApprovedAmount(amount);
            clone.addItem(item);
        }
        return clone;
    }

    private void markReviewed(BudgetAdjustmentRequest entity, NguoiDung actor) {
        entity.setReviewedBy(actor);
        entity.setReviewedAt(LocalDateTime.now());
    }

    private BudgetProposal loadCurrentProposal(Long topicId) {
        return budgetProposalRepository
                .findFirstByDeTai_IdAndStatusOrderByVersionDesc(topicId, BudgetProposalStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Dự toán đã duyệt", "topicId", topicId));
    }

    private BudgetAdjustmentRequest loadAdjustment(Long id) {
        return adjustmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Yêu cầu điều chỉnh dự toán", "id", id));
    }

    private DeTai loadTopic(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private NguoiDung loadUser(Long id) {
        return nguoiDungRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", id));
    }

    private void requireReadAccess(DeTai topic, NguoiDung actor) {
        if (ROLE_NCKH.equals(actor.getVaiTro())) return;
        if (ROLE_GIANG_VIEN.equals(actor.getVaiTro())
                && topic.getChuNhiem() != null
                && actor.getId().equals(topic.getChuNhiem().getId())) return;
        throw new BusinessException("FORBIDDEN", "Bạn không có quyền truy cập dự toán này.",
                HttpStatus.FORBIDDEN);
    }

    private void requireRole(NguoiDung actor, String role, String message) {
        if (!role.equals(actor.getVaiTro())) {
            throw new BusinessException("FORBIDDEN", message, HttpStatus.FORBIDDEN);
        }
    }

    private void requireOwner(DeTai topic, Long actorId) {
        if (topic.getChuNhiem() == null || !actorId.equals(topic.getChuNhiem().getId())) {
            throw new BusinessException("FORBIDDEN", "Bạn không phải chủ nhiệm đề tài này.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private void requirePending(BudgetAdjustmentRequest entity) {
        if (entity.getStatus() != BudgetAdjustmentStatus.PENDING) {
            throw new BusinessException("ADJUSTMENT_NOT_PENDING",
                    "Yêu cầu điều chỉnh không còn ở trạng thái chờ duyệt.", HttpStatus.CONFLICT);
        }
    }

    private BigDecimal currentAmount(BudgetProposalItem item) {
        return money(item.getApprovedAmount() != null ? item.getApprovedAmount() : item.getProposedAmount());
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String requireText(String value, String message) {
        String normalized = trimToNull(value);
        if (normalized == null) throw validation(message);
        return normalized;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private BusinessException validation(String message) {
        return new BusinessException("VALIDATION_ERROR", message, HttpStatus.BAD_REQUEST);
    }

    private BusinessException adjustmentConflict() {
        return new BusinessException("ADJUSTMENT_CONFLICT",
                "Bạn đang có yêu cầu điều chỉnh chờ duyệt. Vui lòng chờ kết quả hoặc rút lại trước khi tạo mới.",
                HttpStatus.CONFLICT);
    }

    private BusinessException optimisticConflict() {
        return new BusinessException("OPTIMISTIC_LOCK_CONFLICT",
                "Dữ liệu đã được cập nhật bởi người dùng khác. Vui lòng tải lại trang và thử lại.",
                HttpStatus.CONFLICT);
    }

    private void recordAudit(DeTai topic, NguoiDung actor, String action, String meta) {
        auditLogRepository.save(AuditLog.builder()
                .deTai(topic)
                .actor(actor)
                .hanhDong(action)
                .trangThaiTruoc(topic.getStatus().name())
                .trangThaiSau(topic.getStatus().name())
                .severity("INFO")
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
}
