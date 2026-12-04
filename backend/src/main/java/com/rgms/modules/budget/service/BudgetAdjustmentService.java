package com.rgms.modules.budget.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.budget.dto.BudgetAdjustmentResponse;
import com.rgms.modules.budget.entity.*;
import com.rgms.modules.budget.repo.BudgetAdjustmentRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.detai.dto.TopicSummary;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Điều chỉnh dự toán (docs/specs/luong-1/gd-1-7b-dieu-chinh-du-toan.md).
 *
 * <ul>
 *   <li>Dự toán gốc = BudgetProposal version 1, tạo khi ký hợp đồng (tổng = kinh phí hợp đồng).</li>
 *   <li>F-GV-15: GUARD-1 Dang_Thuc_Hien, GUARD-2 chủ nhiệm, GUARD-3 1 yêu cầu PENDING, GUARD-5 ≥1 dòng thay đổi,
 *       optimistic lock theo version dự toán (ADR-004).</li>
 *   <li>F-NK-15: duyệt → version mới, tổng = tổng cũ + Σ(mới − cũ) của các dòng điều chỉnh.</li>
 *   <li>F-GV-16: rút yêu cầu PENDING.</li>
 * </ul>
 * GUARD-4 (không có hồ sơ quyết toán đang xử lý) thuộc Luồng 3 — bổ sung khi có bảng quyết toán (Stage 2).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BudgetAdjustmentService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BudgetAdjustmentRepository adjRepo;
    private final BudgetProposalRepository   proposalRepo;
    private final DeTaiRepository            deTaiRepo;
    private final AuditLogWriter             auditLogWriter;
    private final TopicNotifier              notifier;
    private final TopicAccessPolicy          topicAccessPolicy;

    @Transactional(readOnly = true)
    public List<BudgetAdjustmentResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);
        topicAccessPolicy.requireView(topic, actor);
        TopicSummary summary = TopicSummary.of(topic);
        return adjRepo.findByTopicIdOrderByCreatedAtDesc(topicId).stream()
                .map(a -> BudgetAdjustmentResponse.from(a, summary)).toList();
    }

    /** F-NK-15 — danh sách yêu cầu theo trạng thái (mặc định PENDING) cho Phòng NCKH. */
    @Transactional(readOnly = true)
    public List<BudgetAdjustmentResponse> listByStatus(AdjustmentStatus status) {
        return adjRepo.findByStatusOrderByCreatedAtAsc(status).stream()
                .map(a -> BudgetAdjustmentResponse.from(a, TopicSummary.of(findTopicOrThrow(a.getTopicId()))))
                .toList();
    }

    /** Dự toán gốc (version 1) khi ký hợp đồng — idempotent. */
    public void taoDuToanGoc(Long topicId, BigDecimal kinhPhi) {
        if (proposalRepo.findCurrentVersion(topicId) > 0) return;
        proposalRepo.save(BudgetProposal.builder()
                .topicId(topicId)
                .version(1)
                .totalAmount(kinhPhi == null ? BigDecimal.ZERO : kinhPhi)
                .build());
    }

    /** F-GV-15 — GV tạo yêu cầu điều chỉnh dự toán. */
    public BudgetAdjustmentResponse createAdjustment(
            Long topicId,
            Integer basedOnVersion,
            String reason,
            List<ItemDto> items,
            CustomUserDetails actor) {

        DeTai topic = findTopicOrThrow(topicId);

        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw BusinessException.conflict("Không thể điều chỉnh dự toán ở trạng thái này.");
        }
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo yêu cầu điều chỉnh.");
        }
        if (adjRepo.findByTopicIdAndStatus(topicId, AdjustmentStatus.PENDING).isPresent()) {
            throw BusinessException.conflict("Bạn đang có yêu cầu điều chỉnh chờ duyệt. "
                    + "Vui lòng chờ kết quả hoặc rút lại trước khi tạo mới.");
        }
        int currentVersion = proposalRepo.findCurrentVersion(topicId);
        if (currentVersion == 0) {
            throw BusinessException.conflict("Đề tài chưa có dự toán gốc (tạo khi ký hợp đồng).");
        }
        if (basedOnVersion == null || basedOnVersion != currentVersion) {
            throw new BusinessException("OPTIMISTIC_LOCK_CONFLICT",
                    "Dự toán đã thay đổi (phiên bản hiện tại " + currentVersion + "). Vui lòng tải lại trang và thử lại.",
                    HttpStatus.CONFLICT);
        }
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException("Lý do điều chỉnh là bắt buộc.", HttpStatus.BAD_REQUEST);
        }
        validateItems(items);

        BudgetAdjustmentRequest entity = new BudgetAdjustmentRequest();
        entity.setTopicId(topicId);
        entity.setBasedOnProposalVersion(basedOnVersion);
        entity.setReason(reason.trim());
        entity.setStatus(AdjustmentStatus.PENDING);
        for (ItemDto dto : items) {
            if (dto.oldAmount().compareTo(dto.newAmount()) == 0) continue; // chỉ lưu dòng có thay đổi
            BudgetAdjustmentItem item = new BudgetAdjustmentItem();
            item.setAdjustment(entity);
            item.setItemName(dto.itemName().trim());
            item.setOldAmount(dto.oldAmount());
            item.setNewAmount(dto.newAmount());
            entity.getItems().add(item);
        }
        adjRepo.save(entity);

        auditLogWriter.writeNoTransition(topic, actor.getId(), "TAO_DIEU_CHINH_DU_TOAN", AuditLogWriter.INFO,
                AuditLogWriter.meta("dieuChinhId", entity.getId(), "phienBanGoc", basedOnVersion,
                        "chenhLech", chenhLech(entity)));
        notifier.toRole(Roles.NCKH, topic, "QLNCKH - Đề nghị điều chỉnh dự toán",
                "Chủ nhiệm " + topic.getChuNhiem().getHoTen() + " đề nghị điều chỉnh dự toán đề tài ["
                        + topic.getMaSo() + "]. Vui lòng xem xét và phê duyệt.");
        return BudgetAdjustmentResponse.from(entity, TopicSummary.of(topic));
    }

    /** F-GV-16 — GV rút yêu cầu đang chờ duyệt. */
    public BudgetAdjustmentResponse withdrawAdjustment(Long adjId, CustomUserDetails actor) {
        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        DeTai topic = findTopicOrThrow(entity.getTopicId());
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được rút yêu cầu điều chỉnh.");
        }
        if (entity.getStatus() != AdjustmentStatus.PENDING) {
            throw BusinessException.conflict("Chỉ rút được yêu cầu đang chờ duyệt.");
        }
        entity.setStatus(AdjustmentStatus.WITHDRAWN);
        adjRepo.save(entity);
        auditLogWriter.writeNoTransition(topic, actor.getId(), "RUT_DIEU_CHINH_DU_TOAN", AuditLogWriter.INFO,
                AuditLogWriter.meta("dieuChinhId", entity.getId()));
        return BudgetAdjustmentResponse.from(entity, TopicSummary.of(topic));
    }

    /** F-NK-15 — NCKH duyệt/từ chối. */
    public BudgetAdjustmentResponse reviewAdjustment(
            Long adjId, boolean approved, String feedback, CustomUserDetails actor) {

        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        if (entity.getStatus() != AdjustmentStatus.PENDING) {
            throw BusinessException.conflict("Yêu cầu điều chỉnh này đã được xử lý.");
        }
        if (!approved && !StringUtils.hasText(feedback)) {
            throw new BusinessException("Vui lòng nhập lý do từ chối.", HttpStatus.BAD_REQUEST);
        }

        DeTai topic = findTopicOrThrow(entity.getTopicId());
        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());
        entity.setFeedback(StringUtils.hasText(feedback) ? feedback.trim() : null);

        if (approved) {
            if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
                throw BusinessException.conflict("Đề tài không còn ở trạng thái DANG_THUC_HIEN (hiện tại: "
                        + topic.getStatus() + ").");
            }
            BudgetProposal current = proposalRepo.findLatestByTopicId(entity.getTopicId())
                    .orElseThrow(() -> BusinessException.conflict("Đề tài chưa có dự toán gốc."));
            if (!current.getVersion().equals(entity.getBasedOnProposalVersion())) {
                throw new BusinessException("OPTIMISTIC_LOCK_CONFLICT",
                        "Dự toán đã thay đổi sau khi yêu cầu được tạo (phiên bản " + current.getVersion()
                                + "). Vui lòng từ chối để GV tạo lại theo dự toán mới.", HttpStatus.CONFLICT);
            }
            int newVersion = current.getVersion() + 1;
            BigDecimal newTotal = current.getTotalAmount().add(chenhLech(entity));

            entity.setStatus(AdjustmentStatus.APPROVED);
            adjRepo.save(entity);
            proposalRepo.save(BudgetProposal.builder()
                    .topicId(entity.getTopicId())
                    .version(newVersion)
                    .totalAmount(newTotal)
                    .adjustmentRequestId(entity.getId())
                    .build());

            auditLogWriter.writeNoTransition(topic, actor.getId(), "DUYET_DIEU_CHINH_DU_TOAN", AuditLogWriter.INFO,
                    AuditLogWriter.meta("dieuChinhId", entity.getId(), "phienBanMoi", newVersion,
                            "tongMoi", newTotal));
            notifier.toOwner(topic, "QLNCKH - Điều chỉnh dự toán được phê duyệt",
                    "Yêu cầu điều chỉnh dự toán đề tài [" + topic.getMaSo() + "] đã được phê duyệt. Dự toán mới "
                            + "(phiên bản " + newVersion + ") có hiệu lực từ " + LocalDate.now().format(DATE) + ".");
        } else {
            entity.setStatus(AdjustmentStatus.REJECTED);
            adjRepo.save(entity);
            auditLogWriter.writeNoTransition(topic, actor.getId(), "TU_CHOI_DIEU_CHINH_DU_TOAN", AuditLogWriter.INFO,
                    AuditLogWriter.meta("dieuChinhId", entity.getId(), "lyDo", entity.getFeedback()));
            notifier.toOwner(topic, "QLNCKH - Điều chỉnh dự toán bị từ chối",
                    "Yêu cầu điều chỉnh dự toán đề tài [" + topic.getMaSo() + "] bị từ chối. Lý do: "
                            + entity.getFeedback() + ". Dự toán hiện tại vẫn có hiệu lực.");
        }
        return BudgetAdjustmentResponse.from(entity, TopicSummary.of(topic));
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    /** GUARD-5 + kiểm tra dữ liệu dòng. */
    private static void validateItems(List<ItemDto> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException("Vui lòng thay đổi ít nhất một khoản chi.", HttpStatus.BAD_REQUEST);
        }
        boolean coThayDoi = false;
        for (ItemDto it : items) {
            if (it == null || !StringUtils.hasText(it.itemName()) || it.oldAmount() == null || it.newAmount() == null) {
                throw new BusinessException("Mỗi dòng điều chỉnh cần tên khoản chi, số tiền cũ và số tiền mới.",
                        HttpStatus.BAD_REQUEST);
            }
            if (it.oldAmount().signum() < 0 || it.newAmount().signum() < 0) {
                throw new BusinessException("Số tiền không được âm.", HttpStatus.BAD_REQUEST);
            }
            if (it.oldAmount().compareTo(it.newAmount()) != 0) coThayDoi = true;
        }
        if (!coThayDoi) {
            throw new BusinessException("Vui lòng thay đổi ít nhất một khoản chi.", HttpStatus.BAD_REQUEST);
        }
    }

    private static BigDecimal chenhLech(BudgetAdjustmentRequest adj) {
        return adj.getItems().stream()
                .map(i -> i.getNewAmount().subtract(i.getOldAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private BudgetAdjustmentRequest findAdjOrThrow(Long adjId) {
        return adjRepo.findById(adjId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu điều chỉnh #" + adjId + ".",
                        HttpStatus.NOT_FOUND));
    }

    /** Dòng điều chỉnh trong yêu cầu. */
    public record ItemDto(String itemName, BigDecimal oldAmount, BigDecimal newAmount) {}
}
