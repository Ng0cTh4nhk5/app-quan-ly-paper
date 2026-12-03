package com.rgms.modules.giahan.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.dto.TopicSummary;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import com.rgms.modules.giahan.repo.ExtensionRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Gia hạn thực hiện (docs/specs/luong-1/gd-1-7-thuc-hien.md — Quy trình con B).
 *
 * <ul>
 *   <li>F-GV-11: chủ nhiệm đề nghị gia hạn (Dang_Thuc_Hien, hạn mới > hạn hiện tại, 1 đề nghị chờ duyệt).</li>
 *   <li>F-NK-12: NCKH duyệt → cập nhật ngày kết thúc của CẢ HopDong và DeTai (BR-13); từ chối cần lý do.</li>
 *   <li>F-NK-13: gia hạn hàng loạt mọi đề tài Dang_Thuc_Hien (bất khả kháng), AuditLog WARNING.</li>
 * </ul>
 * Hạn hiện tại = DeTai.ngayKetThuc (ghi khi ký HĐ), thiếu thì lấy HopDong.ngayKetThuc.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ExtensionService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExtensionRequestRepository extRepo;
    private final DeTaiRepository            deTaiRepo;
    private final HopDongRepository          hopDongRepo;
    private final AuditLogWriter             auditLogWriter;
    private final TopicNotifier              notifier;
    private final TopicAccessPolicy          topicAccessPolicy;

    @Transactional(readOnly = true)
    public List<ExtensionResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);
        topicAccessPolicy.requireView(topic, actor);
        return extRepo.findByTopicIdOrderByRequestedAtDesc(topicId)
                .stream().map(e -> toResponse(e, topic)).toList();
    }

    /** F-NK-12 — danh sách đề nghị theo trạng thái (mặc định PENDING) cho Phòng NCKH. */
    @Transactional(readOnly = true)
    public List<ExtensionResponse> listByStatus(ExtensionStatus status) {
        return extRepo.findByStatusOrderByRequestedAtAsc(status)
                .stream().map(e -> toResponse(e, findTopicOrThrow(e.getTopicId()))).toList();
    }

    /** F-GV-11 — Guards: 404 → 409(status) → 403(owner) → 409(pending) → 400(date). */
    public ExtensionResponse createExtension(Long topicId, CreateExtensionRequest req, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);

        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw BusinessException.conflict("Chỉ gia hạn được khi đề tài đang thực hiện (DANG_THUC_HIEN).");
        }
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo đề nghị gia hạn.");
        }
        if (extRepo.findByTopicIdAndStatus(topicId, ExtensionStatus.PENDING).isPresent()) {
            throw BusinessException.conflict("Đang có yêu cầu gia hạn chờ P.NCKH duyệt.");
        }

        LocalDate hanHienTai = hanHienTai(topic);
        requireAfter(req.proposedEndDate(), hanHienTai, "Ngày gia hạn đề xuất");

        ExtensionRequest entity = new ExtensionRequest();
        entity.setTopicId(topicId);
        entity.setProposedEndDate(req.proposedEndDate());
        entity.setPreviousEndDate(hanHienTai);
        entity.setReason(req.reason().trim());
        entity.setStatus(ExtensionStatus.PENDING);
        extRepo.save(entity);

        auditLogWriter.writeNoTransition(topic, actor.getId(), "TAO_GIA_HAN", AuditLogWriter.INFO,
                AuditLogWriter.meta("giaHanId", entity.getId(), "hanCu", hanHienTai,
                        "hanDeXuat", req.proposedEndDate(), "lyDo", entity.getReason()));
        notifier.toRole(Roles.NCKH, topic, "QLNCKH - Đề nghị gia hạn",
                "Giảng viên " + topic.getChuNhiem().getHoTen() + " đề nghị gia hạn đề tài [" + topic.getMaSo()
                        + "]. Hạn hoàn thành cũ: " + fmt(hanHienTai) + " → Hạn hoàn thành mới đề xuất: "
                        + fmt(req.proposedEndDate()) + ". Lý do: " + entity.getReason());
        return toResponse(entity, topic);
    }

    /** F-NK-12 — NCKH duyệt/từ chối gia hạn. */
    public ExtensionResponse reviewExtension(Long extId, ReviewExtensionRequest req, CustomUserDetails actor) {
        ExtensionRequest entity = extRepo.findById(extId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu gia hạn #" + extId + ".",
                        HttpStatus.NOT_FOUND));
        if (entity.getStatus() != ExtensionStatus.PENDING) {
            throw BusinessException.conflict("Yêu cầu gia hạn này đã được xử lý.");
        }
        boolean approved = ExtensionDecision.APPROVED.equals(req.decision());
        if (!approved && (req.feedback() == null || req.feedback().isBlank())) {
            throw new BusinessException("Vui lòng nhập lý do từ chối gia hạn.");
        }

        DeTai topic = findTopicOrThrow(entity.getTopicId());
        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        if (approved) {
            // Đề tài có thể đã đổi trạng thái (rút/huỷ/treo/nghiệm thu) sau khi GV gửi đề nghị.
            if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
                throw BusinessException.conflict("Đề tài không còn ở trạng thái DANG_THUC_HIEN (hiện tại: "
                        + topic.getStatus() + "). Không thể duyệt gia hạn.");
            }
            LocalDate newEndDate = req.approvedEndDate() != null ? req.approvedEndDate() : entity.getProposedEndDate();
            requireAfter(newEndDate, hanHienTai(topic), "Hạn hoàn thành chính thức");

            entity.setStatus(ExtensionStatus.APPROVED);
            entity.setApprovedEndDate(newEndDate);
            entity.setFeedback(req.feedback() == null || req.feedback().isBlank() ? null : req.feedback().trim());
            capNhatNgayKetThuc(topic, newEndDate);
        } else {
            entity.setStatus(ExtensionStatus.REJECTED);
            entity.setFeedback(req.feedback().trim());
        }
        extRepo.save(entity);

        if (approved) {
            auditLogWriter.writeNoTransition(topic, actor.getId(), "DUYET_GIA_HAN", AuditLogWriter.INFO,
                    AuditLogWriter.meta("giaHanId", entity.getId(), "hanCu", entity.getPreviousEndDate(),
                            "hanMoi", entity.getApprovedEndDate()));
            notifier.toOwner(topic, "QLNCKH - Đề nghị gia hạn được phê duyệt",
                    "Đề nghị gia hạn đề tài [" + topic.getMaSo() + "] đã được phê duyệt. Hạn hoàn thành mới: "
                            + fmt(entity.getApprovedEndDate()) + ".");
        } else {
            auditLogWriter.writeNoTransition(topic, actor.getId(), "TU_CHOI_GIA_HAN", AuditLogWriter.INFO,
                    AuditLogWriter.meta("giaHanId", entity.getId(), "lyDo", entity.getFeedback()));
            notifier.toOwner(topic, "QLNCKH - Đề nghị gia hạn bị từ chối",
                    "Đề nghị gia hạn đề tài [" + topic.getMaSo() + "] bị từ chối. Lý do: " + entity.getFeedback());
        }
        return toResponse(entity, topic);
    }

    /** F-NK-13 — cộng thêm số ngày cho mọi đề tài Dang_Thuc_Hien (DeTai + HopDong). */
    public int bulkExtend(BulkExtendRequest req, CustomUserDetails actor) {
        List<DeTai> dangThucHien = deTaiRepo.findAllByStatus(TopicState.DANG_THUC_HIEN);
        List<Long> affected = new ArrayList<>();
        for (DeTai topic : dangThucHien) {
            LocalDate hanCu = hanHienTai(topic);
            if (hanCu == null) {
                continue; // dữ liệu thiếu hạn — không thể cộng, bỏ qua thay vì NPE
            }
            LocalDate hanMoi = hanCu.plusDays(req.additionalDays());
            capNhatNgayKetThuc(topic, hanMoi);
            affected.add(topic.getId());
            notifier.toOwner(topic, "QLNCKH - Đề tài được gia hạn",
                    "Đề tài [" + topic.getMaSo() + "] được Phòng NCKH gia hạn thêm " + req.additionalDays()
                            + " ngày. Hạn hoàn thành mới: " + fmt(hanMoi) + ". Lý do: " + req.reason().trim());
        }
        // Một bản ghi cấp hệ thống, lưu số lượng + danh sách đề tài bị ảnh hưởng (spec F-NK-13 #3).
        auditLogWriter.write(null, actor.getId(), "GIA_HAN_HANG_LOAT", AuditLogWriter.WARNING, null, null,
                AuditLogWriter.meta("soNgay", req.additionalDays(), "lyDo", req.reason().trim(),
                        "soDeTai", affected.size(), "deTaiIds", affected));
        return affected.size();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private LocalDate hanHienTai(DeTai topic) {
        if (topic.getNgayKetThuc() != null) return topic.getNgayKetThuc();
        return hopDongRepo.findByDeTaiId(topic.getId()).map(HopDong::getNgayKetThuc).orElse(null);
    }

    /** BR-13: ngày kết thúc của đề tài và hợp đồng luôn đi cùng nhau. */
    private void capNhatNgayKetThuc(DeTai topic, LocalDate newEndDate) {
        topic.setNgayKetThuc(newEndDate);
        deTaiRepo.save(topic);
        hopDongRepo.findByDeTaiId(topic.getId()).ifPresent(hd -> {
            hd.setNgayKetThuc(newEndDate);
            hopDongRepo.save(hd);
        });
    }

    private static void requireAfter(LocalDate value, LocalDate current, String label) {
        if (value == null) {
            throw new BusinessException(label + " là bắt buộc.");
        }
        if (current != null && !value.isAfter(current)) {
            throw new BusinessException(label + " phải sau ngày kết thúc hiện tại (" + fmt(current) + ").");
        }
    }

    private static String fmt(LocalDate d) {
        return d == null ? "(chưa có)" : d.format(DATE);
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private ExtensionResponse toResponse(ExtensionRequest e, DeTai topic) {
        return new ExtensionResponse(
                e.getId(), e.getTopicId(), TopicSummary.of(topic),
                e.getProposedEndDate(), e.getApprovedEndDate(), e.getPreviousEndDate(),
                e.getReason(), e.getFeedback(),
                e.getStatus() != null ? e.getStatus().name() : null,
                e.getRequestedAt(), e.getReviewedAt()
        );
    }
}
