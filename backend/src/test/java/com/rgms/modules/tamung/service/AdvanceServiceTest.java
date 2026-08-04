package com.rgms.modules.tamung.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.entity.*;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.tamung.dto.*;
import com.rgms.modules.tamung.entity.*;
import com.rgms.modules.tamung.mapper.AdvanceMapper;
import com.rgms.modules.tamung.repo.AdvanceRequestRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdvanceServiceTest {

    @Mock AdvanceRequestRepository advanceRepository;
    @Mock DeTaiRepository deTaiRepository;
    @Mock HopDongRepository hopDongRepository;
    @Mock DetaiNguoiDungRepository userRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock AdvanceMapper mapper;
    @Mock AfterCommitEmailService emailService;
    @InjectMocks AdvanceService service;

    private DeTai topic;
    private HopDong contract;
    private NguoiDung owner;
    private final CustomUserDetails gv = principal(10L, "GIANG_VIEN");
    private final CustomUserDetails accounting = principal(20L, "PHONG_KE_TOAN");

    @BeforeEach
    void setUp() {
        owner = user(10L, "GIANG_VIEN", "gv@test.local");
        topic = new DeTai();
        topic.setId(1L);
        topic.setMaSo("NCKH-2026-0001");
        topic.setTenDeTai("Test topic");
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(owner);
        topic.setTongTamUngDaGiaiNgan(new BigDecimal("100"));
        contract = HopDong.builder()
                .id(2L).deTaiId(1L).kinhPhi(new BigDecimal("1000"))
                .tyLeTamUng(new BigDecimal("0.50")).build();
    }

    @Test
    void listByTopic_ownerReturnsMappedHistory() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.CHO_DUYET, new BigDecimal("100"));
        AdvanceResponse response = response(entity);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(advanceRepository.findByTopicIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(entity));
        when(mapper.toResponse(entity)).thenReturn(response);

        assertThat(service.listByTopic(1L, gv)).containsExactly(response);
    }

    @Test
    void listByTopic_wrongOwnerIsForbidden() {
        topic.setChuNhiem(user(99L, "GIANG_VIEN", "other@test.local"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));

        assertThatCode(() -> service.listByTopic(1L, gv))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(advanceRepository);
    }

    @Test
    void createAdvance_persistsAuditAndNotifiesAccounting() {
        CreateAdvanceRequest request = new CreateAdvanceRequest(new BigDecimal("200"), "Mua vật tư");
        AdvanceResponse response = mock(AdvanceResponse.class);
        NguoiDung accountant = user(20L, "PHONG_KE_TOAN", "kt@test.local");
        stubCreateBase();
        when(advanceRepository.findMaxDotThuByTopicId(1L)).thenReturn(2);
        when(advanceRepository.saveAndFlush(any())).thenAnswer(inv -> {
            AdvanceRequest saved = inv.getArgument(0);
            saved.setId(3L);
            return saved;
        });
        when(mapper.toResponse(any())).thenReturn(response);
        when(userRepository.findByVaiTro("PHONG_KE_TOAN")).thenReturn(List.of(accountant));

        assertThat(service.createAdvance(1L, request, gv)).isSameAs(response);

        ArgumentCaptor<AdvanceRequest> entity = ArgumentCaptor.forClass(AdvanceRequest.class);
        verify(advanceRepository).saveAndFlush(entity.capture());
        assertThat(entity.getValue().getDotThu()).isEqualTo(3);
        assertThat(entity.getValue().getStatus()).isEqualTo(AdvanceStatus.CHO_DUYET);
        verify(auditLogRepository).save(argThat(log -> "TAO_TAM_UNG".equals(log.getHanhDong())));
        verify(emailService).send(eq("kt@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void createAdvance_missingTopicFailsFirst() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createAdvance(1L, new CreateAdvanceRequest(BigDecimal.ONE, null), gv))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(hopDongRepository, advanceRepository);
    }

    @Test
    void createAdvance_wrongRoleStopsBeforeBusinessRepositories() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createAdvance(1L,
                new CreateAdvanceRequest(BigDecimal.ONE, null), accounting));
        verifyNoInteractions(hopDongRepository, advanceRepository);
    }

    @Test
    void createAdvance_wrongStatusStopsBeforeOwnershipAndRules() {
        topic.setStatus(TopicState.DRAFT);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createAdvance(1L,
                new CreateAdvanceRequest(BigDecimal.ONE, null), gv));
        verifyNoInteractions(hopDongRepository, advanceRepository);
    }

    @Test
    void createAdvance_wrongOwnerStopsBeforeRules() {
        topic.setChuNhiem(user(99L, "GIANG_VIEN", "other@test.local"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createAdvance(1L,
                new CreateAdvanceRequest(BigDecimal.ONE, null), gv));
        verifyNoInteractions(hopDongRepository, advanceRepository);
    }

    @Test
    void createAdvance_nonPositiveAmountRejected() {
        stubTopicAndContract();
        BusinessException error = catchThrowableOfType(
                () -> service.createAdvance(1L, new CreateAdvanceRequest(BigDecimal.ZERO, null), gv),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("VALIDATION_ERROR");
        verify(advanceRepository, never()).saveAndFlush(any());
    }

    @Test
    void createAdvance_pendingExistsRejected() {
        stubTopicAndContract();
        when(advanceRepository.existsByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET)).thenReturn(true);
        BusinessException error = catchThrowableOfType(
                () -> service.createAdvance(1L, new CreateAdvanceRequest(BigDecimal.ONE, null), gv),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("ADVANCE_PENDING_EXISTS");
    }

    @Test
    void createAdvance_exceedingContractLimitRejected() {
        stubCreateBase();
        BusinessException error = catchThrowableOfType(
                () -> service.createAdvance(1L, new CreateAdvanceRequest(new BigDecimal("401"), null), gv),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("ADVANCE_EXCEEDS_LIMIT");
        verify(advanceRepository, never()).saveAndFlush(any());
    }

    @Test
    void reviewAdvance_approvedUpdatesTopicAuditAndEmail() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.CHO_DUYET, new BigDecimal("200"));
        NguoiDung reviewer = user(20L, "PHONG_KE_TOAN", "kt@test.local");
        when(advanceRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(userRepository.findById(20L)).thenReturn(Optional.of(reviewer));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));
        when(advanceRepository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toResponse(entity)).thenReturn(response(entity));

        service.reviewAdvance(3L, new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null), accounting);

        assertThat(entity.getStatus()).isEqualTo(AdvanceStatus.DA_GIAI_NGAN);
        assertThat(topic.getTongTamUngDaGiaiNgan()).isEqualByComparingTo("300");
        verify(deTaiRepository).save(topic);
        verify(auditLogRepository).save(argThat(log -> "DUYET_TAM_UNG".equals(log.getHanhDong())));
        verify(emailService).send(eq("gv@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void reviewAdvance_rejectedRequiresFeedback() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.CHO_DUYET, new BigDecimal("200"));
        when(advanceRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));

        BusinessException error = catchThrowableOfType(
                () -> service.reviewAdvance(3L,
                        new ReviewAdvanceRequest(AdvanceDecision.REJECTED, " "), accounting),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("VALIDATION_ERROR");
        verify(advanceRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditLogRepository, emailService);
    }

    @Test
    void reviewAdvance_rejectedPersistsFeedbackAndWarningAudit() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.CHO_DUYET, new BigDecimal("200"));
        NguoiDung reviewer = user(20L, "PHONG_KE_TOAN", "kt@test.local");
        when(advanceRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(userRepository.findById(20L)).thenReturn(Optional.of(reviewer));
        when(advanceRepository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toResponse(entity)).thenReturn(response(entity));

        service.reviewAdvance(3L, new ReviewAdvanceRequest(AdvanceDecision.REJECTED, "Thiếu chứng từ"), accounting);

        assertThat(entity.getStatus()).isEqualTo(AdvanceStatus.BI_TU_CHOI);
        assertThat(entity.getFeedback()).isEqualTo("Thiếu chứng từ");
        verify(auditLogRepository).save(argThat(log ->
                "TU_CHOI_TAM_UNG".equals(log.getHanhDong()) && "WARNING".equals(log.getSeverity())));
        verify(emailService).send(eq("gv@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void reviewAdvance_wrongRoleRejectedBeforeStatusRule() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.CHO_DUYET, new BigDecimal("200"));
        when(advanceRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.reviewAdvance(3L,
                new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null), gv));
        verify(userRepository, never()).findById(anyLong());
    }

    @Test
    void reviewAdvance_secondReviewConflicts() {
        AdvanceRequest entity = advance(3L, AdvanceStatus.DA_GIAI_NGAN, new BigDecimal("200"));
        when(advanceRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        BusinessException error = catchThrowableOfType(
                () -> service.reviewAdvance(3L,
                        new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null), accounting),
                BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("ADVANCE_ALREADY_REVIEWED");
    }

    private void stubCreateBase() {
        stubTopicAndContract();
        when(advanceRepository.existsByTopicIdAndStatus(1L, AdvanceStatus.CHO_DUYET)).thenReturn(false);
    }

    private void stubTopicAndContract() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));
    }

    private AdvanceRequest advance(Long id, AdvanceStatus status, BigDecimal amount) {
        return AdvanceRequest.builder().id(id).topicId(1L).dotThu(1).amount(amount).status(status).build();
    }

    private AdvanceResponse response(AdvanceRequest entity) {
        return new AdvanceResponse(entity.getId(), entity.getTopicId(), entity.getDotThu(), entity.getAmount(),
                entity.getPurpose(), entity.getStatus().name(), entity.getFeedback(), null, null, null);
    }

    private void assertForbidden(ThrowingCallable callable) {
        assertThatThrownBy(callable).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private static CustomUserDetails principal(Long id, String role) {
        return new CustomUserDetails(id, "user" + id, "password", role, true, false);
    }

    private static NguoiDung user(Long id, String role, String email) {
        NguoiDung user = new NguoiDung();
        user.setId(id); user.setVaiTro(role); user.setEmail(email); user.setHoTen("User " + id);
        return user;
    }
}
