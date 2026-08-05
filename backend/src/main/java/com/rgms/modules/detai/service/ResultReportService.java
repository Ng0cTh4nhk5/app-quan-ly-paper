package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ResultReportService — Module 1C: Báo cáo kết quả.
 *
 * Luồng (từ sprint plan 1C):
 *   1. GV nộp báo cáo kết quả (submitReport) → topic giữ nguyên DANG_THUC_HIEN
 *      (chỉ set flag bao_cao_da_nop = true — field này cần thêm vào DeTai sau BR review).
 *   2. P.NCKH xác nhận đủ ĐK nghiệm thu (confirmEligible) → CHO_NGHIEM_THU.
 *
 * ⚠️ TODO: DeTai chưa có field baoCaoDaNop — tạm dùng nguonChoHoanTra để đánh dấu.
 *   Khi BA xác nhận schema, sẽ thêm migration V015 + field.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ResultReportService {

    private final DeTaiRepository deTaiRepo;

    /**
     * GV nộp báo cáo kết quả đề tài.
     * Guards: 404 → 409(status) → 403(ownership)
     * Hành động: đánh dấu đã nộp báo cáo (flag approach — see TODO above).
     */
    public DeTai submitReport(Long topicId, String reportNote, CustomUserDetails actor) {
        DeTai topic = findOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict(
                    "Chỉ nộp báo cáo được khi đề tài đang thực hiện (DANG_THUC_HIEN). "
                    + "Trạng thái hiện tại: " + topic.getStatus());

        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId()))
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được nộp báo cáo kết quả.");

        // TODO: Khi có field baoCaoDaNop, dùng topic.setBaoCaoDaNop(true)
        // Tạm thời: không thay đổi trạng thái — backend chỉ ghi nhận qua auditLog
        // Phần file báo cáo sẽ được upload qua /documents (cơ chế hiện có)

        // TODO: auditLog.log(actor.getId(), "NOP_BAO_CAO", "de_tai", topicId, null, reportNote)
        // TODO: notification.notifyNckhReportSubmitted(topic)

        return topic;
    }

    /**
     * P.NCKH xác nhận đề tài đủ điều kiện nghiệm thu.
     * Guards: 404 → 403(role) → 409(status)
     * Hành động: topic → CHO_NGHIEM_THU.
     *
     * ⚠️ Lưu ý: trực tiếp set status (chưa qua FsmService vì chưa có TopicEvent mapping).
     *   TODO: Thêm TopicEvent.CONFIRM_ELIGIBLE + FsmService.transition() khi ready.
     */
    public DeTai confirmEligible(Long topicId, CustomUserDetails actor) {
        if (!"NCKH".equals(actor.getRole()))
            throw BusinessException.forbidden("Chỉ P.NCKH mới được xác nhận đủ điều kiện nghiệm thu.");

        DeTai topic = findOrThrow(topicId);

        if (!TopicState.DANG_THUC_HIEN.equals(topic.getStatus()))
            throw BusinessException.conflict(
                    "Đề tài phải ở trạng thái DANG_THUC_HIEN để xác nhận đủ ĐK nghiệm thu. "
                    + "Trạng thái hiện tại: " + topic.getStatus());

        topic.setStatus(TopicState.CHO_NGHIEM_THU);
        deTaiRepo.save(topic);

        // TODO: auditLog.log(actor.getId(), "XAC_NHAN_DU_DK_NT", "de_tai", topicId, DANG_THUC_HIEN, CHO_NGHIEM_THU)
        // TODO: notification.notifyGvConfirmEligible(topic)

        return topic;
    }

    private DeTai findOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException(
                        "Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }
}
