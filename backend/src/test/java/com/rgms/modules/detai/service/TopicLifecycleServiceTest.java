package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.dto.*;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawRequestStatus;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TopicLifecycleServiceTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock WithdrawRequestRepository withdrawRequestRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock FsmService fsmService;
    @Mock EmailService emailService;

    @InjectMocks TopicLifecycleService service;

    private NguoiDung lecturer;
    private NguoiDung nckh;
    private DeTai topic;

    @BeforeEach
    void setUp() {
        lecturer = user(1L, "GIANG_VIEN", "Nguyễn Văn A", "gv@test.com");
        nckh = user(2L, "NCKH", "Trần Thị B", "nckh@test.com");

        topic = new DeTai();
        topic.setId(10L);
        topic.setMaSo("NCKH-2026-0010");
        topic.setTenDeTai("Đề tài kiểm thử");
        topic.setChuNhiem(lecturer);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setTongTamUngDaGiaiNgan(BigDecimal.ZERO);
    }

    @Test
    void requestWithdraw_savesPendingAuditAndNotifiesNckhWithoutTransition() {
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        when(nguoiDungRepository.findByVaiTro("NCKH")).thenReturn(List.of(nckh));
        CreateWithdrawRequest request = new CreateWithdrawRequest();
        request.setReason("Không thể tiếp tục thực hiện");

        WithdrawMessageResponse response = service.requestWithdraw(10L, request, 1L);

        ArgumentCaptor<WithdrawRequest> captor = ArgumentCaptor.forClass(WithdrawRequest.class);
        verify(withdrawRequestRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(WithdrawRequestStatus.PENDING);
        assertThat(captor.getValue().getReason()).isEqualTo("Không thể tiếp tục thực hiện");
        assertThat(response.getMessage()).isEqualTo("Yêu cầu rút đề tài đã được gửi đến Phòng NCKH.");
        verifyNoInteractions(fsmService);
        verify(auditLogRepository).save(any());
        verify(emailService).guiEmail(eq("nckh@test.com"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void requestWithdraw_whenNotOwner_returns403() {
        NguoiDung anotherLecturer = user(3L, "GIANG_VIEN", "GV khác", "other@test.com");
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(3L)).thenReturn(Optional.of(anotherLecturer));
        CreateWithdrawRequest request = new CreateWithdrawRequest();
        request.setReason("Lý do");

        assertThatThrownBy(() -> service.requestWithdraw(10L, request, 3L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(withdrawRequestRepository, fsmService);
    }

    @Test
    void requestWithdraw_whenTopicReachedAcceptance_returns403() {
        topic.setStatus(TopicState.CHO_NGHIEM_THU);
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        CreateWithdrawRequest request = new CreateWithdrawRequest();
        request.setReason("Lý do");

        assertThatThrownBy(() -> service.requestWithdraw(10L, request, 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getErrorCode()).isEqualTo("WITHDRAW_NOT_ALLOWED");
                });
        verifyNoInteractions(withdrawRequestRepository, fsmService);
    }

    @Test
    void approveWithdraw_withoutAdvance_transitionsToWithdrawn() {
        WithdrawRequest entity = pendingRequest();
        when(withdrawRequestRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));
        when(fsmService.transition(eq(10L), eq(TopicEvent.XAC_NHAN_RUT), eq(2L),
                eq("WARNING"), anyString())).thenAnswer(invocation -> {
                    topic.setStatus(TopicState.DA_RUT);
                    return topic;
                });
        ReviewWithdrawRequest request = review(WithdrawDecision.APPROVED, null);

        WithdrawRequestResponse response = service.processWithdraw(100L, request, 2L);

        assertThat(response.getStatus()).isEqualTo(WithdrawRequestStatus.APPROVED);
        assertThat(response.getTopicStatus()).isEqualTo(TopicState.DA_RUT);
        verify(fsmService).transition(eq(10L), eq(TopicEvent.XAC_NHAN_RUT), eq(2L),
                eq("WARNING"), anyString());
        verify(emailService).guiEmail(eq("gv@test.com"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void approveWithdraw_withAdvance_routesToRepaymentAndNotifiesAccounting() {
        WithdrawRequest entity = pendingRequest();
        topic.setTongTamUngDaGiaiNgan(new BigDecimal("1000000"));
        when(withdrawRequestRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));
        NguoiDung accounting = user(5L, "PHONG_KE_TOAN", "Kế toán", "kt@test.com");
        when(nguoiDungRepository.findByVaiTro("PHONG_KE_TOAN")).thenReturn(List.of(accounting));
        when(fsmService.transition(eq(10L), eq(TopicEvent.XAC_NHAN_RUT_CO_TAM_UNG), eq(2L),
                eq("WARNING"), anyString())).thenAnswer(invocation -> {
                    topic.setStatus(TopicState.CHO_HOAN_TRA_TAM_UNG);
                    return topic;
                });

        WithdrawRequestResponse response = service.processWithdraw(
                100L, review(WithdrawDecision.APPROVED, null), 2L);

        assertThat(topic.getNguonChoHoanTra()).isEqualTo("RUT");
        assertThat(response.getTopicStatus()).isEqualTo(TopicState.CHO_HOAN_TRA_TAM_UNG);
        verify(emailService).guiEmail(eq("gv@test.com"), anyString(), eq("generic"), anyMap());
        verify(emailService).guiEmail(eq("kt@test.com"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void processWithdraw_withoutDecision_returns400() {
        WithdrawRequest entity = pendingRequest();
        when(withdrawRequestRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));

        assertThatThrownBy(() -> service.processWithdraw(
                100L, review(null, null), 2L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });
        verifyNoInteractions(fsmService);
    }

    @Test
    void rejectWithdraw_keepsTopicStateAndDoesNotCallFsm() {
        WithdrawRequest entity = pendingRequest();
        when(withdrawRequestRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));

        WithdrawRequestResponse response = service.processWithdraw(
                100L, review(WithdrawDecision.REJECTED, "Chưa đủ căn cứ"), 2L);

        assertThat(response.getStatus()).isEqualTo(WithdrawRequestStatus.REJECTED);
        assertThat(response.getTopicStatus()).isEqualTo(TopicState.DANG_THUC_HIEN);
        verifyNoInteractions(fsmService);
    }

    private WithdrawRequest pendingRequest() {
        WithdrawRequest entity = new WithdrawRequest();
        entity.setId(100L);
        entity.setDeTai(topic);
        entity.setReason("Lý do rút");
        entity.setStatus(WithdrawRequestStatus.PENDING);
        entity.setRequestedBy(lecturer);
        return entity;
    }

    private ReviewWithdrawRequest review(WithdrawDecision decision, String feedback) {
        ReviewWithdrawRequest request = new ReviewWithdrawRequest();
        request.setDecision(decision);
        request.setFeedback(feedback);
        return request;
    }

    private NguoiDung user(Long id, String role, String name, String email) {
        NguoiDung user = new NguoiDung();
        user.setId(id);
        user.setVaiTro(role);
        user.setHoTen(name);
        user.setEmail(email);
        return user;
    }
}
