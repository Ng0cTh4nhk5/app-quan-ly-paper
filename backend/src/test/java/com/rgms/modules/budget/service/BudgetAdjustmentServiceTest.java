package com.rgms.modules.budget.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.budget.entity.AdjustmentStatus;
import com.rgms.modules.budget.entity.BudgetAdjustmentItem;
import com.rgms.modules.budget.entity.BudgetAdjustmentRequest;
import com.rgms.modules.budget.entity.BudgetProposal;
import com.rgms.modules.budget.repo.BudgetAdjustmentRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BudgetAdjustmentService — Unit Tests")
class BudgetAdjustmentServiceTest {

    @Mock BudgetAdjustmentRepository adjRepo;
    @Mock BudgetProposalRepository   proposalRepo;
    @Mock DeTaiRepository            deTaiRepo;
    @Mock AuditLogRepository         auditLogRepo;
    @Mock NguoiDungRepository        nguoiDungRepo;
    @Mock EmailService               emailService;

    @InjectMocks BudgetAdjustmentService adjService;

    private DeTai             topic;
    private NguoiDung         chuNhiem;
    private CustomUserDetails gvActor;
    private CustomUserDetails nckhActor;

    private List<BudgetAdjustmentService.ItemDto> sampleItems;

    @BeforeEach
    void setUp() {
        chuNhiem = new NguoiDung();
        chuNhiem.setId(40L);

        topic = new DeTai();
        topic.setId(4L);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(chuNhiem);

        gvActor = mock(CustomUserDetails.class);
        lenient().when(gvActor.getId()).thenReturn(40L);
        lenient().when(gvActor.getRole()).thenReturn("GIANG_VIEN");

        nckhActor = mock(CustomUserDetails.class);
        lenient().when(nckhActor.getId()).thenReturn(1L);
        lenient().when(nckhActor.getRole()).thenReturn("NCKH");

        sampleItems = List.of(
                new BudgetAdjustmentService.ItemDto("Chi phí thuê máy", new BigDecimal("10000000"), new BigDecimal("15000000")),
                new BudgetAdjustmentService.ItemDto("Chi phí nhân công",  new BigDecimal("20000000"), new BigDecimal("25000000"))
        );
    }

    @Nested
    @DisplayName("createAdjustment()")
    class CreateTests {

        @Test
        @DisplayName("✅ GV tạo yêu cầu điều chỉnh thành công")
        void create_success() {
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            when(adjRepo.findByTopicIdAndStatus(4L, AdjustmentStatus.PENDING)).thenReturn(Optional.empty());
            when(proposalRepo.findCurrentVersion(4L)).thenReturn(0);
            when(adjRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = adjService.createAdjustment(4L, 0, "Phát sinh chi phí thực tế", sampleItems, gvActor);

            assertThat(result.getStatus()).isEqualTo(AdjustmentStatus.PENDING);
            assertThat(result.getItems()).hasSize(2);
        }

        @Test
        @DisplayName("❌ 404 — Không tìm thấy đề tài")
        void create_404() {
            when(deTaiRepo.findById(99L)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class,
                    () -> adjService.createAdjustment(99L, 0, "test", sampleItems, gvActor));
        }

        @Test
        @DisplayName("❌ 409 — Đề tài không ở DANG_THUC_HIEN")
        void create_conflict_wrongStatus() {
            topic.setStatus(TopicState.DRAFT);
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));

            assertThrows(BusinessException.class,
                    () -> adjService.createAdjustment(4L, 0, "test", sampleItems, gvActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải chủ nhiệm")
        void create_forbidden() {
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            var stranger = mock(CustomUserDetails.class);
            when(stranger.getId()).thenReturn(999L);

            assertThrows(BusinessException.class,
                    () -> adjService.createAdjustment(4L, 0, "test", sampleItems, stranger));
        }

        @Test
        @DisplayName("❌ 409 — Đã có yêu cầu PENDING")
        void create_conflict_pendingExists() {
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            var existing = new BudgetAdjustmentRequest();
            existing.setStatus(AdjustmentStatus.PENDING);
            when(adjRepo.findByTopicIdAndStatus(4L, AdjustmentStatus.PENDING))
                    .thenReturn(Optional.of(existing));

            assertThrows(BusinessException.class,
                    () -> adjService.createAdjustment(4L, 0, "test", sampleItems, gvActor));
        }

        @Test
        @DisplayName("❌ 409 — Optimistic Locking: basedOnVersion đã cũ (ADR-004)")
        void create_optimisticLock_staleVersion() {
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            when(adjRepo.findByTopicIdAndStatus(4L, AdjustmentStatus.PENDING)).thenReturn(Optional.empty());
            when(proposalRepo.findCurrentVersion(4L)).thenReturn(2);

            var ex = assertThrows(BusinessException.class,
                    () -> adjService.createAdjustment(4L, 1, "test", sampleItems, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(409);
            verify(adjRepo, never()).save(any());
        }
    }

    @Nested
    @DisplayName("withdrawAdjustment()")
    class WithdrawTests {

        @Test
        @DisplayName("✅ GV rút yêu cầu PENDING thành công")
        void withdraw_success() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(20L);
            entity.setTopicId(4L);
            entity.setStatus(AdjustmentStatus.PENDING);
            when(adjRepo.findById(20L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            when(adjRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = adjService.withdrawAdjustment(20L, gvActor);

            assertThat(result.getStatus()).isEqualTo(AdjustmentStatus.WITHDRAWN);
        }

        @Test
        @DisplayName("❌ 409 — Không thể rút yêu cầu đã APPROVED")
        void withdraw_conflict_approved() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(21L);
            entity.setTopicId(4L);
            entity.setStatus(AdjustmentStatus.APPROVED);
            when(adjRepo.findById(21L)).thenReturn(Optional.of(entity));

            assertThrows(BusinessException.class,
                    () -> adjService.withdrawAdjustment(21L, gvActor));
        }
    }

    @Nested
    @DisplayName("reviewAdjustment()")
    class ReviewTests {

        @Test
        @DisplayName("✅ NCKH approved → APPROVED")
        void review_approved() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(30L);
            entity.setTopicId(4L);
            entity.setStatus(AdjustmentStatus.PENDING);
            var item = new BudgetAdjustmentItem();
            item.setAdjustment(entity);
            item.setItemName("Chi phí thuê máy");
            item.setOldAmount(new BigDecimal("10000000"));
            item.setNewAmount(new BigDecimal("15000000"));
            entity.getItems().add(item);
            when(adjRepo.findById(30L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            when(proposalRepo.findCurrentVersion(4L)).thenReturn(1);
            when(adjRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = adjService.reviewAdjustment(30L, true, null, nckhActor);
            assertThat(result.getStatus()).isEqualTo(AdjustmentStatus.APPROVED);

            // ADR-004: duyệt → tạo BudgetProposal version mới
            var captor = ArgumentCaptor.forClass(BudgetProposal.class);
            verify(proposalRepo).save(captor.capture());
            assertThat(captor.getValue().getVersion()).isEqualTo(2);
            assertThat(captor.getValue().getTotalAmount()).isEqualByComparingTo("15000000");
            assertThat(captor.getValue().getAdjustmentRequestId()).isEqualTo(30L);
        }

        @Test
        @DisplayName("✅ NCKH rejected với feedback → REJECTED")
        void review_rejected() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(31L);
            entity.setTopicId(4L);
            entity.setStatus(AdjustmentStatus.PENDING);
            when(adjRepo.findById(31L)).thenReturn(Optional.of(entity));
            when(deTaiRepo.findById(4L)).thenReturn(Optional.of(topic));
            when(adjRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = adjService.reviewAdjustment(31L, false, "Phần chi phí X không hợp lý", nckhActor);
            assertThat(result.getStatus()).isEqualTo(AdjustmentStatus.REJECTED);
            assertThat(result.getFeedback()).isEqualTo("Phần chi phí X không hợp lý");
            verify(proposalRepo, never()).save(any());
        }

        @Test
        @DisplayName("❌ REJECTED không feedback vi phạm BR-14")
        void review_rejected_noFeedback() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(32L);
            entity.setStatus(AdjustmentStatus.PENDING);
            when(adjRepo.findById(32L)).thenReturn(Optional.of(entity));

            assertThrows(BusinessException.class,
                    () -> adjService.reviewAdjustment(32L, false, "", nckhActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải NCKH")
        void review_forbidden_notNckh() {
            var entity = new BudgetAdjustmentRequest();
            entity.setId(33L);
            entity.setStatus(AdjustmentStatus.PENDING);

            var ex = assertThrows(BusinessException.class,
                    () -> adjService.reviewAdjustment(33L, true, null, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
            verifyNoInteractions(adjRepo);
        }
    }
}
