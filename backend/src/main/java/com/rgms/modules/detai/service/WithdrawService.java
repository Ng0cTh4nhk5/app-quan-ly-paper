package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * WithdrawService - Module 1D: Rut de tai.
 *
 * Khi NCKH APPROVED: chuyen topic.status -> DA_RUT + ghi AuditLog + gui email GV.
 * Q-02 (open): Neu co tam ung chua hoan tra can bao loi - cho phep tam thoi, cho BA xac nhan.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class WithdrawService {

    private final WithdrawRequestRepository withdrawRepo;
    private final DeTaiRepository           deTaiRepo;
    private final AuditLogRepository        auditLogRepo;
    private final NguoiDungRepository       nguoiDungRepo;
    private final EmailService              emailService;

    @Transactional(readOnly = true)
    public List<WithdrawRequest> listPending() {
        return withdrawRepo.findByStatusOrderByRequestedAtAsc(WithdrawStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<WithdrawRequest> listPending(WithdrawStatus status) {
        return withdrawRepo.findByStatusOrderByRequestedAtAsc(status);
    }

    /**
     * GV tao yeu cau rut de tai.
     * Guards: 404 -> 409(terminal) -> 403(ownership) -> 409(da co pending/approved)
     */
    public WithdrawRequest requestWithdraw(Long topicId, String reason, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);

        if (topic.getStatus().isTerminal())
            throw BusinessException.conflict("Khong the rut de tai o trang thai " + topic.getStatus() + ".");

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chi chu nhiem de tai moi duoc tao yeu cau rut de tai.");

        withdrawRepo.findByTopicId(topicId).ifPresent(existing -> {
            throw BusinessException.conflict(
                    "Da co yeu cau rut de tai (trang thai: " + existing.getStatus() + "). "
                    + "Moi de tai chi duoc tao 1 yeu cau rut.");
        });

        WithdrawRequest entity = new WithdrawRequest();
        entity.setTopicId(topicId);
        entity.setReason(reason);
        entity.setStatus(WithdrawStatus.PENDING);
        withdrawRepo.save(entity);

        // AuditLog
        writeAuditLog(topic, actor, "GV_TAO_YEU_CAU_RUT", null, null,
                reason != null ? "{\"reason\":\"" + reason + "\"}" : null);

        // Email NCKH
        emailService.guiEmail(
                "phong.nckh@rgms.edu.vn",
                "[RGMS] Yeu cau rut de tai moi - " + topic.getMaSo(),
                "generic",
                Map.of(
                        "title", "Yeu cau rut de tai moi",
                        "body", "De tai <b>" + topic.getTenDeTai() + "</b> co yeu cau rut. "
                              + "Ly do: " + (reason != null ? reason : "Khong co")
                )
        );

        return entity;
    }

    /**
     * NCKH duyet/tu choi yeu cau rut.
     * APPROVED -> DA_RUT (direct set).
     * Q-02: Neu co tam ung chua hoan tra - cho phep tam thoi, cho BA xac nhan.
     */
    public WithdrawRequest processWithdraw(Long withdrawId, boolean approved, String feedback, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chi P.NCKH moi duoc duyet yeu cau rut de tai.");

        WithdrawRequest entity = withdrawRepo.findById(withdrawId)
                .orElseThrow(() -> new BusinessException("Khong tim thay yeu cau rut #" + withdrawId + ".", HttpStatus.NOT_FOUND));

        if (!WithdrawStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Yeu cau rut nay da duoc xu ly (trang thai: " + entity.getStatus() + ").");

        if (!approved && (feedback == null || feedback.isBlank()))
            throw new BusinessException("Vui long nhap ly do tu choi yeu cau rut. (BR-14)");

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        DeTai topic = findTopicOrThrow(entity.getTopicId());

        if (approved) {
            entity.setStatus(WithdrawStatus.APPROVED);
            // Q-02: TODO - kiem tra tongTamUngDaGiaiNgan truoc khi approve (cho BA xac nhan)
            topic.setStatus(TopicState.DA_RUT);
            deTaiRepo.save(topic);

            writeAuditLog(topic, actor, "NCKH_DUYET_RUT_DE_TAI",
                    "DANG_THUC_HIEN", TopicState.DA_RUT.name(), null);

            String emailGv = topic.getChuNhiem() != null ? topic.getChuNhiem().getEmail() : null;
            emailService.guiEmail(
                    emailGv,
                    "[RGMS] Yeu cau rut de tai duoc chap thuan - " + topic.getMaSo(),
                    "generic",
                    Map.of(
                            "title", "Yeu cau rut de tai duoc chap thuan",
                            "body", "Yeu cau rut de tai <b>" + topic.getTenDeTai() + "</b> "
                                  + "da duoc P.NCKH chap thuan. De tai chuyen sang trang thai <b>Da Rut</b>."
                    )
            );
        } else {
            entity.setStatus(WithdrawStatus.REJECTED);
            entity.setFeedback(feedback);

            writeAuditLog(topic, actor, "NCKH_TU_CHOI_RUT_DE_TAI",
                    "PENDING", "REJECTED", "{\"feedback\":\"" + feedback + "\"}");

            String emailGv = topic.getChuNhiem() != null ? topic.getChuNhiem().getEmail() : null;
            emailService.guiEmail(
                    emailGv,
                    "[RGMS] Yeu cau rut de tai bi tu choi - " + topic.getMaSo(),
                    "generic",
                    Map.of(
                            "title", "Yeu cau rut de tai bi tu choi",
                            "body", "Yeu cau rut de tai <b>" + topic.getTenDeTai() + "</b> bi tu choi. "
                                  + "Ly do: " + feedback
                    )
            );
        }
        withdrawRepo.save(entity);
        return entity;
    }

    // -- Helpers --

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
}