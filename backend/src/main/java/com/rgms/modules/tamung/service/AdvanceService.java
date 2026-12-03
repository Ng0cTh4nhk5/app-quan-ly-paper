package com.rgms.modules.tamung.service;

import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.dto.TopicSummary;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.modules.tamung.dto.*;
import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import com.rgms.modules.tamung.repo.AdvanceRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
 *   7. AuditLog (AuditLogWriter — TAO_TAM_UNG / DUYET_TAM_UNG / TU_CHOI_TAM_UNG)
 *   8. Email (TopicNotifier, gửi sau commit)
 *
 * Hạn mức (F-GV-10 GUARD-3, BR-02/BR-05): đã giải ngân + đề nghị mới ≤ HopDong.tyLeTamUng × DeTai.kinhPhi.
 * DeTai.kinhPhi được ghi khi hai bên ký hợp đồng. Cộng dồn tong_tam_ung_da_giai_ngan được bảo vệ bởi
 * optimistic lock (@Version) của DeTai.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdvanceService {

    private final AdvanceRequestRepository advanceRepo;
    private final DeTaiRepository          deTaiRepo;
    private final HopDongRepository        hopDongRepo;
    private final NguoiDungRepository      nguoiDungRepo;
    private final AuditLogWriter           auditLogWriter;
    private final TopicNotifier            notifier;
    private final TopicAccessPolicy        topicAccessPolicy;

    // ─── PUBLIC API ───────────────────────────────────────────────────────────

    /**
     * Lấy danh sách đề nghị tạm ứng của 1 đề tài.
     * Cả GV (chủ nhiệm) và KE_TOAN đều có thể xem.
     */
    @Transactional(readOnly = true)
    public List<AdvanceResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        // 1. Kiểm tra đề tài tồn tại
        DeTai topic = findTopicOrThrow(topicId);

        // 2. Kiểm tra quyền xem (ma trận quyền #23: GV chủ nhiệm, NCKH, KE_TOAN, LANH_DAO)
        topicAccessPolicy.requireView(topic, actor);

        return advanceRepo.findByTopicIdOrderByCreatedAtDesc(topicId)
                .stream()
                .map(a -> toResponse(a, topic))
                .toList();
    }

    /** F-KT-01 — danh sách đề nghị theo trạng thái (mặc định CHO_DUYET) cho Kế toán. */
    @Transactional(readOnly = true)
    public List<AdvanceResponse> listByStatus(AdvanceStatus status) {
        return advanceRepo.findByStatusOrderByCreatedAtAsc(status).stream()
                .map(a -> toResponse(a, findTopicOrThrow(a.getTopicId())))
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

        // ─── Guard 5: Hạn mức tạm ứng (GUARD-3) ───────────────────────────────
        if (req.amount() == null || req.amount().signum() <= 0) {
            throw new BusinessException("Số tiền tạm ứng phải lớn hơn 0.");
        }
        BigDecimal conLai = hanMucConLai(topic);
        if (req.amount().compareTo(conLai) > 0) {
            throw new BusinessException(String.format(
                    "Số tiền tạm ứng vượt hạn mức. Hạn mức còn lại: %,.0f VNĐ.", conLai));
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

        auditLogWriter.writeNoTransition(topic, actor.getId(), "TAO_TAM_UNG", AuditLogWriter.INFO,
                AuditLogWriter.meta("tamUngId", entity.getId(), "dotThu", nextDot, "soTien", req.amount()));
        notifier.toRole(Roles.KE_TOAN, topic, "QLNCKH - Đề nghị tạm ứng mới",
                String.format("Đề tài [%s] có đề nghị tạm ứng mới: %,.0f VNĐ (Đợt %d).",
                        topic.getMaSo(), req.amount(), nextDot));

        return toResponse(entity, topic);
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
        if (!Roles.KE_TOAN.equals(actor.getRole())) {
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

        DeTai topic = findTopicOrThrow(entity.getTopicId());
        boolean approved = AdvanceDecision.APPROVED.equals(req.decision());
        if (approved) {
            // Đề tài có thể đã đổi trạng thái (rút/huỷ/treo) sau khi GV gửi đề nghị.
            if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
                throw BusinessException.conflict("Đề tài không còn ở trạng thái DANG_THUC_HIEN (hiện tại: "
                        + topic.getStatus() + "). Không thể giải ngân.");
            }
            if (entity.getAmount().compareTo(hanMucConLai(topic)) > 0) {
                throw BusinessException.conflict("Số tiền đề nghị vượt hạn mức tạm ứng còn lại của đề tài.");
            }
            entity.setStatus(AdvanceStatus.DA_GIAI_NGAN);
            BigDecimal current = topic.getTongTamUngDaGiaiNgan() != null
                    ? topic.getTongTamUngDaGiaiNgan() : BigDecimal.ZERO;
            topic.setTongTamUngDaGiaiNgan(current.add(entity.getAmount()));
            deTaiRepo.save(topic);
        } else {
            entity.setStatus(AdvanceStatus.BI_TU_CHOI);
            entity.setFeedback(req.feedback().trim());
        }
        advanceRepo.save(entity);

        if (approved) {
            auditLogWriter.writeNoTransition(topic, actor.getId(), "DUYET_TAM_UNG", AuditLogWriter.INFO,
                    AuditLogWriter.meta("tamUngId", entity.getId(), "dotThu", entity.getDotThu(),
                            "soTien", entity.getAmount(), "tongDaGiaiNgan", topic.getTongTamUngDaGiaiNgan()));
            notifier.toOwner(topic, "QLNCKH - Đề nghị tạm ứng được phê duyệt",
                    String.format("Đề nghị tạm ứng đợt %d đề tài [%s] đã được phê duyệt. Số tiền: %,.0f VNĐ.",
                            entity.getDotThu(), topic.getMaSo(), entity.getAmount()));
        } else {
            auditLogWriter.writeNoTransition(topic, actor.getId(), "TU_CHOI_TAM_UNG", AuditLogWriter.WARNING,
                    AuditLogWriter.meta("tamUngId", entity.getId(), "dotThu", entity.getDotThu(),
                            "lyDo", entity.getFeedback()));
            notifier.toOwner(topic, "QLNCKH - Đề nghị tạm ứng bị từ chối",
                    "Đề nghị tạm ứng đợt " + entity.getDotThu() + " đề tài [" + topic.getMaSo()
                            + "] bị từ chối. Lý do: " + entity.getFeedback());
        }

        return toResponse(entity, topic);
    }

    // ─── PRIVATE HELPERS ──────────────────────────────────────────────────────

    /** Hạn mức còn lại = HopDong.tyLeTamUng × DeTai.kinhPhi − đã giải ngân (không âm). */
    private BigDecimal hanMucConLai(DeTai topic) {
        HopDong hd = hopDongRepo.findByDeTaiId(topic.getId())
                .orElseThrow(() -> BusinessException.conflict("Đề tài chưa có hợp đồng — không thể tạm ứng."));
        BigDecimal kinhPhi = topic.getKinhPhi() != null ? topic.getKinhPhi() : hd.getKinhPhi();
        BigDecimal tyLe = hd.getTyLeTamUng() != null ? hd.getTyLeTamUng() : BigDecimal.ZERO;
        BigDecimal daGiaiNgan = topic.getTongTamUngDaGiaiNgan() != null
                ? topic.getTongTamUngDaGiaiNgan() : BigDecimal.ZERO;
        BigDecimal conLai = kinhPhi.multiply(tyLe).subtract(daGiaiNgan);
        return conLai.signum() < 0 ? BigDecimal.ZERO : conLai;
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException(
                        "Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private AdvanceResponse toResponse(AdvanceRequest e, DeTai topic) {
        HopDong hd = hopDongRepo.findByDeTaiId(topic.getId()).orElse(null);
        AdvanceResponse.HanMuc hanMuc = null;
        if (hd != null) {
            BigDecimal kinhPhi = topic.getKinhPhi() != null ? topic.getKinhPhi() : hd.getKinhPhi();
            BigDecimal daGiaiNgan = topic.getTongTamUngDaGiaiNgan() != null
                    ? topic.getTongTamUngDaGiaiNgan() : BigDecimal.ZERO;
            hanMuc = new AdvanceResponse.HanMuc(kinhPhi, hd.getTyLeTamUng(), daGiaiNgan, hanMucConLai(topic));
        }
        return new AdvanceResponse(
                e.getId(),
                e.getTopicId(),
                TopicSummary.of(topic),
                e.getDotThu(),
                e.getAmount(),
                e.getPurpose(),
                e.getStatus() != null ? e.getStatus().name() : null,
                e.getFeedback(),
                e.getReviewedByUserId() != null
                        ? nguoiDungRepo.findById(e.getReviewedByUserId()).map(NguoiDung::getHoTen).orElse(null)
                        : null,
                e.getReviewedAt(),
                e.getCreatedAt(),
                hanMuc
        );
    }
}
