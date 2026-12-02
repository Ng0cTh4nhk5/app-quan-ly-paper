package com.rgms.modules.tamung.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.modules.tamung.dto.AdvanceDecision;
import com.rgms.modules.tamung.dto.CreateAdvanceRequest;
import com.rgms.modules.tamung.dto.ReviewAdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceRequest;
import com.rgms.modules.tamung.entity.AdvanceStatus;
import com.rgms.modules.tamung.repo.AdvanceRequestRepository;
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

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdvanceService — Unit Tests")
class AdvanceServiceTest {

    @Mock AdvanceRequestRepository advanceRepo;
    @Mock DeTaiRepository          deTaiRepo;
    @Mock AuditLogRepository       auditLogRepo;
    @Mock NguoiDungRepository      nguoiDungRepo;
    @Mock EmailService             emailService;

    @InjectMocks AdvanceService advanceService;

    private DeTai             topic;
    private NguoiDung         chuNhiem;
    private CustomUserDetails gvActor;
    private CustomUserDetails ketoanActor;

    @BeforeEach
    void setUp() {
        chuNhiem = new NguoiDung();
        chuNhiem.setId(10L);

        // Hạn mức tạm ứng tính trên DeTai.kinhPhi (70%) trừ DeTai.tongTamUngDaGiaiNgan
        topic = new DeTai();
        topic.setId(1L);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(chuNhiem);
        topic.setKinhPhi(new BigDecimal("100000000")); // 100 triệu → hạn mức 70 triệu
        topic.setTongTamUngDaGiaiNgan(BigDecimal.ZERO);

        gvActor = mock(CustomUserDetails.class);
        lenient().when(gvActor.getId()).thenReturn(10L);
        lenient().when(gvActor.getRole()).thenReturn("GIANG_VIEN");

        ketoanActor = mock(CustomUserDetails.class);
        lenient().when(ketoanActor.getId()).thenReturn(2L);
        lenient().when(ketoanActor.getRole()).thenReturn("KE_TOAN");
    }

    // ─────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("createAdvance()")
    class CreateAdvanceTests {

        @Test
        @DisplayName("✅ Tạo tạm ứng thành công — đợt 1")
        void create_success_dot1() {
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            when(advanceRepo.findByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET)).thenReturn(Optional.empty());
            when(advanceRepo.countByTopicId(1L)).thenReturn(0);
            when(advanceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var req = new CreateAdvanceRequest(
                    new BigDecimal("30000000"), // 30 triệu — trong hạn mức
                    "Chi phí thí nghiệm Q1"
            );
            var result = advanceService.createAdvance(1L, req, gvActor);

            assertThat(result.status()).isEqualTo("CHO_DUYET");
            assertThat(result.dotThu()).isEqualTo(1);
            assertThat(result.amount()).isEqualByComparingTo("30000000");
            verify(advanceRepo).save(any(AdvanceRequest.class));
            verify(emailService).guiEmail(eq("ke.toan@rgms.edu.vn"), anyString(), eq("generic"), anyMap());
        }

        @Test
        @DisplayName("✅ Đợt tiếp theo = số đợt hiện có + 1")
        void create_success_nextDot() {
            topic.setTongTamUngDaGiaiNgan(new BigDecimal("30000000"));
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            when(advanceRepo.findByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET)).thenReturn(Optional.empty());
            when(advanceRepo.countByTopicId(1L)).thenReturn(2);
            when(advanceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            // Còn lại 70 - 30 = 40 triệu → 40 triệu vẫn hợp lệ (đúng biên)
            var req = new CreateAdvanceRequest(new BigDecimal("40000000"), "Đợt 3");
            var result = advanceService.createAdvance(1L, req, gvActor);

            assertThat(result.dotThu()).isEqualTo(3);
        }

        @Test
        @DisplayName("❌ 404 — Không tìm thấy đề tài")
        void create_404_topic() {
            when(deTaiRepo.findById(99L)).thenReturn(Optional.empty());

            var req = new CreateAdvanceRequest(new BigDecimal("1000000"), "test");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.createAdvance(99L, req, gvActor));

            assertThat(ex.getStatus().value()).isEqualTo(404);
            assertThat(ex.getMessage()).contains("Không tìm thấy đề tài #99");
        }

        @Test
        @DisplayName("❌ 409 — Đề tài không ở DANG_THUC_HIEN")
        void create_conflict_wrongStatus() {
            topic.setStatus(TopicState.DRAFT);
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));

            var req = new CreateAdvanceRequest(new BigDecimal("1000000"), "test");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.createAdvance(1L, req, gvActor));

            assertThat(ex.getStatus().value()).isEqualTo(409);
        }

        @Test
        @DisplayName("❌ 403 — Không phải chủ nhiệm")
        void create_forbidden_notOwner() {
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            var stranger = mock(CustomUserDetails.class);
            when(stranger.getId()).thenReturn(99L);

            var req = new CreateAdvanceRequest(new BigDecimal("1000000"), "test");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.createAdvance(1L, req, stranger));

            assertThat(ex.getStatus().value()).isEqualTo(403);
        }

        @Test
        @DisplayName("❌ 400 — Vượt hạn mức 70% (BR-11)")
        void create_badRequest_exceedLimit() {
            // Đã giải ngân 65 triệu → hạn mức còn 5 triệu
            topic.setTongTamUngDaGiaiNgan(new BigDecimal("65000000"));
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            when(advanceRepo.findByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET)).thenReturn(Optional.empty());

            var req = new CreateAdvanceRequest(new BigDecimal("10000000"), "vuot han muc");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.createAdvance(1L, req, gvActor));

            assertThat(ex.getStatus().value()).isEqualTo(400);
            assertThat(ex.getMessage()).contains("vượt hạn mức");
            verify(advanceRepo, never()).save(any());
        }

        @Test
        @DisplayName("❌ 409 — Đã có đợt CHO_DUYET")
        void create_conflict_pendingExists() {
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            var pending = new AdvanceRequest();
            pending.setDotThu(1);
            pending.setStatus(AdvanceStatus.CHO_DUYET);
            when(advanceRepo.findByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET))
                    .thenReturn(Optional.of(pending));

            var req = new CreateAdvanceRequest(new BigDecimal("5000000"), "test");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.createAdvance(1L, req, gvActor));

            assertThat(ex.getStatus().value()).isEqualTo(409);
            verify(advanceRepo, never()).save(any());
        }
    }

    // ─────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("reviewAdvance()")
    class ReviewAdvanceTests {

        @Test
        @DisplayName("✅ KE_TOAN duyệt thành công → DA_GIAI_NGAN, cộng dồn đã giải ngân")
        void review_approved_success() {
            topic.setTongTamUngDaGiaiNgan(new BigDecimal("10000000"));
            var entity = new AdvanceRequest();
            entity.setId(5L);
            entity.setTopicId(1L);
            entity.setStatus(AdvanceStatus.CHO_DUYET);
            entity.setDotThu(1);
            entity.setAmount(new BigDecimal("30000000"));
            when(advanceRepo.findById(5L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            when(advanceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var req = new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null);
            var result = advanceService.reviewAdvance(5L, req, ketoanActor);

            assertThat(result.status()).isEqualTo("DA_GIAI_NGAN");
            assertThat(topic.getTongTamUngDaGiaiNgan()).isEqualByComparingTo("40000000");
            verify(deTaiRepo).save(topic);
            verify(advanceRepo).save(entity);
        }

        @Test
        @DisplayName("✅ KE_TOAN từ chối → BI_TU_CHOI với feedback")
        void review_rejected_with_feedback() {
            var entity = new AdvanceRequest();
            entity.setId(6L);
            entity.setTopicId(1L);
            entity.setStatus(AdvanceStatus.CHO_DUYET);
            when(advanceRepo.findById(6L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(1L)).thenReturn(Optional.of(topic));
            when(advanceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var req = new ReviewAdvanceRequest(AdvanceDecision.REJECTED, "Chứng từ chưa đủ");
            var result = advanceService.reviewAdvance(6L, req, ketoanActor);

            assertThat(result.status()).isEqualTo("BI_TU_CHOI");
            assertThat(result.feedback()).isEqualTo("Chứng từ chưa đủ");
            verify(deTaiRepo, never()).save(any());
        }

        @Test
        @DisplayName("❌ 404 — Không tìm thấy đề nghị tạm ứng")
        void review_404() {
            when(advanceRepo.findById(99L)).thenReturn(Optional.empty());

            var req = new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null);
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.reviewAdvance(99L, req, ketoanActor));
            assertThat(ex.getStatus().value()).isEqualTo(404);
        }

        @Test
        @DisplayName("❌ 403 — Không phải KE_TOAN")
        void review_forbidden_notKeToan() {
            var entity = new AdvanceRequest();
            entity.setId(7L);
            entity.setStatus(AdvanceStatus.CHO_DUYET);
            when(advanceRepo.findById(7L)).thenReturn(Optional.of(entity));

            var req = new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null);
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.reviewAdvance(7L, req, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
        }

        @Test
        @DisplayName("❌ 409 — Đã được xử lý (không còn CHO_DUYET)")
        void review_conflict_alreadyProcessed() {
            var entity = new AdvanceRequest();
            entity.setId(8L);
            entity.setStatus(AdvanceStatus.DA_GIAI_NGAN);
            when(advanceRepo.findById(8L)).thenReturn(Optional.of(entity));

            var req = new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null);
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.reviewAdvance(8L, req, ketoanActor));
            assertThat(ex.getStatus().value()).isEqualTo(409);
        }

        @Test
        @DisplayName("❌ Từ chối không có feedback vi phạm BR-14")
        void review_rejected_noFeedback_BR14() {
            var entity = new AdvanceRequest();
            entity.setId(9L);
            entity.setStatus(AdvanceStatus.CHO_DUYET);
            when(advanceRepo.findById(9L)).thenReturn(Optional.of(entity));

            var req = new ReviewAdvanceRequest(AdvanceDecision.REJECTED, "");
            var ex = assertThrows(BusinessException.class,
                    () -> advanceService.reviewAdvance(9L, req, ketoanActor));
            assertThat(ex.getStatus().value()).isEqualTo(400);
            assertThat(ex.getMessage()).contains("lý do từ chối");
        }
    }
}
