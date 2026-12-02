package com.rgms.modules.detai.guards;

import com.rgms.exception.BusinessException;
import com.rgms.modules.admin.entity.BieuMauTemplate;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.entity.DocumentStage;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.DocumentRequirementConfigRepository;
import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.DeTaiHoSoSnapshot;
import com.rgms.modules.detai.fsm.guards.HoSoHopLeGuard;
import com.rgms.modules.detai.repo.DeTaiHoSoSnapshotRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.repo.PhanBienDeXuatRepository;
import com.rgms.modules.detai.service.HoSoRequirementService;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.repo.TaiLieuRepository;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * HoSoHopLeGuardTest — guard GV_GUI_HO_SO với Quy định hồ sơ động.
 *
 * Tham chiếu: gd-1-2-gui-ho-so.md GUARD-1..4, gd-0-1-cau-hinh-chuong-trinh.md F-AD-03 BR-01/BR-02, F-AD-10.
 * Guard dùng {@link HoSoRequirementService} thật trên các repository mock để kiểm tra đúng luật
 * phân giải quy định (snapshot → chương trình → mặc định).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("HoSoHopLeGuard — Guard kiểm tra hồ sơ hợp lệ trước khi GV gửi")
class HoSoHopLeGuardTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock TaiLieuRepository taiLieuRepository;
    @Mock PhanBienDeXuatRepository phanBienDeXuatRepository;
    @Mock DocumentRequirementConfigRepository requirementRepository;
    @Mock BieuMauTemplateRepository bieuMauRepository;
    @Mock DeTaiHoSoSnapshotRepository snapshotRepository;
    @Mock SystemConfigService systemConfigService;

    HoSoHopLeGuard guard;

    private static final Long DE_TAI_ID = 1L;
    private static final Long ACTOR_ID = 2L;
    private static final Long KY_ID = 3L;
    private static final Long PROGRAM_ID = 10L;

    private static final BieuMauTemplate TM_CS = template(101L, "TM_CS", "Thuyết minh cấp cơ sở");
    private static final BieuMauTemplate DT_KP = template(102L, "DT_KP", "Dự toán kinh phí");
    private static final BieuMauTemplate PL_TK = template(103L, "PL_TK", "Phụ lục tham khảo");

    private DeTai deTai;

    @BeforeEach
    void setUp() {
        HoSoRequirementService requirementService = new HoSoRequirementService(
                requirementRepository, bieuMauRepository, snapshotRepository,
                taiLieuRepository, phanBienDeXuatRepository, systemConfigService);
        guard = new HoSoHopLeGuard(deTaiRepository, phanBienDeXuatRepository, requirementService);

        NguoiDung gv = new NguoiDung();
        gv.setId(ACTOR_ID);

        deTai = new DeTai();
        deTai.setId(DE_TAI_ID);
        deTai.setStatus(TopicState.DRAFT);
        deTai.setChuNhiem(gv);
        deTai.setKyNckh(KyNckh.builder().id(KY_ID).tenKy("Kỳ test").build());

        when(deTaiRepository.findById(DE_TAI_ID)).thenReturn(Optional.of(deTai));
        when(snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(DE_TAI_ID, DocumentStage.DANG_KY))
                .thenReturn(List.of());
        when(requirementRepository.findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(anyLong(), eq(DocumentStage.DANG_KY)))
                .thenReturn(List.of());
        when(bieuMauRepository.findAllById(any())).thenReturn(List.of(TM_CS, DT_KP, PL_TK));
        when(taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(DE_TAI_ID)).thenReturn(List.of());
        givenMinPhanBien(2);
        givenSoPhanBien(2);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GUARD [1], [2]
    // ──────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Guard [1]/[2]: trạng thái DRAFT và chủ nhiệm")
    class StateAndOwnerTests {

        @Test
        @DisplayName("NEGATIVE: state != DRAFT → GUARD_WRONG_STATUS")
        void state_khongPhai_draft_fail() {
            deTai.setStatus(TopicState.CHO_PNCKH_XEM_XET);

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_WRONG_STATUS");
        }

        @Test
        @DisplayName("NEGATIVE: actor != chủ nhiệm → GUARD_IDOR (403)")
        void actor_khongPhai_chuNhiem_fail() {
            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, 99L));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_IDOR");
            assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("NEGATIVE: không tìm thấy đề tài → GUARD_NOT_FOUND")
        void deTai_khongTonTai_fail() {
            when(deTaiRepository.findById(DE_TAI_ID)).thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_NOT_FOUND");
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GUARD [3] — Quy định mặc định (đề tài chưa có chương trình / chương trình chưa cấu hình)
    // ──────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Guard [3] — quy định mặc định (THUYET_MINH)")
    class MacDinhTests {

        @Test
        @DisplayName("POSITIVE: không có chương trình, đã có THUYET_MINH → pass")
        void khongChuongTrinh_coThuyetMinh_pass() {
            givenUploaded("THUYET_MINH");

            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
        }

        @Test
        @DisplayName("NEGATIVE: không có chương trình, chưa có THUYET_MINH → GUARD_THIEU_THUYET_MINH")
        void khongChuongTrinh_thieuThuyetMinh_fail() {
            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_THUYET_MINH");
        }

        @Test
        @DisplayName("NEGATIVE: chương trình chưa cấu hình DANG_KY → rơi về mặc định, thiếu THUYET_MINH")
        void chuongTrinhChuaCauHinh_fallbackMacDinh() {
            deTai.setChuongTrinh(program());

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_THUYET_MINH");
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GUARD [3] — Quy định động theo chương trình (BR-01)
    // ──────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Guard [3] — quy định động theo chương trình (BR-01)")
    class QuyDinhDongTests {

        @BeforeEach
        void givenProgramConfig() {
            deTai.setChuongTrinh(program());
            givenConfigs(
                    config(TM_CS, true, 1),
                    config(DT_KP, true, 2),
                    config(PL_TK, false, 3));
        }

        @Test
        @DisplayName("POSITIVE: đủ mọi biểu mẫu bắt buộc (thiếu biểu mẫu không bắt buộc) → pass")
        void duBatBuoc_pass() {
            givenUploaded("TM_CS", "DT_KP");

            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
        }

        @Test
        @DisplayName("NEGATIVE: thiếu 1 biểu mẫu bắt buộc → GUARD_THIEU_TAI_LIEU nêu đúng biểu mẫu thiếu")
        void thieuMotBatBuoc_fail() {
            givenUploaded("TM_CS", "PL_TK");

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_TAI_LIEU");
            assertThat(ex.getMessage()).contains("DT_KP").doesNotContain("TM_CS").doesNotContain("PL_TK");
        }

        @Test
        @DisplayName("NEGATIVE: file loại THUYET_MINH không thay thế được mã biểu mẫu TM_CS")
        void loaiKhongKhopMaBieuMau_fail() {
            givenUploaded("THUYET_MINH", "DT_KP");

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_TAI_LIEU");
            assertThat(ex.getMessage()).contains("TM_CS");
        }

        @Test
        @DisplayName("POSITIVE: chương trình chỉ có biểu mẫu không bắt buộc → không yêu cầu file nào")
        void chiCoKhongBatBuoc_pass() {
            givenConfigs(config(PL_TK, false, 1));

            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // BR-02 — Snapshot
    // ──────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("BR-02 — snapshot quy định đã chốt")
    class SnapshotTests {

        @Test
        @DisplayName("POSITIVE: snapshot chỉ yêu cầu TM_CS; Admin vừa thêm DT_KP bắt buộc → không đánh giá lại")
        void snapshotBoQuaQuyDinhMoi_pass() {
            deTai.setChuongTrinh(program());
            givenConfigs(config(TM_CS, true, 1), config(DT_KP, true, 2)); // quy định hiện hành
            when(snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(DE_TAI_ID, DocumentStage.DANG_KY))
                    .thenReturn(List.of(snapshot(TM_CS, true)));
            givenUploaded("TM_CS");

            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
            verify(requirementRepository, never())
                    .findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(anyLong(), any());
        }

        @Test
        @DisplayName("NEGATIVE: Admin bỏ TM_CS khỏi quy định nhưng snapshot vẫn yêu cầu → vẫn thiếu")
        void snapshotGiuYeuCauCu_fail() {
            deTai.setChuongTrinh(program());
            givenConfigs(config(DT_KP, true, 1));
            when(snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(DE_TAI_ID, DocumentStage.DANG_KY))
                    .thenReturn(List.of(snapshot(TM_CS, true)));
            givenUploaded("DT_KP");

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_TAI_LIEU");
            assertThat(ex.getMessage()).contains("TM_CS");
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GUARD [4] — phan_bien_de_xuat_toi_thieu theo Kỳ NCKH (F-AD-10)
    // ──────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Guard [4] — số phản biện đề xuất tối thiểu theo cấu hình kỳ")
    class PhanBienTests {

        @BeforeEach
        void givenThuyetMinh() {
            givenUploaded("THUYET_MINH");
        }

        @Test
        @DisplayName("NEGATIVE: kỳ cấu hình tối thiểu 3, có 2 → GUARD_THIEU_PHAN_BIEN nêu số 3")
        void cauHinh3_co2_fail() {
            givenMinPhanBien(3);
            givenSoPhanBien(2);

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_PHAN_BIEN");
            assertThat(ex.getMessage()).contains("tối thiểu 3");
        }

        @Test
        @DisplayName("POSITIVE: kỳ cấu hình tối thiểu 1, có 1 → pass")
        void cauHinh1_co1_pass() {
            givenMinPhanBien(1);
            givenSoPhanBien(1);

            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
        }

        @Test
        @DisplayName("NEGATIVE: mặc định 2 (kỳ chưa cấu hình), có 1 → GUARD_THIEU_PHAN_BIEN")
        void macDinh2_co1_fail() {
            givenSoPhanBien(1);

            BusinessException ex = assertThrows(BusinessException.class, () -> guard.check(DE_TAI_ID, ACTOR_ID));

            assertThat(ex.getErrorCode()).isEqualTo("GUARD_THIEU_PHAN_BIEN");
            verify(systemConfigService).getConfigInt(KY_ID, "phan_bien_de_xuat_toi_thieu", 2);
        }

        @Test
        @DisplayName("POSITIVE: đủ tài liệu + đủ phản biện → pass")
        void fullHappyPath() {
            assertDoesNotThrow(() -> guard.check(DE_TAI_ID, ACTOR_ID));
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────

    private void givenMinPhanBien(int value) {
        when(systemConfigService.getConfigInt(KY_ID, "phan_bien_de_xuat_toi_thieu", 2)).thenReturn(value);
    }

    private void givenSoPhanBien(long value) {
        when(phanBienDeXuatRepository.countByDeTaiId(DE_TAI_ID)).thenReturn(value);
    }

    private void givenUploaded(String... loai) {
        List<TaiLieu> files = new ArrayList<>();
        Arrays.stream(loai).forEach(l -> files.add(TaiLieu.builder().deTaiId(DE_TAI_ID).loaiFile(l).tenFile(l + ".pdf").build()));
        when(taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(DE_TAI_ID)).thenReturn(files);
    }

    private void givenConfigs(DocumentRequirementConfig... configs) {
        when(requirementRepository.findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(PROGRAM_ID, DocumentStage.DANG_KY))
                .thenReturn(List.of(configs));
    }

    private static ResearchProgram program() {
        return ResearchProgram.builder().id(PROGRAM_ID).maChuongTrinh("NCKH_CS")
                .tenChuongTrinh("NCKH Cấp Cơ sở").status(ResearchProgramStatus.ACTIVE).build();
    }

    private static BieuMauTemplate template(Long id, String ma, String ten) {
        return BieuMauTemplate.builder().id(id).maBieuMau(ma).tenBieuMau(ten).loaiFile("docx").build();
    }

    private static DocumentRequirementConfig config(BieuMauTemplate t, boolean required, int order) {
        return DocumentRequirementConfig.builder().chuongTrinhId(PROGRAM_ID).bieuMauId(t.getId())
                .giaiDoan(DocumentStage.DANG_KY).isRequired(required).isMultiple(false).thuTuHienThi(order).build();
    }

    private static DeTaiHoSoSnapshot snapshot(BieuMauTemplate t, boolean required) {
        return DeTaiHoSoSnapshot.builder().deTaiId(DE_TAI_ID).giaiDoan(DocumentStage.DANG_KY)
                .bieuMauId(t.getId()).maBieuMau(t.getMaBieuMau()).tenBieuMau(t.getTenBieuMau())
                .isRequired(required).isMultiple(false).thuTuHienThi(1).build();
    }
}
