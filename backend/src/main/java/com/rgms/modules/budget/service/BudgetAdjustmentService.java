package com.rgms.modules.budget.service;

import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.exception.BusinessException;
import com.rgms.modules.budget.entity.*;
import com.rgms.modules.budget.repo.BudgetAdjustmentRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * BudgetAdjustmentService - Module 1E: Dieu chinh du toan.
 *
 * Optimistic Locking (ADR-004):
 *   - GV gui basedOnVersion khi tao.
 *   - Service so voi version hien tai cua BudgetProposal.
 *   - Neu khong khop -> 409 CONFLICT (version stale).
 *   - Khi APPROVED: tao BudgetProposal version moi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class BudgetAdjustmentService {

    private final BudgetAdjustmentRepository adjRepo;
    private final BudgetProposalRepository   proposalRepo;
    private final DeTaiRepository            deTaiRepo;
    private final AuditLogRepository         auditLogRepo;
    private final NguoiDungRepository        nguoiDungRepo;
    private final EmailService               emailService;
    private final TopicAccessPolicy topicAccessPolicy;

    @Transactional(readOnly = true)
    public List<BudgetAdjustmentRequest> listByTopic(Long topicId, CustomUserDetails actor) {
        topicAccessPolicy.requireView(findTopicOrThrow(topicId), actor);
        return adjRepo.findByTopicIdOrderByCreatedAtDesc(topicId);
    }

    /**
     * GV tao yeu cau dieu chinh du toan.
     * Guards: 404 -> 409(status) -> 403(ownership) -> 409(pending) -> 409(OL stale version)
     */
    public BudgetAdjustmentRequest createAdjustment(
            Long topicId,
            Integer basedOnVersion,
            String reason,
            List<ItemDto> items,
            CustomUserDetails actor) {

        DeTai topic = findTopicOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict("Chi dieu chinh du toan duoc khi de tai dang thuc hien.");

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chi chu nhiem de tai moi duoc tao yeu cau dieu chinh.");

        adjRepo.findByTopicIdAndStatus(topicId, AdjustmentStatus.PENDING).ifPresent(e -> {
            throw BusinessException.conflict("Dang co yeu cau dieu chinh du toan cho P.NCKH duyet.");
        });

        // Optimistic Locking check (ADR-004)
        int currentVersion = proposalRepo.findCurrentVersion(topicId);
        if (basedOnVersion == null || !basedOnVersion.equals(currentVersion))
            throw BusinessException.conflict(
                    "Du toan da thay doi (version " + currentVersion + " != " + basedOnVersion + "). "
                    + "Vui long tai lai trang va thu lai.");

        if (items == null || items.isEmpty())
            throw new BusinessException("Yeu cau dieu chinh phai co it nhat 1 muc thay doi.", HttpStatus.BAD_REQUEST);

        BudgetAdjustmentRequest entity = new BudgetAdjustmentRequest();
        entity.setTopicId(topicId);
        entity.setBasedOnProposalVersion(basedOnVersion);
        entity.setReason(reason);
        entity.setStatus(AdjustmentStatus.PENDING);

        for (ItemDto dto : items) {
            BudgetAdjustmentItem item = new BudgetAdjustmentItem();
            item.setAdjustment(entity);
            item.setItemName(dto.itemName());
            item.setOldAmount(dto.oldAmount());
            item.setNewAmount(dto.newAmount());
            entity.getItems().add(item);
        }
        adjRepo.save(entity);

        // AuditLog
        writeAuditLog(topic, actor, "GV_TAO_DIEU_CHINH_DU_TOAN",
                null, null, "{\"adjId\":" + entity.getId() + ",\"version\":" + basedOnVersion + "}");

        // Email NCKH
        emailService.guiEmail(
                "phong.nckh@rgms.edu.vn",
                "[RGMS] Yeu cau dieu chinh du toan moi - " + topic.getMaSo(),
                "generic",
                Map.of(
                        "title", "Yeu cau dieu chinh du toan",
                        "body", "De tai <b>" + topic.getTenDeTai() + "</b> co yeu cau dieu chinh du toan moi can duyet."
                )
        );

        return entity;
    }

    /** GV rut yeu cau dieu chinh (khi chua duoc duyet) */
    public BudgetAdjustmentRequest withdrawAdjustment(Long adjId, CustomUserDetails actor) {
        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        if (!AdjustmentStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Chi rut duoc yeu cau dang o trang thai cho duyet.");

        DeTai topic = findTopicOrThrow(entity.getTopicId());
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chi chu nhiem de tai moi duoc rut yeu cau dieu chinh.");

        entity.setStatus(AdjustmentStatus.WITHDRAWN);
        adjRepo.save(entity);
        return entity;
    }

    /** NCKH duyet/tu choi dieu chinh du toan */
    public BudgetAdjustmentRequest reviewAdjustment(
            Long adjId, boolean approved, String feedback, CustomUserDetails actor) {

        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chi P.NCKH moi duoc duyet dieu chinh du toan.");

        BudgetAdjustmentRequest entity = findAdjOrThrow(adjId);
        if (!AdjustmentStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Yeu cau dieu chinh nay da duoc xu ly.");

        if (!approved && (feedback == null || feedback.isBlank()))
            throw new BusinessException("Vui long nhap ly do tu choi. (BR-14)", HttpStatus.BAD_REQUEST);

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());
        DeTai topic = findTopicOrThrow(entity.getTopicId());

        if (approved) {
            entity.setStatus(AdjustmentStatus.APPROVED);

            // Tao BudgetProposal version moi (Optimistic Locking - ADR-004)
            int newVersion = proposalRepo.findCurrentVersion(entity.getTopicId()) + 1;
            BigDecimal newTotal = entity.getItems().stream()
                    .map(BudgetAdjustmentItem::getNewAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            proposalRepo.save(BudgetProposal.builder()
                    .topicId(entity.getTopicId())
                    .version(newVersion)
                    .totalAmount(newTotal)
                    .adjustmentRequestId(entity.getId())
                    .build());

            writeAuditLog(topic, actor, "NCKH_DUYET_DIEU_CHINH",
                    null, null, "{\"adjId\":" + adjId + ",\"newVersion\":" + newVersion + "}");

            // Email GV
            String emailGv = topic.getChuNhiem() != null ? topic.getChuNhiem().getEmail() : null;
            emailService.guiEmail(emailGv,
                    "[RGMS] Yeu cau dieu chinh du toan duoc duyet - " + topic.getMaSo(),
                    "generic",
                    Map.of("title", "Dieu chinh du toan duoc duyet",
                           "body", "Yeu cau dieu chinh du toan cua de tai <b>" + topic.getTenDeTai()
                                   + "</b> da duoc P.NCKH duyet. Version du toan moi: " + newVersion + "."));
        } else {
            entity.setStatus(AdjustmentStatus.REJECTED);
            entity.setFeedback(feedback);

            writeAuditLog(topic, actor, "NCKH_TU_CHOI_DIEU_CHINH",
                    null, null, "{\"adjId\":" + adjId + ",\"feedback\":\"" + feedback + "\"}");

            String emailGv = topic.getChuNhiem() != null ? topic.getChuNhiem().getEmail() : null;
            emailService.guiEmail(emailGv,
                    "[RGMS] Yeu cau dieu chinh du toan bi tu choi - " + topic.getMaSo(),
                    "generic",
                    Map.of("title", "Dieu chinh du toan bi tu choi",
                           "body", "Yeu cau dieu chinh du toan cua de tai <b>" + topic.getTenDeTai()
                                   + "</b> bi tu choi. Ly do: " + feedback));
        }
        adjRepo.save(entity);
        return entity;
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private void writeAuditLog(DeTai topic, CustomUserDetails actor,
                               String hanhDong, String truoc, String sau, String meta) {
        NguoiDung actorEntity = nguoiDungRepo.findById(actor.getId()).orElse(null);
        if (actorEntity == null) {
            log.warn("writeAuditLog: Khong tim thay NguoiDung id={}", actor.getId());
            return;
        }
        auditLogRepo.save(AuditLog.builder()
                .deTai(topic)
                .actor(actorEntity)
                .hanhDong(hanhDong)
                .trangThaiTruoc(truoc)
                .trangThaiSau(sau)
                .meta(meta)
                .build());
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Khong tim thay de tai #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private BudgetAdjustmentRequest findAdjOrThrow(Long adjId) {
        return adjRepo.findById(adjId)
                .orElseThrow(() -> new BusinessException("Khong tim thay yeu cau dieu chinh #" + adjId + ".", HttpStatus.NOT_FOUND));
    }

    /** DTO noi bo - item trong yeu cau dieu chinh */
    public record ItemDto(String itemName, BigDecimal oldAmount, BigDecimal newAmount) {}
}
