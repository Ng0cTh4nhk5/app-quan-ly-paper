package com.rgms.modules.giahan.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import com.rgms.modules.giahan.repo.ExtensionRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ExtensionService — Nghiệp vụ gia hạn thực hiện (Module 1B).
 *
 * ⚠️ Q-01 (open question): Nếu NCKH duyệt approvedEndDate < proposedEndDate GV xin,
 * có hợp lệ không? Tạm thời cho phép — để TODO và hỏi BA.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ExtensionService {

    private final ExtensionRequestRepository extRepo;
    private final DeTaiRepository deTaiRepo;
    private final HopDongRepository hopDongRepo;

    @Transactional(readOnly = true)
    public List<ExtensionResponse> listByTopic(Long topicId, CustomUserDetails actor) {
        findTopicOrThrow(topicId); // 404 check
        return extRepo.findByTopicIdOrderByRequestedAtDesc(topicId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ExtensionResponse> listPending() {
        return extRepo.findByStatusOrderByRequestedAtAsc(ExtensionStatus.PENDING)
                .stream().map(this::toResponse).toList();
    }

    /**
     * GV tạo đề nghị gia hạn.
     * Guards: 404 → 409(status) → 403(ownership) → 409(pending) → 400(date)
     */
    public ExtensionResponse createExtension(Long topicId, CreateExtensionRequest req, CustomUserDetails actor) {
        DeTai topic = findTopicOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict("Chỉ gia hạn được khi đề tài đang thực hiện (DANG_THUC_HIEN).");

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được tạo đề nghị gia hạn.");

        extRepo.findByTopicIdAndStatus(topicId, ExtensionStatus.PENDING).ifPresent(e -> {
            throw BusinessException.conflict("Đang có yêu cầu gia hạn chờ P.NCKH duyệt.");
        });

        // Validate ngày đề xuất > ngày kết thúc hiện tại trong hợp đồng
        HopDong hopDong = hopDongRepo.findByDeTaiId(topicId).orElse(null);
        if (hopDong != null && req.proposedEndDate() != null
                && !req.proposedEndDate().isAfter(hopDong.getNgayKetThuc())) {
            throw new BusinessException("Ngày gia hạn đề xuất phải sau ngày kết thúc hiện tại ("
                    + hopDong.getNgayKetThuc() + ").");
        }

        ExtensionRequest entity = new ExtensionRequest();
        entity.setTopicId(topicId);
        entity.setProposedEndDate(req.proposedEndDate());
        entity.setPreviousEndDate(hopDong != null ? hopDong.getNgayKetThuc() : null);
        entity.setReason(req.reason());
        entity.setStatus(ExtensionStatus.PENDING);
        extRepo.save(entity);

        // TODO: notification.notifyNckhNewExtension(topic, entity)
        // TODO: auditLog

        return toResponse(entity);
    }

    /**
     * NCKH duyệt/từ chối gia hạn.
     * APPROVED: cập nhật hop_dong.ngay_ket_thuc = approvedEndDate.
     * ⚠️ Q-01: approvedEndDate < proposedEndDate hiện đang được cho phép — cần xác nhận BA.
     */
    public ExtensionResponse reviewExtension(Long extId, ReviewExtensionRequest req, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chỉ P.NCKH mới được duyệt gia hạn.");

        ExtensionRequest entity = extRepo.findById(extId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu gia hạn #" + extId + ".", HttpStatus.NOT_FOUND));

        if (!ExtensionStatus.PENDING.equals(entity.getStatus()))
            throw BusinessException.conflict("Yêu cầu gia hạn này đã được xử lý.");

        if (ExtensionDecision.REJECTED.equals(req.decision())
                && (req.feedback() == null || req.feedback().isBlank()))
            throw new BusinessException("Vui lòng nhập lý do từ chối gia hạn. (BR-14)");

        entity.setReviewedByUserId(actor.getId());
        entity.setReviewedAt(LocalDateTime.now());

        if (ExtensionDecision.APPROVED.equals(req.decision())) {
            LocalDate newEndDate = req.approvedEndDate() != null
                    ? req.approvedEndDate() : entity.getProposedEndDate();
            entity.setStatus(ExtensionStatus.APPROVED);
            entity.setApprovedEndDate(newEndDate);

            // Cập nhật hop_dong.ngay_ket_thuc
            hopDongRepo.findByDeTaiId(entity.getTopicId()).ifPresent(hd -> {
                hd.setNgayKetThuc(newEndDate);
                hopDongRepo.save(hd);
            });
        } else {
            entity.setStatus(ExtensionStatus.REJECTED);
            entity.setFeedback(req.feedback());
        }
        extRepo.save(entity);

        // TODO: notification.notifyGvExtensionResult(entity)
        return toResponse(entity);
    }

    /**
     * NCKH gia hạn hàng loạt — cộng additionalDays cho tất cả đề tài DANG_THUC_HIEN.
     */
    public int bulkExtend(BulkExtendRequest req, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chỉ P.NCKH mới được gia hạn hàng loạt.");

        List<DeTai> dangThucHien = deTaiRepo.findAllByStatus(TopicState.DANG_THUC_HIEN);
        int count = 0;
        for (DeTai topic : dangThucHien) {
            hopDongRepo.findByDeTaiId(topic.getId()).ifPresent(hd -> {
                hd.setNgayKetThuc(hd.getNgayKetThuc().plusDays(req.additionalDays()));
                hopDongRepo.save(hd);
            });
            count++;
        }
        // TODO: email broadcast toàn bộ GV
        return count;
    }

    private DeTai findTopicOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }

    private ExtensionResponse toResponse(ExtensionRequest e) {
        return new ExtensionResponse(
                e.getId(), e.getTopicId(),
                e.getProposedEndDate(), e.getApprovedEndDate(), e.getPreviousEndDate(),
                e.getReason(), e.getFeedback(),
                e.getStatus() != null ? e.getStatus().name() : null,
                e.getRequestedAt(), e.getReviewedAt()
        );
    }
}
