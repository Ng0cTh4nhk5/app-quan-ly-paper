package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.Feedback;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.FeedbackRepository;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.service.FileUploadService;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import com.rgms.shared.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * GĐ 1.7 — báo cáo kết quả (docs/specs/luong-1/gd-1-7-thuc-hien.md).
 *
 * <ul>
 *   <li>F-GV-12: chủ nhiệm nộp tệp báo cáo (BAO_CAO) + minh chứng (MINH_CHUNG_NT). Không đổi trạng thái.</li>
 *   <li>F-NK-14: Phòng NCKH xác nhận đủ điều kiện → FSM T11 (Dang_Thuc_Hien → Cho_Nghiem_Thu),
 *       hoặc yêu cầu bổ sung (Feedback BO_SUNG_HO_SO_NT, GV phải nộp lại trước khi được xác nhận).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ResultReportService {

    static final String FB_BO_SUNG_HO_SO_NT = "BO_SUNG_HO_SO_NT";
    private static final String FB_CHO_XU_LY = "CHO_XU_LY";
    private static final String FB_DA_XU_LY = "DA_XU_LY";

    private final DeTaiRepository deTaiRepo;
    private final FeedbackRepository feedbackRepo;
    private final FileUploadService fileUploadService;
    private final FsmService fsmService;
    private final AuditLogWriter auditLogWriter;
    private final TopicNotifier notifier;

    /** F-GV-12 — GUARD-1 Dang_Thuc_Hien, GUARD-2 chủ nhiệm, bắt buộc tệp báo cáo. */
    public List<TaiLieu> submitReport(Long topicId, MultipartFile reportFile, List<MultipartFile> evidenceFiles,
                                      CustomUserDetails actor) {
        DeTai topic = findOrThrow(topicId);
        if (topic.getChuNhiem() == null || !topic.getChuNhiem().getId().equals(actor.getId())) {
            throw BusinessException.forbidden("Chỉ chủ nhiệm đề tài mới được nộp báo cáo kết quả.");
        }
        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw new BusinessException("INVALID_STATE",
                    "Chỉ được nộp báo cáo khi đề tài đang ở trạng thái DANG_THUC_HIEN (hiện tại: "
                            + topic.getStatus() + ").", HttpStatus.CONFLICT);
        }
        if (reportFile == null || reportFile.isEmpty()) {
            throw new BusinessException("Tệp báo cáo kết quả là bắt buộc.", HttpStatus.BAD_REQUEST);
        }

        List<TaiLieu> saved = new ArrayList<>();
        saved.add(fileUploadService.saveResultFile(reportFile, topicId, FileUploadService.LOAI_BAO_CAO, actor.getId()));
        if (evidenceFiles != null) {
            for (MultipartFile f : evidenceFiles) {
                if (f != null && !f.isEmpty()) {
                    saved.add(fileUploadService.saveResultFile(f, topicId, FileUploadService.LOAI_MINH_CHUNG_NT,
                            actor.getId()));
                }
            }
        }

        topic.setBaoCaoDaNop(true);
        deTaiRepo.save(topic);
        // Nộp lại sau khi bị yêu cầu bổ sung → đóng yêu cầu đang mở.
        feedbackRepo.findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(topicId, FB_BO_SUNG_HO_SO_NT, FB_CHO_XU_LY)
                .ifPresent(fb -> { fb.setTrangThai(FB_DA_XU_LY); feedbackRepo.save(fb); });

        auditLogWriter.writeNoTransition(topic, actor.getId(), "NOP_BAO_CAO", AuditLogWriter.INFO,
                AuditLogWriter.meta("taiLieuIds", saved.stream().map(TaiLieu::getId).toList()));
        notifier.toRole(Roles.NCKH, topic, "QLNCKH - Đề tài đã nộp báo cáo kết quả",
                "Giảng viên " + topic.getChuNhiem().getHoTen() + " đã nộp báo cáo kết quả đề tài ["
                        + topic.getMaSo() + "]. Vui lòng xem xét để chuẩn bị thành lập hội đồng nghiệm thu.");
        return saved;
    }

    /** F-NK-14 — xác nhận đủ điều kiện: FSM T11. */
    public DeTai confirmEligible(Long topicId, CustomUserDetails actor) {
        DeTai topic = findOrThrow(topicId);
        if (!fsmService.canTransition(topic, TopicEvent.PNCKH_XAC_NHAN_DU_DK_NT)) {
            throw BusinessException.conflict("Chỉ xác nhận đủ điều kiện nghiệm thu khi đề tài đang thực hiện (hiện tại: "
                    + topic.getStatus() + ").");
        }
        requireReportSubmitted(topic);
        DeTai updated = fsmService.transition(topicId, TopicEvent.PNCKH_XAC_NHAN_DU_DK_NT, actor.getId());
        notifier.toOwner(updated, "QLNCKH - Hồ sơ nghiệm thu đủ điều kiện",
                "Hồ sơ nghiệm thu đề tài [" + updated.getMaSo() + "] đã được xác nhận đủ điều kiện. "
                        + "Phòng NCKH sẽ chuẩn bị thành lập hội đồng nghiệm thu.");
        return updated;
    }

    /** F-NK-14 — yêu cầu bổ sung hồ sơ nghiệm thu (không đổi trạng thái). */
    public DeTai requestSupplement(Long topicId, String noiDung, CustomUserDetails actor) {
        if (!StringUtils.hasText(noiDung)) {
            throw new BusinessException("Vui lòng nhập nội dung yêu cầu bổ sung.", HttpStatus.BAD_REQUEST);
        }
        DeTai topic = findOrThrow(topicId);
        if (topic.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw BusinessException.conflict("Chỉ yêu cầu bổ sung hồ sơ nghiệm thu khi đề tài đang thực hiện (hiện tại: "
                    + topic.getStatus() + ").");
        }
        requireReportSubmitted(topic);

        Feedback fb = new Feedback();
        fb.setDeTaiId(topicId);
        fb.setLoai(FB_BO_SUNG_HO_SO_NT);
        fb.setNoiDung(noiDung.trim());
        fb.setNguoiTaoId(actor.getId());
        feedbackRepo.save(fb);

        // GV phải nộp lại báo cáo trước khi được xác nhận đủ điều kiện.
        topic.setBaoCaoDaNop(false);
        deTaiRepo.save(topic);

        auditLogWriter.writeNoTransition(topic, actor.getId(), "YEU_CAU_BO_SUNG_HO_SO_NT", AuditLogWriter.INFO,
                AuditLogWriter.meta("noiDung", fb.getNoiDung(), "feedbackId", fb.getId()));
        notifier.toOwner(topic, "QLNCKH - Hồ sơ nghiệm thu cần bổ sung",
                "Hồ sơ nghiệm thu đề tài [" + topic.getMaSo() + "] chưa đạt yêu cầu. "
                        + "Vui lòng bổ sung theo ý kiến phản hồi: " + fb.getNoiDung());
        return topic;
    }

    private static void requireReportSubmitted(DeTai topic) {
        if (!Boolean.TRUE.equals(topic.getBaoCaoDaNop())) {
            throw new BusinessException("REPORT_NOT_SUBMITTED",
                    "Đề tài chưa có báo cáo kết quả. Giảng viên cần nộp báo cáo trước.", HttpStatus.CONFLICT);
        }
    }

    private DeTai findOrThrow(Long topicId) {
        return deTaiRepo.findById(topicId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đề tài #" + topicId + ".", HttpStatus.NOT_FOUND));
    }
}
