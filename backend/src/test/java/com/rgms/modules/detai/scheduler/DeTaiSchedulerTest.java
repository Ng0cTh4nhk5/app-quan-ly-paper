package com.rgms.modules.detai.scheduler;

import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.service.ResearchTopicService;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A3 — ngưỡng treo đọc từ cau_hinh_he_thong theo Kỳ NCKH của đề tài. */
@ExtendWith(MockitoExtension.class)
class DeTaiSchedulerTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock ResearchTopicService researchTopicService;
    @Mock SystemConfigService systemConfigService;
    @InjectMocks DeTaiScheduler scheduler;

    private static DeTai deTai(long id, long kyId, LocalDateTime created, LocalDateTime updated) {
        DeTai d = new DeTai();
        d.setId(id);
        d.setKyNckh(KyNckh.builder().id(kyId).build());
        d.setCreatedAt(created);
        d.setUpdatedAt(updated);
        return d;
    }

    @Test
    void draft_dungNguongCuaTungKy() {
        LocalDateTime now = LocalDateTime.now();
        // Kỳ 1 cấu hình 10 ngày, kỳ 2 dùng mặc định 90 ngày; cả hai đề tài tạo 20 ngày trước
        DeTai kyNgan = deTai(1L, 1L, now.minusDays(20), now);
        DeTai kyMacDinh = deTai(2L, 2L, now.minusDays(20), now);
        when(deTaiRepository.findAllByStatus(TopicState.DRAFT)).thenReturn(List.of(kyNgan, kyMacDinh));
        when(systemConfigService.getConfigInt(1L, DeTaiScheduler.KEY_DRAFT, 90)).thenReturn(10);
        when(systemConfigService.getConfigInt(2L, DeTaiScheduler.KEY_DRAFT, 90)).thenReturn(90);

        int treo = scheduler.treoDraftQuaHan();

        assertThat(treo).isEqualTo(1);
        verify(researchTopicService).autoTreoDeTai(eq(1L), anyLong());
        verify(researchTopicService, never()).autoTreoDeTai(eq(2L), anyLong());
    }

    @Test
    void boSung_macDinh30Ngay() {
        LocalDateTime now = LocalDateTime.now();
        DeTai quaHan = deTai(3L, 1L, now.minusDays(100), now.minusDays(31));
        DeTai conHan = deTai(4L, 1L, now.minusDays(100), now.minusDays(29));
        when(deTaiRepository.findAllByStatus(TopicState.CHO_BO_SUNG_HO_SO)).thenReturn(List.of(quaHan, conHan));
        when(systemConfigService.getConfigInt(1L, DeTaiScheduler.KEY_BO_SUNG, 30)).thenReturn(30);

        assertThat(scheduler.treoBoSungQuaHan()).isEqualTo(1);
        verify(researchTopicService).autoTreoDeTai(eq(3L), anyLong());
    }

    @Test
    void hopDong_boQuaKhiGvDaDongY() {
        LocalDateTime now = LocalDateTime.now();
        DeTai daDongY = deTai(5L, 1L, now.minusDays(100), now.minusDays(60));
        daDongY.setGvDaDongYHopDong(true);
        when(deTaiRepository.findAllByStatus(TopicState.DANG_LAP_HOP_DONG)).thenReturn(List.of(daDongY));

        assertThat(scheduler.treoHopDongQuaHan()).isZero();
        verify(researchTopicService, never()).autoTreoDeTai(any(), any());
    }

    @Test
    void loiKhiTreo_khongDungCaDot() {
        LocalDateTime now = LocalDateTime.now();
        DeTai a = deTai(6L, 1L, now, now.minusDays(40));
        DeTai b = deTai(7L, 1L, now, now.minusDays(40));
        when(deTaiRepository.findAllByStatus(TopicState.CHO_CHINH_SUA_THUYET_MINH)).thenReturn(List.of(a, b));
        when(systemConfigService.getConfigInt(1L, DeTaiScheduler.KEY_SUA_TM, 30)).thenReturn(30);
        when(researchTopicService.autoTreoDeTai(eq(6L), anyLong())).thenThrow(new RuntimeException("boom"));

        assertThat(scheduler.treoSuaThuyetMinhQuaHan()).isEqualTo(1);
        verify(researchTopicService).autoTreoDeTai(eq(7L), anyLong());
    }
}
