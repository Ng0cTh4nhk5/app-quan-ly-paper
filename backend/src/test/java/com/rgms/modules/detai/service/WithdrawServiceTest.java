package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.entity.WithdrawRequest;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WithdrawService — Unit Tests")
class WithdrawServiceTest {

    @Mock WithdrawRequestRepository withdrawRepo;
    @Mock DeTaiRepository           deTaiRepo;
    @Mock AuditLogRepository        auditLogRepo;
    @Mock NguoiDungRepository       nguoiDungRepo;
    @Mock EmailService              emailService;

    @InjectMocks WithdrawService withdrawService;

    private DeTai             topic;
    private NguoiDung         chuNhiem;
    private CustomUserDetails gvActor;
    private CustomUserDetails nckhActor;

    @BeforeEach
    void setUp() {
        chuNhiem = new NguoiDung();
        chuNhiem.setId(30L);

        topic = new DeTai();
        topic.setId(3L);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(chuNhiem);

        gvActor = mock(CustomUserDetails.class);
        lenient().when(gvActor.getId()).thenReturn(30L);
        lenient().when(gvActor.getRole()).thenReturn("GIANG_VIEN");

        nckhActor = mock(CustomUserDetails.class);
        lenient().when(nckhActor.getId()).thenReturn(1L);
        lenient().when(nckhActor.getRole()).thenReturn("NCKH");
    }

    @Nested
    @DisplayName("requestWithdraw()")
    class RequestWithdrawTests {

        @Test
        @DisplayName("✅ GV tạo yêu cầu rút thành công")
        void request_success() {
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));
            when(withdrawRepo.findByTopicId(3L)).thenReturn(Optional.empty());
            when(withdrawRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = withdrawService.requestWithdraw(3L, "Lý do khách quan", gvActor);

            assertThat(result.getStatus()).isEqualTo(WithdrawStatus.PENDING);
            assertThat(result.getReason()).isEqualTo("Lý do khách quan");
        }

        @Test
        @DisplayName("❌ 404 — Không tìm thấy đề tài")
        void request_404_topic() {
            when(deTaiRepo.findById(99L)).thenReturn(Optional.empty());
            var ex = assertThrows(BusinessException.class,
                    () -> withdrawService.requestWithdraw(99L, "test", gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(404);
        }

        @Test
        @DisplayName("❌ 409 — Đề tài đã ở terminal state")
        void request_conflict_terminalState() {
            topic.setStatus(TopicState.DA_RUT);
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));

            assertThrows(BusinessException.class,
                    () -> withdrawService.requestWithdraw(3L, "test", gvActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải chủ nhiệm")
        void request_forbidden_notOwner() {
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));
            var stranger = mock(CustomUserDetails.class);
            when(stranger.getId()).thenReturn(999L);

            var ex = assertThrows(BusinessException.class,
                    () -> withdrawService.requestWithdraw(3L, "test", stranger));
            assertThat(ex.getStatus().value()).isEqualTo(403);
        }

        @Test
        @DisplayName("❌ 409 — Đã có yêu cầu PENDING/APPROVED")
        void request_conflict_existingActive() {
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));
            var existing = new WithdrawRequest();
            existing.setStatus(WithdrawStatus.PENDING);
            when(withdrawRepo.findByTopicId(3L)).thenReturn(Optional.of(existing));

            assertThrows(BusinessException.class,
                    () -> withdrawService.requestWithdraw(3L, "test", gvActor));
        }
    }

    @Nested
    @DisplayName("processWithdraw()")
    class ProcessWithdrawTests {

        @Test
        @DisplayName("✅ NCKH approved → topic.status = DA_RUT")
        void process_approved_topicBecomesDART() {
            var entity = new WithdrawRequest();
            entity.setId(10L);
            entity.setTopicId(3L);
            entity.setStatus(WithdrawStatus.PENDING);
            when(withdrawRepo.findById(10L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));
            when(withdrawRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = withdrawService.processWithdraw(10L, true, null, nckhActor);

            assertThat(result.getStatus()).isEqualTo(WithdrawStatus.APPROVED);
            assertThat(topic.getStatus()).isEqualTo(TopicState.DA_RUT);
            verify(deTaiRepo).save(topic);
        }

        @Test
        @DisplayName("✅ NCKH rejected → topic.status không đổi, cần feedback")
        void process_rejected_topicUnchanged() {
            var entity = new WithdrawRequest();
            entity.setId(11L);
            entity.setTopicId(3L);
            entity.setStatus(WithdrawStatus.PENDING);
            when(withdrawRepo.findById(11L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(3L)).thenReturn(Optional.of(topic));
            when(withdrawRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = withdrawService.processWithdraw(11L, false, "Cần xem xét thêm", nckhActor);

            assertThat(result.getStatus()).isEqualTo(WithdrawStatus.REJECTED);
            assertThat(result.getFeedback()).isEqualTo("Cần xem xét thêm");
            verify(deTaiRepo, never()).save(any());
        }

        @Test
        @DisplayName("❌ REJECTED không có feedback vi phạm BR-14")
        void process_rejected_noFeedback_BR14() {
            var entity = new WithdrawRequest();
            entity.setId(12L);
            entity.setStatus(WithdrawStatus.PENDING);
            when(withdrawRepo.findById(12L)).thenReturn(Optional.of(entity));

            assertThrows(BusinessException.class,
                    () -> withdrawService.processWithdraw(12L, false, null, nckhActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải NCKH")
        void process_forbidden_notNckh() {
            var entity = new WithdrawRequest();
            entity.setId(13L);
            entity.setStatus(WithdrawStatus.PENDING);

            var ex = assertThrows(BusinessException.class,
                    () -> withdrawService.processWithdraw(13L, true, null, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
            verifyNoInteractions(withdrawRepo);
        }
    }
}
