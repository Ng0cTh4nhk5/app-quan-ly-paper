package com.rgms.modules.tamung.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.modules.tamung.dto.*;
import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import com.rgms.modules.tamung.repo.AdvanceRequestRepository;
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
 * AdvanceService — Nghiệp vụ tạm ứng kinh phí (Module 1A).
 *
 * Thứ tự guard BẮT BUỘC trong mọi method (từ 00-dev-guide.md):
 *   1. Tìm entity → 404
 *   2. Kiểm tra role → 403
 *   3. Kiểm tra status → 409 InvalidState
 *   4. Kiểm tra ownership → 403
 *   5. Business rule → 400 hoặc 409
 *   6. Mutation
 *   7. AuditLog (TODO: inject AuditLogService khi sẵn sàng)
 *   8. Notification (TODO: inject NotificationService khi sẵn sàng)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdvanceService {

    // Ty le tam ung toi da mac dinh neu chua co SystemConfig
    private static final BigDecimal DEFAULT_MAX_ADVANCE_RATE = new BigDecimal("0.70");

    private final AdvanceRequestRepository advanceRepo;
    private final DeTaiRepository          deTaiRepo;
    private final AuditLogRepository       auditLogRepo;
    private final NguoiDungRepository      nguoiDungRepo;
    private final EmailService             emailService;

    // ─── PUBLIC API ───────────────────────────────────────────────────────────

    /**
     * Lấy danh sách đề nghị tạm ứng của 1 đề tài.
     * Cả GV (chủ nhiệm) và KE_TOAN đều có thể xem.
     */
    @Transactional(readOnly = true)
    public List<AdvanceResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        // 1. Kiểm tra đề tài tồn tại
        DeTai topic = findTopicOrThrow(topicId);

        // 2. Kiểm tra quyền truy cập
        boolean isOwner = topic.getChuNhiem() != null
                && topic.getChuNhiem().getId().equals(actor.getId());
        boolean isKeToan = "KE_TOAN".equals(actor.getRole());
        if (!isOwner && !isKeToan) {
            throw BusinessException.forbidden("Bạn không có quyền xem danh sách tạm ứng của đề tài này.");
        }

        return advanceRepo.findByTopicIdOrderByCreatedAtDesc(topicId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * GV tạo đề nghị tạm ứng.
     *
     * Guards (theo thứ tự bắt buộc):
     *   1. 404 — topic không tồn tại
     *   2. 409 — status ≠ DANG_THUC_HIEN (sai trạng thái)
     *   3. 403 — actor không phải chủ nhiệm
     *   4. 409 — đang có đề nghị CHO_DUYET khác
     *   5. 400 — amount vượt hạn mức (70% kinh phí - đã giải ngân)
     */
    public AdvanceResponse createAdvance(Long topicId, CreateAdvanceRequest req, CustomUserDetails actor) {

        // ─── Guard 1: Topic tồn tại ──────────────────────────────────────────
        DeTai topic = findTopicOrThrow(topicId);

        // ─── Guard 2: Trạng thái đề tài ──────────────────────────────────────
        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus())) {
            throw BusinessException.conflict("Chỉ tạm ứng được khi đề tài đang thực hiện (DANG_THUC_HIEN). "
                    + "Trạng thái hiện tại: " + topic.getStatus());
        }

        // ─── Guard 3: Ownership ──────────────────────────────────────────────
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo đề nghị tạm ứng.");
        }

        // ─── Guard 4: Không có CHO_DUYET khác ────────────────────────────────
        advanceRepo.findByTopicIdAndStatus(topicId, AdvanceStatus.CHO_DUYET).ifPresent(existing -> {
            throw BusinessException.conflict(
                    "Đang có đề nghị tạm ứng đợt " + existing.getDotThu() + " chờ Kế toán duyệt. "
                    + "Vui lòng chờ kết quả trước khi tạo đề nghị mới.");
        });

        // ─── Guard 5: Hạn mức tạm ứng ────────────────────────────────────────
        BigDecimal kinhPhi = topic.getKinhPhi() != null ? topic.getKinhPhi() : BigDecimal.ZERO;
        BigDecimal maxAmount = kinhPhi.multiply(DEFAULT_MAX_ADVANCE_RATE);
        BigDecimal daGiaiNgan = topic.getTongTamUngDaGiaiNgan() != null
                ? topic.getTongTamUngDaGiaiNgan() : BigDecimal.ZERO;
        BigDecimal conLai = maxAmount.subtract(daGiaiNgan);

        if (req.amount().compareTo(conLai) > 0) {
            throw new BusinessException(
                    String.format("Số tiền tạm ứng vượt hạn mức. Hạn mức còn lại: %,.0f VNĐ "
                            + "(tối đa %d%% kinh phí hợp đồng, đã giải ngân %,.0f VNĐ).",
                            conLai, DEFAULT_MAX_ADVANCE_RATE.multiply(BigDecimal.valueOf(100)).intValue(),
                            daGiaiNgan));
        }

        // ─── Mutation ─────────────────────────────────────────────────────────
        int nextDot = advanceRepo.countByTopicId(topicId) + 1;
        AdvanceRequest entity = new AdvanceRequest();
        entity.setTopicId(topicId);
        entity.setDotThu(nextDot);
        entity.setAmount(req.amount());
        entity.setPurpose(req.purpose());
        entity.setStatus(AdvanceStatus.CHO_DUYET);
        advanceRepo.save(entity);

        // AuditLog
        writeAuditLog(topic, actor, "GV_TAO_TAM_UNG", null, null,
                "{\"amount\":" + req.amount() + ",\"dot\":" + nextDot + "}");

        // Email Ke toan
        emailService.guiEmail(
                "ke.toan@rgms.edu.vn",
                "[RGMS] De nghi tam ung moi can duyet - " + topic.getMaSo(),
                "generic",
                Map.of(
                        "title", "De nghi tam ung moi",
                        "body", "De tai <b>" + topic.getTenDeTai() + "</b> co de nghi tam ung dot "
                              + nextDot + " can duyet."
                )
        );

        return toResponse(entity);
    }

    /**
     * Kế toán duyệt/từ chối đề nghị tạm ứng.
     *
     * Guards (theo thứ tự bắt buộc):
     *   1. 404 — advance không tồn tại
     *   2. 403 — actor không phải KE_TOAN
     *   3. 409 — status ≠ CHO_DUYET (đã xử lý rồi)
     *   4. 400 — REJECTED mà không có feedback
     */
    public AdvanceResponse reviewAdvance(Long advanceId, ReviewAdvanceRequest req, CustomUserDetails actor) {

        // ─── Guard 1: Đề nghị tồn tại ────────────────────────────────────────
        AdvanceRequest entity = advanceRepo.findById(advanceId)
                .orElseThrow(() -> new BusinessException(
                        "Không tìm thấy đề nghị tạm ứng #" + advanceId + ".", HttpStatus.NOT_FOUND));

        // ─── Guard 2: Role ────────────────────────────────────────────────────
        if (!"KE_TOAN".equals(actor.getRole())) {
            throw BusinessException.forbidden("Chỉ Kế toán mới được duyệt đề nghị tạm ứng.");
        }

        // ─── Guard 3: Trạng thái ─────────────────────────────────────────────
        if (!AdvanceStatus.CHO_DUYET.equals(entity.getStatus())) {
            throw BusinessException.conflict("Đề nghị tạm ứng này đã được xử lý (trạng thái: "
                    + entity.getStatus() + ").");
        }

        // ─── Guard 4: Feedback bắt buộc khi REJECTED ─────────────────────────
        if (AdvanceDecision.REJECTED.equals(req.decision())
                && (req.feedback() == null || req.feedback().isBlank())) {
            throw new BusinessException("Vui lòng nhập lý do từ chối đề nghị tạm ứng.");
        }

        // ─── Mutation ─────────────────────────────────────────────────────────
        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        if (AdvanceDecision.APPROVED.equals(req.decision())) {
            entity.setStatus(AdvanceStatus.DA_GIAI_NGAN);
            // Cộng dồn vào tongTamUngDaGiaiNgan của đề tài
            DeTai topic = findTopicOrThrow(entity.getTopicId());
            BigDecimal current = topic.getTongTamUngDaGiaiNgan() != null
                    ? topic.getTongTamUngDaGiaiNgan() : BigDecimal.ZERO;
            topic.setTongTamUngDaGiaiNgan(current.add(entity.getAmount()));
            deTaiRepo.save(topic);
        } else {
            entity.setStatus(AdvanceStatus.BI_TU_CHOI);
            entity.setFeedback(req.feedback());
        }
        advanceRepo.save(entity);

        // AuditLog
        DeTai topicForLog = findTopicOrThrow(entity.getTopicId());
        String decision = AdvanceDecision.APPROVED.equals(req.decision()) ? "DA_GIAI_NGAN" : "BI_TU_CHOI";
        writeAuditLog(topicForLog, actor, "KE_TOAN_DUYET_TAM_UNG", "CHO_DUYET", decision,
                req.feedback() != null ? "{\"feedback\":\"" + req.feedback() + "\"}" : null);

        // Email GV
        String emailGv = topicForLog.getChuNhiem() != null ? topicForLog.getChuNhiem().getEmail() : null;
        String resultText = AdvanceDecision.APPROVED.equals(req.decision()) ? "duoc duyet" : "bi tu choi";
        emailService.guiEmail(
                emailGv,
                "[RGMS] De nghi tam ung " + resultText + " - " + topicForLog.getMaSo(),
                "generic",
                Map.of(
                        "title", "De nghi tam ung " + resultText,
                        "body", "De nghi tam ung dot " + entity.getDotThu()
                              + " cua de tai <b>" + topicForLog.getTenDeTai() + "</b> da " + resultText + "."
                              + (req.feedback() != null ? " Ly do: " + req.feedback() : "")
                )
        );

        return toResponse(entity);
    }

    // ─── PRIVATE HELPERS ──────────────────────────────────────────────────────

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
                .orElseThrow(() -> new BusinessException(
                        "Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private AdvanceResponse toResponse(AdvanceRequest e) {
        return new AdvanceResponse(
                e.getId(),
                e.getTopicId(),
                e.getDotThu(),
                e.getAmount(),
                e.getPurpose(),
                e.getStatus() != null ? e.getStatus().name() : null,
                e.getFeedback(),
                e.getReviewedByUserId() != null ? nguoiDungRepo.findById(e.getReviewedByUserId()).map(NguoiDung::getHoTen).orElse(null) : null,
                e.getReviewedAt(),
                e.getCreatedAt()
        );
    }
}
