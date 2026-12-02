package com.rgms.modules.detai.service;

import com.rgms.modules.admin.entity.BieuMauTemplate;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.entity.DocumentStage;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tính Quy định hồ sơ áp dụng cho một đề tài — gd-0-1-cau-hinh-chuong-trinh.md F-AD-03.
 *
 * <ul>
 *   <li><b>BR-01 (kiểm tra động):</b> danh sách tài liệu lấy từ {@code document_requirement_configs}
 *       của chương trình đề tài thuộc về; tài liệu được tính "đã nộp" khi
 *       {@code tai_lieu.loai_file = bieu_mau_templates.ma_bieu_mau}.</li>
 *   <li><b>BR-02 (snapshot):</b> khi đề tài nộp hồ sơ ở một giai đoạn, danh sách được chốt vào
 *       {@code de_tai_ho_so_snapshot}; từ đó mọi kiểm tra/hiển thị dùng snapshot thay vì cấu hình hiện hành.</li>
 *   <li>Số phản biện đề xuất tối thiểu đọc từ {@code cau_hinh_he_thong} của Kỳ NCKH
 *       (key {@value #KEY_PB_TOI_THIEU}), mặc định {@value #DEFAULT_PB_TOI_THIEU}.</li>
 * </ul>
 *
 * Fallback MAC_DINH (đề tài trước V024 chưa có chương trình, hoặc chương trình chưa cấu hình giai đoạn):
 * bắt buộc 1 file {@value #LOAI_THUYET_MINH} — giữ hành vi cũ.
 */
@Service
@RequiredArgsConstructor
public class HoSoRequirementService {

    public static final String KEY_PB_TOI_THIEU = "phan_bien_de_xuat_toi_thieu";
    public static final int DEFAULT_PB_TOI_THIEU = 2;

    public static final String LOAI_THUYET_MINH = "THUYET_MINH";
    static final String TEN_THUYET_MINH = "Thuyết minh đề tài";

    public static final String NGUON_SNAPSHOT = "SNAPSHOT";
    public static final String NGUON_CHUONG_TRINH = "CHUONG_TRINH";
    public static final String NGUON_MAC_DINH = "MAC_DINH";

    private final DocumentRequirementConfigRepository requirementRepository;
    private final BieuMauTemplateRepository bieuMauRepository;
    private final DeTaiHoSoSnapshotRepository snapshotRepository;
    private final TaiLieuRepository taiLieuRepository;
    private final PhanBienDeXuatRepository phanBienDeXuatRepository;
    private final SystemConfigService systemConfigService;

    /** Một dòng quy định đã được phân giải (từ snapshot, cấu hình chương trình hoặc mặc định). */
    public record Requirement(Long bieuMauId, String maBieuMau, String tenBieuMau,
                              boolean batBuoc, boolean nopNhieuFile, int thuTu) {}

    /** Kết quả phân giải quy định kèm nguồn. */
    public record ResolvedRequirements(String nguon, LocalDateTime snapshotAt, List<Requirement> items) {}

    // ── Quy định ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ResolvedRequirements resolve(DeTai deTai, DocumentStage stage) {
        List<DeTaiHoSoSnapshot> snapshot =
                snapshotRepository.findByDeTaiIdAndGiaiDoanOrderByThuTuHienThiAsc(deTai.getId(), stage);
        if (!snapshot.isEmpty()) {
            List<Requirement> items = snapshot.stream()
                    .map(s -> new Requirement(s.getBieuMauId(), s.getMaBieuMau(), s.getTenBieuMau(),
                            Boolean.TRUE.equals(s.getIsRequired()), Boolean.TRUE.equals(s.getIsMultiple()),
                            s.getThuTuHienThi() == null ? 0 : s.getThuTuHienThi()))
                    .toList();
            LocalDateTime at = snapshot.stream().map(DeTaiHoSoSnapshot::getSnapshotAt)
                    .filter(java.util.Objects::nonNull).min(Comparator.naturalOrder()).orElse(null);
            return new ResolvedRequirements(NGUON_SNAPSHOT, at, items);
        }

        if (deTai.getChuongTrinh() != null) {
            List<DocumentRequirementConfig> configs = requirementRepository
                    .findByChuongTrinhIdAndGiaiDoanOrderByThuTuHienThiAsc(deTai.getChuongTrinh().getId(), stage);
            if (!configs.isEmpty()) {
                Map<Long, BieuMauTemplate> templates = bieuMauRepository
                        .findAllById(configs.stream().map(DocumentRequirementConfig::getBieuMauId).distinct().toList())
                        .stream().collect(Collectors.toMap(BieuMauTemplate::getId, Function.identity()));
                List<Requirement> items = configs.stream()
                        .filter(c -> templates.containsKey(c.getBieuMauId()))
                        .map(c -> {
                            BieuMauTemplate t = templates.get(c.getBieuMauId());
                            return new Requirement(t.getId(), t.getMaBieuMau(), t.getTenBieuMau(),
                                    Boolean.TRUE.equals(c.getIsRequired()), Boolean.TRUE.equals(c.getIsMultiple()),
                                    c.getThuTuHienThi() == null ? 0 : c.getThuTuHienThi());
                        })
                        .toList();
                return new ResolvedRequirements(NGUON_CHUONG_TRINH, null, items);
            }
        }

        return new ResolvedRequirements(NGUON_MAC_DINH, null,
                List.of(new Requirement(null, LOAI_THUYET_MINH, TEN_THUYET_MINH, true, true, 0)));
    }

    /**
     * Chốt snapshot (BR-02) — idempotent: nếu giai đoạn đã có snapshot thì giữ nguyên.
     * Gọi ngay sau khi đề tài nộp hồ sơ thành công.
     */
    @Transactional
    public void snapshotIfAbsent(DeTai deTai, DocumentStage stage) {
        if (snapshotRepository.existsByDeTaiIdAndGiaiDoan(deTai.getId(), stage)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<DeTaiHoSoSnapshot> rows = resolve(deTai, stage).items().stream()
                .map(r -> DeTaiHoSoSnapshot.builder()
                        .deTaiId(deTai.getId())
                        .giaiDoan(stage)
                        .bieuMauId(r.bieuMauId())
                        .maBieuMau(r.maBieuMau())
                        .tenBieuMau(r.tenBieuMau())
                        .isRequired(r.batBuoc())
                        .isMultiple(r.nopNhieuFile())
                        .thuTuHienThi(r.thuTu())
                        .snapshotAt(now)
                        .build())
                .toList();
        snapshotRepository.saveAll(rows);
    }

    /** Số phản biện đề xuất tối thiểu theo cấu hình Kỳ NCKH của đề tài (F-AD-10). */
    @Transactional(readOnly = true)
    public int minPhanBienDeXuat(DeTai deTai) {
        if (deTai.getKyNckh() == null || deTai.getKyNckh().getId() == null) {
            return DEFAULT_PB_TOI_THIEU;
        }
        Integer v = systemConfigService.getConfigInt(deTai.getKyNckh().getId(), KEY_PB_TOI_THIEU, DEFAULT_PB_TOI_THIEU);
        return v == null || v < 0 ? DEFAULT_PB_TOI_THIEU : v;
    }

    /** Đếm số file đã nộp theo loai_file (= mã biểu mẫu). */
    @Transactional(readOnly = true)
    public Map<String, Long> demTaiLieuTheoLoai(Long deTaiId) {
        return taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(deTaiId).stream()
                .filter(t -> t.getLoaiFile() != null)
                .collect(Collectors.groupingBy(TaiLieu::getLoaiFile, Collectors.counting()));
    }

    /** Các quy định bắt buộc chưa có file nào. */
    public List<Requirement> thieuBatBuoc(ResolvedRequirements resolved, Map<String, Long> daNop) {
        return resolved.items().stream()
                .filter(Requirement::batBuoc)
                .filter(r -> daNop.getOrDefault(r.maBieuMau(), 0L) == 0L)
                .toList();
    }

    // ── Checklist cho FE ────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public HoSoChecklistResponse buildChecklist(DeTai deTai, DocumentStage stage) {
        ResolvedRequirements resolved = resolve(deTai, stage);
        Map<String, Long> daNop = demTaiLieuTheoLoai(deTai.getId());
        List<HoSoChecklistResponse.Item> items = resolved.items().stream()
                .map(r -> {
                    long n = daNop.getOrDefault(r.maBieuMau(), 0L);
                    return HoSoChecklistResponse.Item.builder()
                            .bieuMauId(r.bieuMauId())
                            .maBieuMau(r.maBieuMau())
                            .tenBieuMau(r.tenBieuMau())
                            .batBuoc(r.batBuoc())
                            .nopNhieuFile(r.nopNhieuFile())
                            .thuTu(r.thuTu())
                            .soFileDaNop(n)
                            .ok(!r.batBuoc() || n > 0)
                            .build();
                })
                .toList();

        int minPb = minPhanBienDeXuat(deTai);
        long soPb = phanBienDeXuatRepository.countByDeTaiId(deTai.getId());

        return HoSoChecklistResponse.builder()
                .giaiDoan(stage.name())
                .nguonQuyDinh(resolved.nguon())
                .snapshotAt(resolved.snapshotAt())
                .chuongTrinhId(deTai.getChuongTrinh() != null ? deTai.getChuongTrinh().getId() : null)
                .chuongTrinh(deTai.getChuongTrinh() != null ? deTai.getChuongTrinh().getTenChuongTrinh() : null)
                .taiLieu(items)
                .phanBienDeXuatToiThieu(minPb)
                .soPhanBienDeXuat(soPb)
                .daDuDieuKien(items.stream().allMatch(HoSoChecklistResponse.Item::isOk) && soPb >= minPb)
                .build();
    }
}
