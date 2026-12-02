package com.rgms.modules.detai.service;

import com.rgms.modules.admin.entity.BieuMauTemplate;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.entity.DocumentStage;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.DocumentRequirementConfigRepository;
import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.detai.dto.HoSoChecklistResponse;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.DeTaiHoSoSnapshot;
import com.rgms.modules.detai.repo.DeTaiHoSoSnapshotRepository;
import com.rgms.modules.detai.repo.PhanBienDeXuatRepository;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.repo.TaiLieuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** HoSoRequirementService — phân giải Quy định hồ sơ, snapshot (BR-02) và checklist cho FE. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("HoSoRequirementService — Quy định hồ sơ động + snapshot")
class HoSoRequirementServiceTest {

    @Mock DocumentRequirementConfigRepository requirementRepository;
    @Mock BieuMauTemplateRepository bieuMauRepository;
    @Mock DeTaiHoSoSnapshotRepository snapshotRepository;
    @Mock TaiLieuRepository taiLieuRepository;
    @Mock PhanBienDeXuatRepository phanBienDeXuatRepository;
    @Mock SystemConfigService systemConfigService;

    @InjectMocks HoSoRequirementService service;

    private static final Long DE_TAI_ID = 1L;
    private static final Long PROGRAM_ID = 10L;
    private static final Long KY_ID = 3L;

    private final BieuMauTemplate tmCs = BieuMauTemplate.builder().id(101L).maBieuMau("TM_CS").tenBieuMau("Thuyết minh").loaiFile("docx").build();
    private final BieuMauTemplate dtKp = BieuMauTemplate.builder().id(102L).maBieuMau("DT_KP").tenBieuMau("Dự toán").loaiFile("xlsx").build();

    private DeTai deTai;

    @BeforeEach
    void setUp() {
        deTai = new DeTai();
        deTai.setId(DE_TAI_ID);
        deTai.setChuongTrinh(ResearchProgram.builder().id(PROGRAM_ID).tenChuongTrinh("NCKH CS").build());
        deTai.setKyNckh(KyNckh.builder().id(KY_ID).build());

        when(snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(DE_TAI_ID, DocumentStage.DANG_KY)).thenReturn(List.of());
        when(requirementRepository.findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(PROGRAM_ID, DocumentStage.DANG_KY))
                .thenReturn(List.of(cfg(tmCs, true, 1), cfg(dtKp, false, 2)));
        when(bieuMauRepository.findAllById(any())).thenReturn(List.of(tmCs, dtKp));
        when(systemConfigService.getConfigInt(KY_ID, HoSoRequirementService.KEY_PB_TOI_THIEU, 2)).thenReturn(2);
    }

    @Test
    @DisplayName("snapshotIfAbsent: chốt đúng danh sách quy định hiện hành của chương trình")
    @SuppressWarnings("unchecked")
    void snapshot_ghiQuyDinhHienHanh() {
        when(snapshotRepository.existsByDeTaiIdAndGiaiDoan(DE_TAI_ID, DocumentStage.DANG_KY)).thenReturn(false);

        service.snapshotIfAbsent(deTai, DocumentStage.DANG_KY);

        ArgumentCaptor<List<DeTaiHoSoSnapshot>> captor = ArgumentCaptor.forClass(List.class);
        verify(snapshotRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(DeTaiHoSoSnapshot::getMaBieuMau, DeTaiHoSoSnapshot::getIsRequired)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("TM_CS", true),
                        org.assertj.core.groups.Tuple.tuple("DT_KP", false));
        assertThat(captor.getValue()).allMatch(s -> s.getDeTaiId().equals(DE_TAI_ID)
                && s.getGiaiDoan() == DocumentStage.DANG_KY && s.getSnapshotAt() != null);
    }

    @Test
    @DisplayName("snapshotIfAbsent: đã có snapshot → không ghi đè (idempotent)")
    void snapshot_idempotent() {
        when(snapshotRepository.existsByDeTaiIdAndGiaiDoan(DE_TAI_ID, DocumentStage.DANG_KY)).thenReturn(true);

        service.snapshotIfAbsent(deTai, DocumentStage.DANG_KY);

        verify(snapshotRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("buildChecklist: đánh dấu từng biểu mẫu theo loai_file và tổng hợp điều kiện")
    void checklist_tongHop() {
        when(taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(DE_TAI_ID)).thenReturn(List.of(
                TaiLieu.builder().loaiFile("TM_CS").build(),
                TaiLieu.builder().loaiFile("TM_CS").build()));
        when(phanBienDeXuatRepository.countByDeTaiId(DE_TAI_ID)).thenReturn(1L);

        HoSoChecklistResponse res = service.buildChecklist(deTai, DocumentStage.DANG_KY);

        assertThat(res.getNguonQuyDinh()).isEqualTo(HoSoRequirementService.NGUON_CHUONG_TRINH);
        assertThat(res.getTaiLieu()).extracting(HoSoChecklistResponse.Item::getMaBieuMau,
                        HoSoChecklistResponse.Item::getSoFileDaNop, HoSoChecklistResponse.Item::isOk)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("TM_CS", 2L, true),
                        org.assertj.core.groups.Tuple.tuple("DT_KP", 0L, true)); // không bắt buộc
        assertThat(res.getPhanBienDeXuatToiThieu()).isEqualTo(2);
        assertThat(res.isDaDuDieuKien()).isFalse(); // thiếu phản biện

        when(phanBienDeXuatRepository.countByDeTaiId(DE_TAI_ID)).thenReturn(2L);
        assertThat(service.buildChecklist(deTai, DocumentStage.DANG_KY).isDaDuDieuKien()).isTrue();
    }

    @Test
    @DisplayName("buildChecklist: có snapshot → nguồn SNAPSHOT, bỏ qua cấu hình hiện hành")
    void checklist_snapshot() {
        when(snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(DE_TAI_ID, DocumentStage.DANG_KY))
                .thenReturn(List.of(DeTaiHoSoSnapshot.builder().deTaiId(DE_TAI_ID).giaiDoan(DocumentStage.DANG_KY)
                        .maBieuMau("TM_CS").tenBieuMau("Thuyết minh").isRequired(true).isMultiple(false).thuTuHienThi(1)
                        .build()));
        when(taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(DE_TAI_ID)).thenReturn(List.of());

        HoSoChecklistResponse res = service.buildChecklist(deTai, DocumentStage.DANG_KY);

        assertThat(res.getNguonQuyDinh()).isEqualTo(HoSoRequirementService.NGUON_SNAPSHOT);
        assertThat(res.getTaiLieu()).extracting(HoSoChecklistResponse.Item::getMaBieuMau).containsExactly("TM_CS");
        verify(requirementRepository, never()).findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(any(), any());
    }

    private DocumentRequirementConfig cfg(BieuMauTemplate t, boolean required, int order) {
        return DocumentRequirementConfig.builder().chuongTrinhId(PROGRAM_ID).bieuMauId(t.getId())
                .giaiDoan(DocumentStage.DANG_KY).isRequired(required).isMultiple(false).thuTuHienThi(order).build();
    }
}
