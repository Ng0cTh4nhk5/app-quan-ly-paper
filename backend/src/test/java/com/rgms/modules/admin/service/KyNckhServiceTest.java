package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.CreateNckhCycleRequest;
import com.rgms.modules.admin.dto.NckhCycleResponse;
import com.rgms.modules.admin.dto.NckhCycleDetailResponse;
import com.rgms.modules.admin.dto.NckhCycleStatsResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.repo.KyNckhRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("KyNckhService — Unit Tests")
class KyNckhServiceTest {

    @Mock KyNckhRepository cycleRepo;
    @Mock DeTaiRepository deTaiRepo;
    @Mock com.rgms.modules.admin.mapper.KyNckhMapper mapper;
    @Mock SystemConfigService configService;
    @Mock com.rgms.modules.email.TopicNotifier notifier;
    @Mock com.rgms.modules.auditlog.service.AuditLogWriter audit;

    @InjectMocks KyNckhService cycleService;

    private KyNckh preparingCycle;
    private KyNckh openCycle;

    @BeforeEach
    void setUp() {
        preparingCycle = KyNckh.builder()
                .id(1L)
                .tenKy("Kỳ 2026-2027")
                .namHoc(2026)
                .ngayBatDauNhanDangKy(LocalDate.of(2026, 9, 1))
                .ngayKetThucNhanDangKy(LocalDate.of(2027, 8, 31))
                .tongKinhPhiDot(new BigDecimal("5000000000"))
                .trangThai(CycleStatus.CHUAN_BI)
                .build();

        openCycle = KyNckh.builder()
                .id(2L)
                .tenKy("Kỳ 2025-2026")
                .namHoc(2025)
                .ngayBatDauNhanDangKy(LocalDate.of(2025, 9, 1))
                .ngayKetThucNhanDangKy(LocalDate.of(2026, 8, 31))
                .tongKinhPhiDot(new BigDecimal("5000000000"))
                .trangThai(CycleStatus.DANG_MO)
                .build();
    }

    @Test
    @DisplayName("Create cycle successfully")
    void testCreateCycle_Success() {
        CreateNckhCycleRequest request = CreateNckhCycleRequest.builder()
                .tenKy("Kỳ 2026-2027")
                .namHoc(2026)
                .ngayBatDauNhanDangKy(LocalDate.of(2026, 9, 1))
                .ngayKetThucNhanDangKy(LocalDate.of(2027, 8, 31))
                .tongKinhPhiDot(new BigDecimal("5000000000"))
                .moTa("Kỳ NCKH năm học 2026-2027")
                .build();

        when(mapper.toEntity(request)).thenReturn(preparingCycle);
        when(cycleRepo.save(any(KyNckh.class))).thenReturn(preparingCycle);
        when(mapper.toResponse(any(KyNckh.class))).thenReturn(
                NckhCycleResponse.builder()
                        .tenKy("Kỳ 2026-2027")
                        .trangThai(CycleStatus.CHUAN_BI)
                        .build()
        );

        NckhCycleResponse response = cycleService.createCycle(request);

        assertThat(response).isNotNull();
        assertThat(response.getTenKy()).isEqualTo("Kỳ 2026-2027");
        assertThat(response.getTrangThai()).isEqualTo(CycleStatus.CHUAN_BI);
        verify(cycleRepo).save(any(KyNckh.class));
        verify(configService).initDefaultsForCycle(preparingCycle.getId(), "system");
    }

    @Test
    @DisplayName("Open cycle successfully - no other open cycle")
    void testOpenCycle_Success() {
        when(cycleRepo.findById(1L)).thenReturn(Optional.of(preparingCycle));
        when(cycleRepo.existsByTrangThai(CycleStatus.DANG_MO)).thenReturn(false);
        when(cycleRepo.save(any(KyNckh.class))).thenReturn(preparingCycle);
        when(mapper.toResponse(any(KyNckh.class))).thenReturn(
                NckhCycleResponse.builder()
                        .tenKy("Kỳ 2026-2027")
                        .trangThai(CycleStatus.DANG_MO)
                        .build()
        );

        NckhCycleResponse response = cycleService.openCycle(1L);

        assertThat(response).isNotNull();
        verify(cycleRepo).existsByTrangThai(CycleStatus.DANG_MO);
        verify(cycleRepo).save(argThat(cycle ->
                cycle.getTrangThai() == CycleStatus.DANG_MO
        ));
        verify(notifier).toRole(eq("GIANG_VIEN"), isNull(), contains("Kỳ 2026-2027"), anyString());
    }

    @Test
    @DisplayName("Open cycle fails - another cycle already open")
    void testOpenCycle_AnotherCycleOpen() {
        when(cycleRepo.findById(1L)).thenReturn(Optional.of(preparingCycle));
        when(cycleRepo.existsByTrangThai(CycleStatus.DANG_MO)).thenReturn(true);

        assertThatThrownBy(() -> cycleService.openCycle(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Đang có kỳ NCKH khác đang mở");

        verify(cycleRepo, never()).save(any());
    }

    @Test
    @DisplayName("Open cycle fails - invalid status")
    void testOpenCycle_InvalidStatus() {
        openCycle.setTrangThai(CycleStatus.DA_KET_THUC);
        when(cycleRepo.findById(2L)).thenReturn(Optional.of(openCycle));

        assertThatThrownBy(() -> cycleService.openCycle(2L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Chỉ có thể mở kỳ ở trạng thái CHUAN_BI hoặc DA_DONG");

        verify(cycleRepo, never()).save(any());
    }

    @Test
    @DisplayName("Close cycle successfully")
    void testCloseCycle_Success() {
        when(cycleRepo.findById(2L)).thenReturn(Optional.of(openCycle));
        when(cycleRepo.save(any(KyNckh.class))).thenReturn(openCycle);
        when(mapper.toResponse(any(KyNckh.class))).thenReturn(
                NckhCycleResponse.builder()
                        .tenKy("Kỳ 2025-2026")
                        .trangThai(CycleStatus.DA_DONG)
                        .build()
        );

        NckhCycleResponse response = cycleService.closeCycle(2L);

        assertThat(response).isNotNull();
        verify(cycleRepo).save(argThat(cycle ->
                cycle.getTrangThai() == CycleStatus.DA_DONG
        ));
    }

    @Test
    @DisplayName("Close cycle fails - not open")
    void testCloseCycle_NotOpen() {
        when(cycleRepo.findById(1L)).thenReturn(Optional.of(preparingCycle));

        assertThatThrownBy(() -> cycleService.closeCycle(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Kỳ không ở trạng thái DANG_MO");

        verify(cycleRepo, never()).save(any());
    }

    @Test
    @DisplayName("Get cycle detail with stats")
    void testGetCycleDetail() {
        when(cycleRepo.findById(1L)).thenReturn(Optional.of(preparingCycle));
        when(mapper.toDetailResponse(any(KyNckh.class), any(), any(), any(), any())).thenReturn(
                NckhCycleDetailResponse.detailBuilder()
                        .tenKy("Kỳ 2026-2027")
                        .trangThai(CycleStatus.CHUAN_BI)
                        .build()
        );

        NckhCycleDetailResponse response = cycleService.getCycleDetail(1L);

        assertThat(response).isNotNull();
        verify(cycleRepo).findById(1L);
    }

    @Test
    @DisplayName("Get cycle detail throws when not found")
    void testGetCycleDetail_NotFound() {
        when(cycleRepo.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cycleService.getCycleDetail(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Không tìm thấy Kỳ NCKH");
    }

    @Test
    @DisplayName("Cycle stats: dem tong, hoan tat (HOAN_TAT), ket thuc that bai va dang xu ly theo ky")
    void testGetCycleStats() {
        when(cycleRepo.existsById(2L)).thenReturn(true);
        when(deTaiRepo.countByKyNckh_Id(2L)).thenReturn(10L);
        EnumSet<TopicState> thatBai = TopicState.terminalStates();
        thatBai.remove(TopicState.HOAN_TAT);
        when(deTaiRepo.countByKyNckh_IdAndStatusIn(2L, EnumSet.of(TopicState.HOAN_TAT))).thenReturn(2L);
        when(deTaiRepo.countByKyNckh_IdAndStatusIn(2L, thatBai)).thenReturn(3L);

        NckhCycleStatsResponse stats = cycleService.getCycleStats(2L);

        assertThat(stats.getTongDeTai()).isEqualTo(10);
        assertThat(stats.getHoanTat()).isEqualTo(2);
        assertThat(stats.getBiHuy()).isEqualTo(3);
        assertThat(stats.getDangXuLy()).isEqualTo(5);
    }

    @Test
    @DisplayName("Cycle stats: ky khong ton tai -> 404")
    void testGetCycleStats_NotFound() {
        when(cycleRepo.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> cycleService.getCycleStats(999L))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(deTaiRepo);
    }

    @Test
    @DisplayName("Cycle detail dung so lieu thong ke that")
    void testGetCycleDetail_UsesRealStats() {
        when(cycleRepo.findById(2L)).thenReturn(Optional.of(openCycle));
        when(deTaiRepo.countByKyNckh_Id(2L)).thenReturn(4L);
        when(deTaiRepo.countByKyNckh_IdAndStatusIn(2L, EnumSet.of(TopicState.HOAN_TAT))).thenReturn(1L);
        when(deTaiRepo.countByKyNckh_IdAndStatusIn(eq(2L), argThat(s -> !s.contains(TopicState.HOAN_TAT))))
                .thenReturn(1L);

        cycleService.getCycleDetail(2L);

        // tong=4, dangXuLy=4-1-1=2, hoanTat=1, biHuy=1
        verify(mapper).toDetailResponse(openCycle, 4, 2, 1, 1);
    }
}
