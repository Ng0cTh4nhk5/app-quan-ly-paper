package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.dto.*;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.Feedback;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.mapper.TopicLifecycleMapper;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.repo.TaiLieuRepository;
import com.rgms.modules.files.service.FileUploadService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional
public class ExecutionReportService {

    private static final String ROLE_GV = "GIANG_VIEN";
    private static final String ROLE_NCKH = "NCKH";
    private static final String LOAI_BAO_CAO = "BAO_CAO";
    private static final String LOAI_MINH_CHUNG = "MINH_CHUNG_NT";
    private static final String FEEDBACK_NGHIEM_THU = "HO_SO_NGHIEM_THU";

    private final DeTaiRepository deTaiRepository;
    private final HopDongRepository hopDongRepository;
    private final TaiLieuRepository taiLieuRepository;
    private final FeedbackRepository feedbackRepository;
    private final AuditLogRepository auditLogRepository;
    private final DetaiNguoiDungRepository nguoiDungRepository;
    private final FileUploadService fileUploadService;
    private final FsmService fsmService;
    private final TopicLifecycleMapper topicMapper;
    private final AfterCommitEmailService emailService;

    public ResultReportResponse submitReport(
            Long topicId,
            MultipartFile reportFile,
            List<MultipartFile> evidenceFiles,
            CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireRole(actor, ROLE_GV);
        requireTopicState(topic);
        requireOwner(topic, actor.getId());
        if (reportFile == null || reportFile.isEmpty()) {
            throw new BusinessException("VALIDATION_ERROR", "Tệp báo cáo kết quả là bắt buộc.", HttpStatus.BAD_REQUEST);
        }

        List<TaiLieu> savedFiles = new ArrayList<>();
        savedFiles.add(fileUploadService.saveResultReportFile(reportFile, topicId, LOAI_BAO_CAO, actor.getId()));
        if (evidenceFiles != null) {
            evidenceFiles.stream()
                    .filter(file -> file != null && !file.isEmpty())
                    .map(file -> fileUploadService.saveResultReportFile(file, topicId, LOAI_MINH_CHUNG, actor.getId()))
                    .forEach(savedFiles::add);
        }

        recordAudit(topic, actor.getId(), "NOP_BAO_CAO", "INFO",
                "uploadedFileIds=" + savedFiles.stream().map(TaiLieu::getId).toList());
        notifyNckh(topic, "QLNCKH - Báo cáo kết quả mới",
                "Giảng viên đã nộp báo cáo kết quả đề tài " + topic.getMaSo()
                        + ". Vui lòng xem xét điều kiện nghiệm thu.");
        return new ResultReportResponse(
                topicId,
                savedFiles.stream().map(this::toFileResponse).toList(),
                "Báo cáo đã được nộp. Phòng NCKH sẽ xem xét sớm.");
    }

    public TopicLifecycleResponse confirmEligible(
            Long topicId, ConfirmEligibilityRequest request, CustomUserDetails actor) {
        DeTai topic = loadTopic(topicId);
        requireRole(actor, ROLE_NCKH);
        requireTopicState(topic);

        if (request.action() == ConfirmEligibilityAction.CONFIRM_ELIGIBLE) {
            if (!taiLieuRepository.existsByDeTaiIdAndLoaiFile(topicId, LOAI_BAO_CAO)) {
                throw new BusinessException("NO_RESULT_REPORT",
                        "Đề tài chưa có báo cáo kết quả. Vui lòng chờ giảng viên nộp báo cáo.", HttpStatus.CONFLICT);
            }
            DeTai updated = fsmService.transition(topicId, TopicEvent.XAC_NHAN_DU_DIEU_KIEN_NT, actor.getId());
            notifyOwner(updated, "QLNCKH - Hồ sơ đủ điều kiện nghiệm thu",
                    "Hồ sơ nghiệm thu đã được xác nhận đủ điều kiện. Phòng NCKH sẽ chuẩn bị hội đồng nghiệm thu.");
            return topicMapper.toResponse(updated, hopDongRepository.findByDeTaiId(topicId).orElse(null));
        }

        String feedbackText = trimToNull(request.feedback());
        if (feedbackText == null) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Vui lòng nhập phản hồi khi yêu cầu bổ sung hồ sơ nghiệm thu.", HttpStatus.BAD_REQUEST);
        }
        Feedback feedback = Feedback.builder()
                .deTaiId(topicId)
                .loai(FEEDBACK_NGHIEM_THU)
                .noiDung(feedbackText)
                .trangThai("CHO_XU_LY")
                .nguoiTaoId(actor.getId())
                .build();
        feedbackRepository.save(feedback);
        recordAudit(topic, actor.getId(), "YEU_CAU_BO_SUNG_HO_SO_NT", "INFO", feedbackText);
        notifyOwner(topic, "QLNCKH - Yêu cầu bổ sung hồ sơ nghiệm thu",
                "Hồ sơ nghiệm thu chưa đạt yêu cầu. Vui lòng bổ sung: " + feedbackText);
        HopDong contract = hopDongRepository.findByDeTaiId(topicId).orElse(null);
        return topicMapper.toResponse(topic, contract);
    }

    private ResultReportFileResponse toFileResponse(TaiLieu file) {
        return new ResultReportFileResponse(
                file.getId(), file.getLoaiFile(), file.getTenFile(),
                "/api/v1/files/download/" + file.getId(), file.getUploadedAt());
    }

    private DeTai loadTopic(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private void requireRole(CustomUserDetails actor, String role) {
        if (actor == null || !role.equals(actor.getRole())) {
            throw new BusinessException("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireTopicState(DeTai topic) {
        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw new BusinessException("INVALID_STATE",
                    "Chỉ xử lý hồ sơ nghiệm thu khi đề tài đang thực hiện.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireOwner(DeTai topic, Long actorId) {
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actorId)) {
            throw new BusinessException("FORBIDDEN", "Chỉ chủ nhiệm đề tài mới được nộp báo cáo.", HttpStatus.FORBIDDEN);
        }
    }

    private void recordAudit(DeTai topic, Long actorId, String action, String severity, String meta) {
        NguoiDung auditActor = new NguoiDung();
        auditActor.setId(actorId);
        auditLogRepository.save(AuditLog.builder()
                .deTai(topic).actor(auditActor).hanhDong(action)
                .trangThaiTruoc(topic.getStatus().name()).trangThaiSau(topic.getStatus().name())
                .severity(severity).meta(meta).build());
    }

    private void notifyNckh(DeTai topic, String subject, String message) {
        nguoiDungRepository.findByVaiTro(ROLE_NCKH).forEach(user -> send(user, topic, subject, message));
    }

    private void notifyOwner(DeTai topic, String subject, String message) {
        if (topic.getChuNhiem() != null) send(topic.getChuNhiem(), topic, subject, message);
    }

    private void send(NguoiDung recipient, DeTai topic, String subject, String message) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("recipientName", recipient.getHoTen());
        variables.put("title", subject);
        variables.put("message", message);
        variables.put("maSo", topic.getMaSo());
        variables.put("tenDeTai", topic.getTenDeTai());
        emailService.send(recipient.getEmail(), subject, "generic", variables);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
