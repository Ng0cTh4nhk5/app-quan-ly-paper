package com.rgms.modules.giahan.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.detai.entity.*;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.AfterCommitEmailService;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.entity.*;
import com.rgms.modules.giahan.mapper.ExtensionMapper;
import com.rgms.modules.giahan.repo.ExtensionRequestRepository;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExtensionServiceTest {

    @Mock ExtensionRequestRepository extensionRepository;
    @Mock DeTaiRepository deTaiRepository;
    @Mock HopDongRepository hopDongRepository;
    @Mock DetaiNguoiDungRepository userRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock ExtensionMapper mapper;
    @Mock AfterCommitEmailService emailService;
    @InjectMocks ExtensionService service;

    private DeTai topic;
    private HopDong contract;
    private NguoiDung owner;
    private final CustomUserDetails gv = principal(10L, "GIANG_VIEN");
    private final CustomUserDetails nckh = principal(20L, "NCKH");

    @BeforeEach
    void setUp() {
        owner = user(10L, "GIANG_VIEN", "gv@test.local");
        topic = new DeTai();
        topic.setId(1L); topic.setMaSo("NCKH-2026-0001"); topic.setTenDeTai("Topic");
        topic.setStatus(TopicState.DANG_THUC_HIEN); topic.setChuNhiem(owner);
        topic.setNgayKetThuc(LocalDate.of(2026, 12, 31));
        contract = HopDong.builder().id(2L).deTaiId(1L)
                .ngayKetThuc(LocalDate.of(2026, 12, 31)).build();
    }

    @Test
    void listByTopic_ownerGetsHistory() {
        ExtensionRequest entity = pending();
        ExtensionSummaryResponse response = mock(ExtensionSummaryResponse.class);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(extensionRepository.findByTopicIdOrderByRequestedAtDesc(1L)).thenReturn(List.of(entity));
        when(mapper.toSummary(entity)).thenReturn(response);
        assertThat(service.listByTopic(1L, gv)).containsExactly(response);
    }

    @Test
    void listByTopic_wrongOwnerForbidden() {
        topic.setChuNhiem(user(99L, "GIANG_VIEN", "other@test.local"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.listByTopic(1L, gv));
        verifyNoInteractions(extensionRepository);
    }

    @Test
    void createExtension_persistsAuditAndEmail() {
        CreateExtensionRequest request = new CreateExtensionRequest(LocalDate.of(2027, 3, 31), "Thiết bị hỏng");
        ExtensionDetailResponse response = mock(ExtensionDetailResponse.class);
        NguoiDung nckhUser = user(20L, "NCKH", "nckh@test.local");
        stubTopicContract();
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));
        when(extensionRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ExtensionRequest saved = inv.getArgument(0); saved.setId(3L); return saved;
        });
        when(mapper.toDetail(any())).thenReturn(response);
        when(userRepository.findByVaiTro("NCKH")).thenReturn(List.of(nckhUser));

        assertThat(service.createExtension(1L, request, gv)).isSameAs(response);
        verify(extensionRepository).saveAndFlush(argThat(e -> e.getStatus() == ExtensionStatus.PENDING
                && e.getPreviousEndDate().equals(LocalDate.of(2026, 12, 31))));
        verify(auditLogRepository).save(argThat(log -> "TAO_GIA_HAN".equals(log.getHanhDong())));
        verify(emailService).send(eq("nckh@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void createExtension_missingEntityFailsFirst() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.now().plusDays(1), "reason"), gv))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(hopDongRepository, extensionRepository);
    }

    @Test
    void createExtension_wrongRoleForbidden() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.of(2027, 1, 1), "reason"), nckh));
        verifyNoInteractions(hopDongRepository, extensionRepository);
    }

    @Test
    void createExtension_wrongStatusForbidden() {
        topic.setStatus(TopicState.DRAFT);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.of(2027, 1, 1), "reason"), gv));
        verifyNoInteractions(hopDongRepository, extensionRepository);
    }

    @Test
    void createExtension_wrongOwnerForbidden() {
        topic.setChuNhiem(user(99L, "GIANG_VIEN", "other@test.local"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.of(2027, 1, 1), "reason"), gv));
    }

    @Test
    void createExtension_dateMustBeAfterCurrentContract() {
        stubTopicContract();
        BusinessException error = catchThrowableOfType(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.of(2026, 12, 31), "reason"), gv), BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("INVALID_DATE");
    }

    @Test
    void createExtension_pendingConflict() {
        stubTopicContract();
        when(extensionRepository.existsByTopicIdAndStatus(1L, ExtensionStatus.PENDING)).thenReturn(true);
        BusinessException error = catchThrowableOfType(() -> service.createExtension(1L,
                new CreateExtensionRequest(LocalDate.of(2027, 1, 1), "reason"), gv), BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("EXTENSION_CONFLICT");
    }

    @Test
    void reviewExtension_approvedUpdatesContractAndTopic() {
        ExtensionRequest entity = pending();
        NguoiDung reviewer = user(20L, "NCKH", "nckh@test.local");
        stubReview(entity, reviewer);
        when(extensionRepository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toDetail(entity)).thenReturn(mock(ExtensionDetailResponse.class));

        service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, LocalDate.of(2027, 2, 28)), nckh);

        assertThat(entity.getStatus()).isEqualTo(ExtensionStatus.APPROVED);
        assertThat(contract.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(topic.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 2, 28));
        verify(hopDongRepository).save(contract);
        verify(deTaiRepository).save(topic);
        verify(auditLogRepository).save(argThat(log -> "DUYET_GIA_HAN".equals(log.getHanhDong())));
        verify(emailService).send(eq("gv@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void reviewExtension_usesProposedDateWhenNewDateOmitted() {
        ExtensionRequest entity = pending();
        stubReview(entity, user(20L, "NCKH", "nckh@test.local"));
        when(extensionRepository.saveAndFlush(entity)).thenReturn(entity);

        service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null), nckh);
        assertThat(entity.getApprovedEndDate()).isEqualTo(entity.getProposedEndDate());
    }

    @Test
    void reviewExtension_doesNotRequireApprovedDateAtLeastProposedDate() {
        ExtensionRequest entity = pending();
        stubReview(entity, user(20L, "NCKH", "nckh@test.local"));
        when(extensionRepository.saveAndFlush(entity)).thenReturn(entity);

        service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, LocalDate.of(2027, 1, 15)), nckh);
        assertThat(entity.getApprovedEndDate()).isBefore(entity.getProposedEndDate());
    }

    @Test
    void reviewExtension_rejectRequiresFeedback() {
        ExtensionRequest entity = pending();
        when(extensionRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));
        BusinessException error = catchThrowableOfType(() -> service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.REJECTED, " ", null), nckh), BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("VALIDATION_ERROR");
        verify(extensionRepository, never()).saveAndFlush(any());
    }

    @Test
    void reviewExtension_rejectedPersistsFeedbackAuditAndEmail() {
        ExtensionRequest entity = pending();
        stubReview(entity, user(20L, "NCKH", "nckh@test.local"));
        when(extensionRepository.saveAndFlush(entity)).thenReturn(entity);

        service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.REJECTED, "Chưa đủ căn cứ", null), nckh);
        assertThat(entity.getStatus()).isEqualTo(ExtensionStatus.REJECTED);
        assertThat(entity.getFeedback()).isEqualTo("Chưa đủ căn cứ");
        verify(auditLogRepository).save(argThat(log -> "TU_CHOI_GIA_HAN".equals(log.getHanhDong())));
        verify(emailService).send(eq("gv@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void reviewExtension_wrongRoleRejectedBeforeStatus() {
        ExtensionRequest entity = pending();
        when(extensionRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        assertForbidden(() -> service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null), gv));
    }

    @Test
    void reviewExtension_secondReviewConflicts() {
        ExtensionRequest entity = pending();
        entity.setStatus(ExtensionStatus.APPROVED);
        when(extensionRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        BusinessException error = catchThrowableOfType(() -> service.reviewExtension(3L,
                new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null), nckh), BusinessException.class);
        assertThat(error.getErrorCode()).isEqualTo("EXTENSION_ALREADY_REVIEWED");
    }

    @Test
    void bulkExtend_updatesEveryRunningTopicAuditsAndEmails() {
        when(deTaiRepository.findAllByStatus(TopicState.DANG_THUC_HIEN)).thenReturn(List.of(topic));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));

        BulkExtensionResponse response = service.bulkExtend(new BulkExtensionRequest(30, "Thiên tai"), nckh);

        assertThat(response.affectedCount()).isEqualTo(1);
        assertThat(contract.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 1, 30));
        assertThat(topic.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 1, 30));
        verify(auditLogRepository).save(argThat(log ->
                "GIA_HAN_HANG_LOAT".equals(log.getHanhDong()) && "WARNING".equals(log.getSeverity())));
        verify(emailService).send(eq("gv@test.local"), anyString(), eq("generic"), anyMap());
    }

    @Test
    void bulkExtend_wrongRoleHasNoMutations() {
        assertForbidden(() -> service.bulkExtend(new BulkExtensionRequest(30, "reason"), gv));
        verifyNoInteractions(deTaiRepository, hopDongRepository, auditLogRepository, emailService);
    }

    private void stubTopicContract() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));
    }

    private void stubReview(ExtensionRequest entity, NguoiDung reviewer) {
        when(extensionRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic));
        when(hopDongRepository.findByDeTaiId(1L)).thenReturn(Optional.of(contract));
        when(userRepository.findById(20L)).thenReturn(Optional.of(reviewer));
    }

    private ExtensionRequest pending() {
        return ExtensionRequest.builder().id(3L).topicId(1L)
                .proposedEndDate(LocalDate.of(2027, 3, 31))
                .previousEndDate(LocalDate.of(2026, 12, 31))
                .reason("reason").status(ExtensionStatus.PENDING).requestedBy(owner).build();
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
