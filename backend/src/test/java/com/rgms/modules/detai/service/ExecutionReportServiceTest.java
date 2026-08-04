package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.dto.ConfirmEligibilityAction;
import com.rgms.modules.detai.dto.ConfirmEligibilityRequest;
import com.rgms.modules.detai.dto.ResultReportResponse;
import com.rgms.modules.detai.dto.TopicLifecycleResponse;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.Feedback;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.mapper.TopicLifecycleMapper;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.DetaiNguoiDungRepository;
import com.rgms.modules.detai.repo.FeedbackRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.repo.TaiLieuRepository;
import com.rgms.modules.files.service.FileUploadService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExecutionReportServiceTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock HopDongRepository hopDongRepository;
    @Mock TaiLieuRepository taiLieuRepository;
    @Mock FeedbackRepository feedbackRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock DetaiNguoiDungRepository userRepository;
    @Mock FileUploadService fileUploadService;
    @Mock FsmService fsmService;
    @Mock TopicLifecycleMapper topicMapper;
    @Mock AfterCommitEmailService emailService;
    @InjectMocks ExecutionReportService service;

    private DeTai topic;
    private NguoiDung owner;
    private final CustomUserDetails lecturer = principal(10L, "GIANG_VIEN");
    private final CustomUserDetails nckh = principal(20L, "NCKH");
    private final MockMultipartFile report = file("reportFile", "report.pdf");

    @BeforeEach
    void setUp() {
        owner = user(10L, "GIANG_VIEN", "owner@test.local");
        topic = new DeTai();
        topic.setId(1L);
        topic.setMaSo("NCKH-2026-0001");
        topic.setTenDeTai("Test topic");
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(owner);
    }

    @Test
    void submitReport_savesFilesAuditsAndNotifiesWithoutTransition() {
        MockMultipartFile evidence = file("evidenceFiles", "evidence.pdf");
        TaiLieu savedReport = document(101L, "BAO_CAO", "report.pdf");
        TaiLieu savedEvidence = document(102L, "MINH_CHUNG_NT", "evidence.pdf");
        NguoiDung reviewer = user(20L, "NCKH", "nckh@test.local");
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(fileUploadService.saveResultReportFile(report, 1L, "BAO_CAO", 10L)).thenReturn(savedReport);
        when(fileUploadService.saveResultReportFile(evidence, 1L, "MINH_CHUNG_NT", 10L)).thenReturn(savedEvidence);
        when(userRepository.findByVaiTro("NCKH")).thenReturn(List.of(reviewer));

        ResultReportResponse response = service.submitReport(1L, report, List.of(evidence), lecturer);

        assertThat(response.topicId()).isEqualTo(1L);
        assertThat(response.uploadedFiles()).extracting("loai").containsExactly("BAO_CAO", "MINH_CHUNG_NT");
        verify(auditLogRepository).save(any(AuditLog.class));
        verify(emailService).send(eq("nckh@test.local"), anyString(), eq("generic"), anyMap());
        verifyNoInteractions(fsmService);
        assertThat(topic.getStatus()).isEqualTo(TopicState.DANG_THUC_HIEN);
    }

    @Test
    void submitReport_missingTopicFailsBeforeOtherGuards() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submitReport(1L, report, List.of(), lecturer))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(fileUploadService, auditLogRepository, emailService);
    }

    @Test
    void submitReport_wrongRoleIsForbidden() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(catchThrowableOfType(
                () -> service.submitReport(1L, report, List.of(), nckh), BusinessException.class));
        verifyNoInteractions(fileUploadService);
    }

    @Test
    void submitReport_wrongStatusIsForbidden() {
        topic.setStatus(TopicState.DRAFT);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(catchThrowableOfType(
                () -> service.submitReport(1L, report, List.of(), lecturer), BusinessException.class));
        verifyNoInteractions(fileUploadService);
    }

    @Test
    void submitReport_wrongOwnerIsForbidden() {
        topic.setChuNhiem(user(99L, "GIANG_VIEN", "other@test.local"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(catchThrowableOfType(
                () -> service.submitReport(1L, report, List.of(), lecturer), BusinessException.class));
        verifyNoInteractions(fileUploadService);
    }

    @Test
    void submitReport_requiresReportFile() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        BusinessException error = catchThrowableOfType(
                () -> service.submitReport(1L, null, List.of(), lecturer), BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("VALIDATION_ERROR");
        assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(fileUploadService, auditLogRepository, emailService);
    }

    @Test
    void confirmEligible_transitionsThroughFsmAndNotifiesOwner() {
        TopicLifecycleResponse mapped = org.mockito.Mockito.mock(TopicLifecycleResponse.class);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(taiLieuRepository.existsByDeTaiIdAndLoaiFile(1L, "BAO_CAO")).thenReturn(true);
        DeTai transitioned = new DeTai();
        transitioned.setId(1L);
        transitioned.setMaSo(topic.getMaSo());
        transitioned.setTenDeTai(topic.getTenDeTai());
        transitioned.setChuNhiem(owner);
        transitioned.setStatus(TopicState.CHO_NGHIEM_THU);
        when(fsmService.transition(1L, TopicEvent.XAC_NHAN_DU_DIEU_KIEN_NT, 20L)).thenReturn(transitioned);
        when(topicMapper.toResponse(transitioned, null)).thenReturn(mapped);

        assertThat(service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.CONFIRM_ELIGIBLE, null), nckh))
                .isSameAs(mapped);

        verify(fsmService).transition(1L, TopicEvent.XAC_NHAN_DU_DIEU_KIEN_NT, 20L);
        verify(emailService).send(eq("owner@test.local"), anyString(), eq("generic"), anyMap());
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void confirmEligible_withoutReportConflictsAndDoesNotMutate() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(taiLieuRepository.existsByDeTaiIdAndLoaiFile(1L, "BAO_CAO")).thenReturn(false);

        BusinessException error = catchThrowableOfType(() -> service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.CONFIRM_ELIGIBLE, null), nckh),
                BusinessException.class);

        assertThat(error.getErrorCode()).isEqualTo("NO_RESULT_REPORT");
        verifyNoInteractions(fsmService, auditLogRepository, emailService);
    }

    @Test
    void confirmEligible_wrongRoleIsForbidden() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(catchThrowableOfType(() -> service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.CONFIRM_ELIGIBLE, null), lecturer),
                BusinessException.class));
        verifyNoInteractions(taiLieuRepository, fsmService);
    }

    @Test
    void confirmEligible_wrongStatusIsForbidden() {
        topic.setStatus(TopicState.DRAFT);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(catchThrowableOfType(() -> service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.CONFIRM_ELIGIBLE, null), nckh),
                BusinessException.class));
        verifyNoInteractions(taiLieuRepository, fsmService);
    }

    @Test
    void requestSupplement_savesFeedbackAuditAndEmailWithoutTransition() {
        TopicLifecycleResponse mapped = org.mockito.Mockito.mock(TopicLifecycleResponse.class);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(topicMapper.toResponse(topic, null)).thenReturn(mapped);

        assertThat(service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.REQUEST_SUPPLEMENT, "  Missing form  "), nckh))
                .isSameAs(mapped);

        ArgumentCaptor<Feedback> feedback = ArgumentCaptor.forClass(Feedback.class);
        verify(feedbackRepository).save(feedback.capture());
        assertThat(feedback.getValue().getNoiDung()).isEqualTo("Missing form");
        assertThat(feedback.getValue().getLoai()).isEqualTo("HO_SO_NGHIEM_THU");
        verify(auditLogRepository).save(any(AuditLog.class));
        verify(emailService).send(eq("owner@test.local"), anyString(), eq("generic"), anyMap());
        verifyNoInteractions(fsmService);
        assertThat(topic.getStatus()).isEqualTo(TopicState.DANG_THUC_HIEN);
    }

    @Test
    void requestSupplement_requiresFeedback() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        BusinessException error = catchThrowableOfType(() -> service.confirmEligible(1L,
                new ConfirmEligibilityRequest(ConfirmEligibilityAction.REQUEST_SUPPLEMENT, " "), nckh),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("VALIDATION_ERROR");
        verifyNoInteractions(feedbackRepository, auditLogRepository, emailService, fsmService);
    }

    private void assertForbidden(BusinessException error) {
        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private static MockMultipartFile file(String field, String name) {
        return new MockMultipartFile(field, name, "application/pdf", "pdf".getBytes());
    }

    private static TaiLieu document(Long id, String type, String name) {
        return TaiLieu.builder().id(id).deTaiId(1L).tenFile(name).loaiFile(type)
                .filePath("/tmp/" + name).uploadedBy(10L).uploadedAt(LocalDateTime.now()).build();
    }

    private static CustomUserDetails principal(Long id, String role) {
        return new CustomUserDetails(id, "user" + id, "password", role, true, false);
    }

    private static NguoiDung user(Long id, String role, String email) {
        NguoiDung user = new NguoiDung();
        user.setId(id);
        user.setVaiTro(role);
        user.setEmail(email);
        user.setHoTen("User " + id);
        return user;
    }
}
