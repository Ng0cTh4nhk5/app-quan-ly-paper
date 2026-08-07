package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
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

import java.util.Map;

/**
 * ResultReportService — Module 1C: Bao cao ket qua.
 *
 * Luong:
 *   1. GV nop bao cao ket qua (submitReport) -> set baoCaoDaNop = true, ghi AuditLog, notify NCKH.
 *   2. P.NCKH xac nhan du DK nghiem thu (confirmEligible) -> guard baoCaoDaNop -> CHO_NGHIEM_THU.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ResultReportService {

    private final DeTaiRepository     deTaiRepo;
    private final AuditLogRepository  auditLogRepo;
    private final NguoiDungRepository nguoiDungRepo;
    private final EmailService        emailService;

    /**
     * GV nop bao cao ket qua de tai.
     * Guards: 404 -> 409(status) -> 403(ownership)
     * Hanh dong: baoCaoDaNop = true, ghi AuditLog, gui email thong bao NCKH.
     */
    public DeTai submitReport(Long topicId, String reportNote, CustomUserDetails actor) {
        DeTai topic = findOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict(
                    "Chi nop bao cao duoc khi de tai dang thuc hien (DANG_THUC_HIEN). "
                    + "Trang thai hien tai: " + topic.getStatus());

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chi chu nhiem de tai moi duoc nop bao cao ket qua.");

        topic.setBaoCaoDaNop(true);
        deTaiRepo.save(topic);

        writeAuditLog(topic, actor, "GV_NOP_BAO_CAO",
                TopicState.DANG_THUC_HIEN.name(), TopicState.DANG_THUC_HIEN.name(),
                reportNote != null ? "{\"note\":\"" + reportNote + "\"}" : null);

        emailService.guiEmail(
                "phong.nckh@rgms.edu.vn",
                "[RGMS] De tai da nop bao cao ket qua - " + topic.getMaSo(),
                "generic",
                Map.of(
                        "title", "Bao cao ket qua da duoc nop",
                        "body", "De tai <b>" + topic.getTenDeTai() + "</b> (" + topic.getMaSo() + ") "
                              + "da nop bao cao ket qua. Vui long vao he thong de xac nhan du dieu kien nghiem thu."
                )
        );

        return topic;
    }

    /**
     * P.NCKH xac nhan de tai du dieu kien nghiem thu.
     * Guards: 404 -> 403(role) -> 409(baoCaoDaNop) -> 409(status)
     * Hanh dong: topic -> CHO_NGHIEM_THU, ghi AuditLog, gui email GV.
     */
    public DeTai confirmEligible(Long topicId, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chi P.NCKH moi duoc xac nhan du dieu kien nghiem thu.");

        DeTai topic = findOrThrow(topicId);

        if (Boolean.FALSE.equals(topic.getBaoCaoDaNop()))
            throw BusinessException.conflict(
                    "De tai chua co bao cao ket qua. GV can nop bao cao truoc khi xac nhan du DK NT.");

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict(
                    "De tai phai o trang thai DANG_THUC_HIEN de xac nhan du DK nghiem thu. "
                    + "Trang thai hien tai: " + topic.getStatus());

        String trangThaiTruoc = topic.getStatus().name();
        topic.setStatus(TopicState.CHO_NGHIEM_THU);
        deTaiRepo.save(topic);

        writeAuditLog(topic, actor, "NCKH_XAC_NHAN_DU_DK_NT",
                trangThaiTruoc, TopicState.CHO_NGHIEM_THU.name(), null);

        String emailGv = topic.getChuNhiem() != null ? topic.getChuNhiem().getEmail() : null;
        emailService.guiEmail(
                emailGv,
                "[RGMS] De tai du dieu kien nghiem thu - " + topic.getMaSo(),
                "generic",
                Map.of(
                        "title", "De tai du dieu kien nghiem thu",
                        "body", "De tai <b>" + topic.getTenDeTai() + "</b> da duoc P.NCKH xac nhan "
                              + "du dieu kien nghiem thu va chuyen sang trang thai <b>Cho Nghiem Thu</b>."
                )
        );

        return topic;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void writeAuditLog(DeTai topic, CustomUserDetails actor,
                               String hanhDong, String truoc, String sau, String meta) {
        NguoiDung actorEntity = nguoiDungRepo.findById(actor.getId()).orElse(null);
        if (actorEntity == null) {
            log.warn("writeAuditLog: Khong tim thay NguoiDung id={}, bo qua ghi log.", actor.getId());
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

    private DeTai findOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException(
                        "Khong tim thay de tai #" + topicId + ".", HttpStatus.NOT_FOUND));
    }
}
