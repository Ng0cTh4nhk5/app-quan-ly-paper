package com.rgms.modules.budget.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.budget.dto.*;
import com.rgms.modules.budget.entity.*;
import com.rgms.modules.budget.mapper.BudgetMapper;
import com.rgms.modules.budget.repo.BudgetAdjustmentRequestRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.budget.repo.SettlementRequestRepository;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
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
class BudgetAdjustmentServiceTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock BudgetProposalRepository budgetProposalRepository;
    @Mock BudgetAdjustmentRequestRepository adjustmentRepository;
    @Mock SettlementRequestRepository settlementRequestRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock EmailService emailService;
    @Spy BudgetMapper budgetMapper = new BudgetMapper();

    @InjectMocks BudgetAdjustmentService service;

    private NguoiDung lecturer;
    private NguoiDung nckh;
    private DeTai topic;
    private BudgetProposal proposal;
    private BudgetProposalItem proposalItem;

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

        proposal = new BudgetProposal();
        proposal.setId(20L);
        proposal.setDeTai(topic);
        proposal.setVersion(2);
        proposal.setStatus(BudgetProposalStatus.APPROVED);
        proposal.setTotalProposed(new BigDecimal("20000000.00"));
        proposal.setTotalApproved(new BigDecimal("30000000.00"));

        proposalItem = new BudgetProposalItem();
        proposalItem.setId(30L);
        proposalItem.setProposal(proposal);
        proposalItem.setCategory("Vật tư");
        proposalItem.setItemName("Vật tư nghiên cứu");
        proposalItem.setQuantity(BigDecimal.ONE);
        proposalItem.setUnit("gói");
        proposalItem.setUnitPrice(new BigDecimal("20000000.00"));
        proposalItem.setProposedAmount(new BigDecimal("20000000.00"));
        proposalItem.setApprovedAmount(new BigDecimal("20000000.00"));
        proposal.getItems().add(proposalItem);
    }

    @Test
    void createAdjustment_validRequest_createsPendingSnapshot() {
        stubCreateGuards();
        when(nguoiDungRepository.findByVaiTro("NCKH")).thenReturn(List.of(nckh));
        when(adjustmentRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            BudgetAdjustmentRequest saved = invocation.getArgument(0);
            saved.setId(40L);
            return saved;
        });

        BudgetAdjustmentDetail result = service.createAdjustment(
                10L, createRequest("25000000"), 1L);

        ArgumentCaptor<BudgetAdjustmentRequest> captor =
                ArgumentCaptor.forClass(BudgetAdjustmentRequest.class);
        verify(adjustmentRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(BudgetAdjustmentStatus.PENDING);
        assertThat(captor.getValue().getBaseProposal()).isSameAs(proposal);
        assertThat(captor.getValue().getItems()).hasSize(1);
        assertThat(captor.getValue().getItems().get(0).getOldAmount())
                .isEqualByComparingTo("20000000.00");
        assertThat(result.getLines().get(0).getNewAmount()).isEqualByComparingTo("25000000.00");
        verify(auditLogRepository).save(any());
        verify(emailService).guiEmail(eq("nckh@test.com"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void createAdjustment_withoutActualChange_returns400() {
        stubCreateGuards();

        assertThatThrownBy(() -> service.createAdjustment(
                10L, createRequest("20000000"), 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });
        verify(adjustmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void createAdjustment_withStaleProposalVersion_returns409() {
        stubCreateGuards();
        CreateAdjustmentRequest request = createRequest("25000000");
        request.setBasedOnProposalVersion(1);

        assertThatThrownBy(() -> service.createAdjustment(10L, request, 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("OPTIMISTIC_LOCK_CONFLICT");
                });
    }

    @Test
    void createAdjustment_whenPendingExists_returns409() {
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        when(adjustmentRepository.existsByDeTai_IdAndStatus(
                10L, BudgetAdjustmentStatus.PENDING)).thenReturn(true);

        assertThatThrownBy(() -> service.createAdjustment(10L, createRequest("25000000"), 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("ADJUSTMENT_CONFLICT");
                });
        verifyNoInteractions(budgetProposalRepository);
    }

    @Test
    void createAdjustment_whenSettlementPending_returns409() {
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        when(adjustmentRepository.existsByDeTai_IdAndStatus(
                10L, BudgetAdjustmentStatus.PENDING)).thenReturn(false);
        when(settlementRequestRepository.existsByDeTai_IdAndStatusIn(eq(10L), anyCollection()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.createAdjustment(10L, createRequest("25000000"), 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("SETTLEMENT_CONFLICT");
                });
        verifyNoInteractions(budgetProposalRepository);
    }

    @Test
    void createAdjustment_whenTopicWrongState_returns403() {
        topic.setStatus(TopicState.DANG_LAP_HOP_DONG);
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));

        assertThatThrownBy(() -> service.createAdjustment(10L, createRequest("25000000"), 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getErrorCode()).isEqualTo("ADJUSTMENT_NOT_ALLOWED");
                });
        verifyNoInteractions(budgetProposalRepository, adjustmentRepository, settlementRequestRepository);
    }

    @Test
    void withdrawAdjustment_whenPending_marksWithdrawnAndAudits() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));

        BudgetMessageResponse response = service.withdrawAdjustment(40L, 1L);

        assertThat(adjustment.getStatus()).isEqualTo(BudgetAdjustmentStatus.WITHDRAWN);
        assertThat(response.getMessage()).isEqualTo("Yêu cầu điều chỉnh đã được rút lại.");
        verify(adjustmentRepository).saveAndFlush(adjustment);
        verify(auditLogRepository).save(any());
    }

    @Test
    void withdrawAdjustment_whenAlreadyProcessed_returns409() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        adjustment.setStatus(BudgetAdjustmentStatus.APPROVED);
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));

        assertThatThrownBy(() -> service.withdrawAdjustment(40L, 1L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("ADJUSTMENT_NOT_PENDING");
                });
        verify(adjustmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void reviewRejected_withoutFeedback_returns400AndKeepsProposal() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));
        ReviewAdjustmentRequest request = review(AdjustmentDecision.REJECTED, " ");

        assertThatThrownBy(() -> service.reviewAdjustment(40L, request, 2L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(budgetProposalRepository);
    }

    @Test
    void reviewRejected_withFeedback_doesNotCreateProposalVersion() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));

        BudgetAdjustmentDetail result = service.reviewAdjustment(
                40L, review(AdjustmentDecision.REJECTED, "Tổng chưa hợp lý"), 2L);

        assertThat(result.getStatus()).isEqualTo(BudgetAdjustmentStatus.REJECTED);
        assertThat(adjustment.getFeedback()).isEqualTo("Tổng chưa hợp lý");
        verify(budgetProposalRepository, never()).saveAndFlush(any());
        verify(emailService).guiEmail(eq("gv@test.com"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void reviewApproved_clonesProposalAndBumpsVersion() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));
        when(budgetProposalRepository.findFirstByDeTai_IdAndStatusOrderByVersionDesc(
                10L, BudgetProposalStatus.APPROVED)).thenReturn(Optional.of(proposal));
        when(budgetProposalRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            BudgetProposal saved = invocation.getArgument(0);
            saved.setId(21L);
            return saved;
        });

        BudgetAdjustmentDetail result = service.reviewAdjustment(
                40L, review(AdjustmentDecision.APPROVED, null), 2L);

        ArgumentCaptor<BudgetProposal> captor = ArgumentCaptor.forClass(BudgetProposal.class);
        verify(budgetProposalRepository).saveAndFlush(captor.capture());
        BudgetProposal newProposal = captor.getValue();
        assertThat(newProposal.getVersion()).isEqualTo(3);
        assertThat(newProposal.getItems()).hasSize(1);
        assertThat(newProposal.getItems().get(0).getApprovedAmount())
                .isEqualByComparingTo("25000000.00");
        assertThat(result.getStatus()).isEqualTo(BudgetAdjustmentStatus.APPROVED);
        assertThat(result.getNewProposalVersion()).isEqualTo(3);
    }

    @Test
    void reviewApproved_whenTotalExceedsApproved_returns400() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        proposal.setTotalApproved(new BigDecimal("24000000.00"));
        when(adjustmentRepository.findById(40L)).thenReturn(Optional.of(adjustment));
        when(nguoiDungRepository.findById(2L)).thenReturn(Optional.of(nckh));
        when(budgetProposalRepository.findFirstByDeTai_IdAndStatusOrderByVersionDesc(
                10L, BudgetProposalStatus.APPROVED)).thenReturn(Optional.of(proposal));

        assertThatThrownBy(() -> service.reviewAdjustment(
                40L, review(AdjustmentDecision.APPROVED, null), 2L))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getErrorCode()).isEqualTo("BUDGET_EXCEEDS_APPROVED");
                });
        verify(budgetProposalRepository, never()).saveAndFlush(any());
    }

    @Test
    void listBudgetAdjustments_asOwner_returnsHistory() {
        BudgetAdjustmentRequest adjustment = pendingAdjustment();
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        when(adjustmentRepository.findByDeTai_IdOrderByRequestedAtDesc(10L))
                .thenReturn(List.of(adjustment));

        List<BudgetAdjustmentSummary> result = service.listBudgetAdjustments(10L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(BudgetAdjustmentStatus.PENDING);
    }

    private void stubCreateGuards() {
        when(deTaiRepository.findById(10L)).thenReturn(Optional.of(topic));
        when(nguoiDungRepository.findById(1L)).thenReturn(Optional.of(lecturer));
        when(adjustmentRepository.existsByDeTai_IdAndStatus(
                10L, BudgetAdjustmentStatus.PENDING)).thenReturn(false);
        when(settlementRequestRepository.existsByDeTai_IdAndStatusIn(eq(10L), anyCollection()))
                .thenReturn(false);
        when(budgetProposalRepository.findFirstByDeTai_IdAndStatusOrderByVersionDesc(
                10L, BudgetProposalStatus.APPROVED)).thenReturn(Optional.of(proposal));
    }

    private BudgetAdjustmentRequest pendingAdjustment() {
        BudgetAdjustmentRequest adjustment = new BudgetAdjustmentRequest();
        adjustment.setId(40L);
        adjustment.setDeTai(topic);
        adjustment.setBaseProposal(proposal);
        adjustment.setReason("Điều chỉnh vật tư");
        adjustment.setStatus(BudgetAdjustmentStatus.PENDING);
        adjustment.setRequestedBy(lecturer);

        BudgetAdjustmentItem item = new BudgetAdjustmentItem();
        item.setId(50L);
        item.setLineItem(proposalItem);
        item.setOldAmount(new BigDecimal("20000000.00"));
        item.setNewAmount(new BigDecimal("25000000.00"));
        adjustment.addItem(item);
        return adjustment;
    }

    private CreateAdjustmentRequest createRequest(String amount) {
        AdjustmentLineItemRequest line = new AdjustmentLineItemRequest();
        line.setBudgetLineItemId(30L);
        line.setNewAmount(new BigDecimal(amount));
        line.setJustification("Giá vật tư tăng");

        CreateAdjustmentRequest request = new CreateAdjustmentRequest();
        request.setReason("Điều chỉnh vật tư");
        request.setBasedOnProposalVersion(2);
        request.setLines(List.of(line));
        return request;
    }

    private ReviewAdjustmentRequest review(AdjustmentDecision decision, String feedback) {
        ReviewAdjustmentRequest request = new ReviewAdjustmentRequest();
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
