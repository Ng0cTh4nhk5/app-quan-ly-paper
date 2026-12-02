package com.rgms.modules.giahan.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.HopDongRepository;
import com.rgms.modules.giahan.dto.*;
import com.rgms.modules.giahan.entity.ExtensionRequest;
import com.rgms.modules.giahan.entity.ExtensionStatus;
import com.rgms.modules.giahan.repo.ExtensionRequestRepository;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExtensionService — Unit Tests")
class ExtensionServiceTest {

    @Mock ExtensionRequestRepository extRepo;
    @Mock DeTaiRepository            deTaiRepo;
    @Mock HopDongRepository          hopDongRepo;
    @Mock AuditLogRepository         auditLogRepo;
    @Mock NguoiDungRepository        nguoiDungRepo;
    @Mock EmailService               emailService;

    @InjectMocks ExtensionService extensionService;

    private DeTai             topic;
    private NguoiDung         chuNhiem;
    private HopDong           hopDong;
    private CustomUserDetails gvActor;
    private CustomUserDetails nckhActor;

    @BeforeEach
    void setUp() {
        chuNhiem = new NguoiDung();
        chuNhiem.setId(20L);

        topic = new DeTai();
        topic.setId(2L);
        topic.setStatus(TopicState.DANG_THUC_HIEN);
        topic.setChuNhiem(chuNhiem);

        hopDong = new HopDong();
        hopDong.setDeTaiId(2L);
        hopDong.setNgayKetThuc(LocalDate.of(2026, 12, 31));

        gvActor = mock(CustomUserDetails.class);
        lenient().when(gvActor.getId()).thenReturn(20L);
        lenient().when(gvActor.getRole()).thenReturn("GIANG_VIEN");

        nckhActor = mock(CustomUserDetails.class);
        lenient().when(nckhActor.getId()).thenReturn(1L);
        lenient().when(nckhActor.getRole()).thenReturn("NCKH");
    }

    @Nested
    @DisplayName("createExtension()")
    class CreateExtensionTests {

        @Test
        @DisplayName("✅ GV tạo đề nghị gia hạn thành công")
        void create_success() {
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));
            when(hopDongRepo.findByDeTaiId(2L)).thenReturn(Optional.of(hopDong));
            when(extRepo.findByTopicIdAndStatus(2L, ExtensionStatus.PENDING)).thenReturn(Optional.empty());
            when(extRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var req = new CreateExtensionRequest(LocalDate.of(2027, 3, 31), "Cần thêm thời gian thí nghiệm");
            var result = extensionService.createExtension(2L, req, gvActor);

            assertThat(result.status()).isEqualTo("PENDING");
            assertThat(result.proposedEndDate()).isEqualTo(LocalDate.of(2027, 3, 31));
        }

        @Test
        @DisplayName("❌ 409 — Trạng thái không phải DANG_THUC_HIEN")
        void create_conflict_wrongStatus() {
            topic.setStatus(TopicState.DRAFT);
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));

            var req = new CreateExtensionRequest(LocalDate.of(2027, 3, 31), "test");
            assertThrows(BusinessException.class,
                    () -> extensionService.createExtension(2L, req, gvActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải chủ nhiệm")
        void create_forbidden_notOwner() {
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));
            var stranger = mock(CustomUserDetails.class);
            when(stranger.getId()).thenReturn(99L);

            var req = new CreateExtensionRequest(LocalDate.of(2027, 3, 31), "test");
            var ex = assertThrows(BusinessException.class,
                    () -> extensionService.createExtension(2L, req, stranger));
            assertThat(ex.getStatus().value()).isEqualTo(403);
        }

        @Test
        @DisplayName("❌ 409 — Đã có PENDING")
        void create_conflict_pendingExists() {
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));
            var pending = new ExtensionRequest();
            pending.setStatus(ExtensionStatus.PENDING);
            when(extRepo.findByTopicIdAndStatus(2L, ExtensionStatus.PENDING))
                    .thenReturn(Optional.of(pending));

            var req = new CreateExtensionRequest(LocalDate.of(2027, 3, 31), "test");
            assertThrows(BusinessException.class,
                    () -> extensionService.createExtension(2L, req, gvActor));
        }

        @Test
        @DisplayName("❌ Ngày đề xuất không sau ngày kết thúc HĐ")
        void create_invalid_proposedDateNotAfterContractEnd() {
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));
            when(hopDongRepo.findByDeTaiId(2L)).thenReturn(Optional.of(hopDong));
            when(extRepo.findByTopicIdAndStatus(2L, ExtensionStatus.PENDING)).thenReturn(Optional.empty());

            // Ngày đề xuất = ngày kết thúc HĐ (không hợp lệ, phải SAU)
            var req = new CreateExtensionRequest(LocalDate.of(2026, 12, 31), "invalid date");
            assertThrows(BusinessException.class,
                    () -> extensionService.createExtension(2L, req, gvActor));
        }
    }

    @Nested
    @DisplayName("reviewExtension()")
    class ReviewExtensionTests {

        @Test
        @DisplayName("✅ NCKH APPROVED → cập nhật ngayKetThuc trong HopDong")
        void review_approved_updatesHopDong() {
            var entity = new ExtensionRequest();
            entity.setId(3L);
            entity.setTopicId(2L);
            entity.setStatus(ExtensionStatus.PENDING);
            entity.setProposedEndDate(LocalDate.of(2027, 3, 31));
            when(extRepo.findById(3L)).thenReturn(Optional.of(entity));
            when(hopDongRepo.findByDeTaiId(2L)).thenReturn(Optional.of(hopDong));
            when(extRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));

            var req = new ReviewExtensionRequest(ExtensionDecision.APPROVED, LocalDate.of(2027, 6, 30), null);
            var result = extensionService.reviewExtension(3L, req, nckhActor);

            assertThat(result.status()).isEqualTo("APPROVED");
            assertThat(result.approvedEndDate()).isEqualTo(LocalDate.of(2027, 6, 30));
            assertThat(hopDong.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 6, 30));
        }

        @Test
        @DisplayName("✅ Khi approvedEndDate null → dùng proposedEndDate")
        void review_approved_usesProposedWhenNoApprovedDate() {
            var entity = new ExtensionRequest();
            entity.setId(4L);
            entity.setTopicId(2L);
            entity.setStatus(ExtensionStatus.PENDING);
            entity.setProposedEndDate(LocalDate.of(2027, 3, 31));
            when(extRepo.findById(4L)).thenReturn(Optional.of(entity));
            when(hopDongRepo.findByDeTaiId(2L)).thenReturn(Optional.of(hopDong));
            when(extRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(deTaiRepo.findById(2L)).thenReturn(Optional.of(topic));

            var req = new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null);
            var result = extensionService.reviewExtension(4L, req, nckhActor);

            assertThat(result.approvedEndDate()).isEqualTo(LocalDate.of(2027, 3, 31));
        }

        @Test
        @DisplayName("❌ REJECTED không có feedback vi phạm BR-14")
        void review_rejected_noFeedback_BR14() {
            var entity = new ExtensionRequest();
            entity.setId(5L);
            entity.setStatus(ExtensionStatus.PENDING);
            when(extRepo.findById(5L)).thenReturn(Optional.of(entity));

            var req = new ReviewExtensionRequest(ExtensionDecision.REJECTED, null, "");
            assertThrows(BusinessException.class,
                    () -> extensionService.reviewExtension(5L, req, nckhActor));
        }

        @Test
        @DisplayName("❌ 403 — Không phải NCKH")
        void review_forbidden_notNckh() {
            var entity = new ExtensionRequest();
            entity.setId(6L);
            entity.setStatus(ExtensionStatus.PENDING);

            var req = new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null);
            var ex = assertThrows(BusinessException.class,
                    () -> extensionService.reviewExtension(6L, req, gvActor));
            assertThat(ex.getStatus().value()).isEqualTo(403);
            verifyNoInteractions(extRepo);
        }

        @Test
        @DisplayName("❌ 409 — Đã được xử lý")
        void review_conflict_alreadyProcessed() {
            var entity = new ExtensionRequest();
            entity.setId(7L);
            entity.setStatus(ExtensionStatus.APPROVED);
            when(extRepo.findById(7L)).thenReturn(Optional.of(entity));

            var req = new ReviewExtensionRequest(ExtensionDecision.APPROVED, null, null);
            assertThrows(BusinessException.class,
                    () -> extensionService.reviewExtension(7L, req, nckhActor));
        }
    }

    @Nested
    @DisplayName("bulkExtend()")
    class BulkExtendTests {

        @Test
        @DisplayName("✅ NCKH bulk extend cộng ngày vào tất cả HopDong")
        void bulkExtend_success() {
            var t1 = new DeTai(); t1.setId(1L); t1.setStatus(TopicState.DANG_THUC_HIEN);
            var t2 = new DeTai(); t2.setId(2L); t2.setStatus(TopicState.DANG_THUC_HIEN);
            when(deTaiRepo.findAllByStatus(TopicState.DANG_THUC_HIEN)).thenReturn(List.of(t1, t2));

            var hd1 = new HopDong(); hd1.setNgayKetThuc(LocalDate.of(2026, 12, 31));
            var hd2 = new HopDong(); hd2.setNgayKetThuc(LocalDate.of(2027, 3, 31));
            when(hopDongRepo.findByDeTaiId(1L)).thenReturn(Optional.of(hd1));
            when(hopDongRepo.findByDeTaiId(2L)).thenReturn(Optional.of(hd2));

            var req = new BulkExtendRequest(30, "Kéo dài kỳ NCKH");
            int count = extensionService.bulkExtend(req, nckhActor);

            assertThat(count).isEqualTo(2);
            assertThat(hd1.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 1, 30));
            assertThat(hd2.getNgayKetThuc()).isEqualTo(LocalDate.of(2027, 4, 30));
        }

        @Test
        @DisplayName("❌ 403 — Không phải NCKH")
        void bulkExtend_forbidden() {
            var req = new BulkExtendRequest(30, "test");
            assertThrows(BusinessException.class,
                    () -> extensionService.bulkExtend(req, gvActor));
        }
    }
}
