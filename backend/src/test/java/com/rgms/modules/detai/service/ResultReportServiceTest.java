package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResultReportService — Unit Tests")
class ResultReportServiceTest {

    @Mock DeTaiRepository     deTaiRepo;
    @Mock AuditLogRepository  auditLogRepo;
    @Mock NguoiDungRepository nguoiDungRepo;
    @Mock EmailService        emailService;

    @InjectMocks ResultReportService resultReportService;

    private DeTai             topic;
    private NguoiDung         chuNhiem;
    private CustomUserDetails gvActor;
    private CustomUserDetails nckhActor;
    private CustomUserDetails strangerActor;

    @BeforeEach
    void setUp() {
        chuNhiem = new NguoiDung();
        chuNhiem.setId(50L);

        topic = new DeTai();
        topic.setId(5L);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(chuNhiem);

        gvActor = mock(CustomUserDetails.class);
        lenient().when(gvActor.getId()).thenReturn(50L);
        lenient().when(gvActor.getRole()).thenReturn("GIANG_VIEN");

        nckhActor = mock(CustomUserDetails.class);
        lenient().when(nckhActor.getId()).thenReturn(1L);
        lenient().when(nckhActor.getRole()).thenReturn("NCKH");

        strangerActor = mock(CustomUserDetails.class);
        lenient().when(strangerActor.getId()).thenReturn(999L);
        lenient().when(strangerActor.getRole()).thenReturn("GIANG_VIEN");
    }

    // ─────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("submitReport()")
    class SubmitReportTests {

        @Test
        @DisplayName("✅ GV chủ nhiệm nộp báo cáo thành công")
        void submit_success() {
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));

            var result = resultReportService.submitReport(5L, "Báo cáo Q4/2026", gvActor);

            // Trạng thái chưa thay đổi (GV chỉ báo, NCKH phải xác nhận)
            assertThat(result.getStatus()).isEqualTo(TopicState.DANG_THUC_HIEN);
            // Đánh dấu đã nộp báo cáo để NCKH có thể xác nhận đủ ĐK NT
            assertThat(result.getBaoCaoDaNop()).isTrue();
            verify(deTaiRepo).save(topic);
            verify(emailService).guiEmail(eq("phong.nckh@rgms.edu.vn"), anyString(), eq("generic"), anyMap());
        }

        @Test
        @DisplayName("❌ 404 — Không tìm thấy đề tài")
        void submit_404() {
            when(deTaiRepo.findById(99L)).thenReturn(Optional.empty());

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.submitReport(99L, "test", gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(404);
        }

        @Test
        @DisplayName("❌ 409 — Đề tài không ở DANG_THUC_HIEN")
        void submit_conflict_wrongStatus() {
            topic.setStatus(TopicState.DRAFT);
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.submitReport(5L, "test", gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(409);
        }

        @Test
        @DisplayName("❌ 403 — Không phải chủ nhiệm")
        void submit_forbidden_notOwner() {
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.submitReport(5L, "test", strangerActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
        }
    }

    // ─────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("confirmEligible()")
    class ConfirmEligibleTests {

        @Test
        @DisplayName("✅ NCKH xác nhận đủ ĐK → CHO_NGHIEM_THU")
        void confirm_success() {
            topic.setBaoCaoDaNop(true);
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));
            when(deTaiRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = resultReportService.confirmEligible(5L, nckhActor);

            assertThat(result.getStatus()).isEqualTo(TopicState.CHO_NGHIEM_THU);
            verify(deTaiRepo).save(topic);
        }

        @Test
        @DisplayName("❌ 403 — Không phải NCKH")
        void confirm_forbidden_notNckh() {
            // Guard role check trước khi query DB
            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.confirmEligible(5L, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
            verifyNoInteractions(deTaiRepo);
        }

        @Test
        @DisplayName("❌ 409 — Đề tài không ở DANG_THUC_HIEN")
        void confirm_conflict_wrongStatus() {
            topic.setStatus(TopicState.CHO_NGHIEM_THU);
            topic.setBaoCaoDaNop(true);
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.confirmEligible(5L, nckhActor));
            assertThat(ex.getStatus().value()).isEqualTo(409);
        }

        @Test
        @DisplayName("❌ 409 — GV chưa nộp báo cáo kết quả")
        void confirm_conflict_reportNotSubmitted() {
            when(deTaiRepo.findById(5L)).thenReturn(Optional.of(topic));

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.confirmEligible(5L, nckhActor));
            assertThat(ex.getStatus().value()).isEqualTo(409);
            assertThat(topic.getStatus()).isEqualTo(TopicState.DANG_THUC_HIEN);
            verify(deTaiRepo, never()).save(any());
        }

        @Test
        @DisplayName("❌ 404 — Đề tài không tồn tại")
        void confirm_404() {
            when(deTaiRepo.findById(99L)).thenReturn(Optional.empty());

            var ex = assertThrows(BusinessException.class,
                    () -> resultReportService.confirmEligible(99L, nckhActor));
            assertThat(ex.getStatus().value()).isEqualTo(404);
        }

        @Test
        @DisplayName("⚡ Guard thứ tự: role check TRƯỚC DB query (perf optimization)")
        void confirm_roleGuard_beforeDbQuery() {
            // Nếu role sai, không được gọi deTaiRepo
            assertThrows(BusinessException.class,
                    () -> resultReportService.confirmEligible(5L, strangerActor));
            verifyNoInteractions(deTaiRepo);
        }
    }
}
