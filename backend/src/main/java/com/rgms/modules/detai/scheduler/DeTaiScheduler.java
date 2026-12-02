package com.rgms.modules.detai.scheduler;

import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.detai.service.ResearchTopicService;
import com.rgms.shared.enums.TopicState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * DeTaiScheduler — Scheduler auto-treo đề tài quá hạn (E1, E2, E6, E8).
 *
 * Ngưỡng ngày đọc runtime từ {@code cau_hinh_he_thong} theo Kỳ NCKH của từng đề tài
 * (specs/luong-1/ngoai-le.md, specs/luong-admin/gd-0-1-cau-hinh-chuong-trinh.md).
 * Kỳ chưa có tham số → dùng {@link SystemConfigService#DEFAULT_CONFIGS}.
 *
 * Các trường hợp auto-treo:
 *   [E1] DRAFT quá {@value #KEY_DRAFT} ngày từ ngày tạo.
 *   [E2] CHO_BO_SUNG_HO_SO quá {@value #KEY_BO_SUNG} ngày từ lần cập nhật cuối.
 *   [E6] CHO_CHINH_SUA_THUYET_MINH quá {@value #KEY_SUA_TM} ngày từ lần cập nhật cuối.
 *   [E8] DANG_LAP_HOP_DONG quá {@value #KEY_HOP_DONG} ngày và GV chưa đồng ý hợp đồng.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeTaiScheduler {

    static final String KEY_DRAFT    = "deadline_treo_draft_ngay";
    static final String KEY_BO_SUNG  = "deadline_treo_bo_sung_ngay";
    static final String KEY_SUA_TM   = "deadline_treo_sua_thuyet_minh_ngay";
    static final String KEY_HOP_DONG = "deadline_treo_lap_hop_dong_ngay";

    /** Long ID của tài khoản Admin system (seed id=1). */
    private static final Long SYSTEM_ACTOR_ID = 1L;

    private final DeTaiRepository deTaiRepository;
    private final ResearchTopicService researchTopicService;
    private final SystemConfigService systemConfigService;

    // E1: DRAFT quá hạn (01:00)
    @Scheduled(cron = "0 0 1 * * ?")
    public int treoDraftQuaHan() {
        return treoQuaHan("E1", TopicState.DRAFT, KEY_DRAFT, DeTai::getCreatedAt, d -> true);
    }

    // E2: CHO_BO_SUNG_HO_SO quá hạn bổ sung (01:02)
    @Scheduled(cron = "0 2 1 * * ?")
    public int treoBoSungQuaHan() {
        return treoQuaHan("E2", TopicState.CHO_BO_SUNG_HO_SO, KEY_BO_SUNG, DeTai::getUpdatedAt, d -> true);
    }

    // E6: CHO_CHINH_SUA_THUYET_MINH quá hạn (01:05)
    @Scheduled(cron = "0 5 1 * * ?")
    public int treoSuaThuyetMinhQuaHan() {
        return treoQuaHan("E6", TopicState.CHO_CHINH_SUA_THUYET_MINH, KEY_SUA_TM, DeTai::getUpdatedAt, d -> true);
    }

    // E8: DANG_LAP_HOP_DONG quá hạn GV xác nhận (01:10)
    @Scheduled(cron = "0 10 1 * * ?")
    public int treoHopDongQuaHan() {
        return treoQuaHan("E8", TopicState.DANG_LAP_HOP_DONG, KEY_HOP_DONG, DeTai::getUpdatedAt,
                d -> Boolean.FALSE.equals(d.getGvDaDongYHopDong()));
    }

    /**
     * Treo mọi đề tài ở {@code state} có mốc thời gian cũ hơn ngưỡng của kỳ chứa nó.
     *
     * @return số đề tài đã treo
     */
    private int treoQuaHan(String tag, TopicState state, String configKey,
                           Function<DeTai, LocalDateTime> mocThoiGian, Predicate<DeTai> dieuKienThem) {
        LocalDateTime now = LocalDateTime.now();
        int macDinh = Integer.parseInt(SystemConfigService.DEFAULT_CONFIGS.get(configKey));
        List<DeTai> danhSach = deTaiRepository.findAllByStatus(state);
        int count = 0;

        for (DeTai deTai : danhSach) {
            LocalDateTime moc = mocThoiGian.apply(deTai);
            if (moc == null || !dieuKienThem.test(deTai)) {
                continue;
            }
            Long kyId = deTai.getKyNckh() != null ? deTai.getKyNckh().getId() : null;
            int soNgay = kyId != null
                    ? systemConfigService.getConfigInt(kyId, configKey, macDinh)
                    : macDinh;
            if (!moc.isBefore(now.minusDays(soNgay))) {
                continue;
            }
            try {
                researchTopicService.autoTreoDeTai(deTai.getId(), SYSTEM_ACTOR_ID);
                count++;
                log.info("[Scheduler-{}] Auto-treo {} id={} moc={} nguong={} ngay",
                        tag, state, deTai.getId(), moc, soNgay);
            } catch (Exception e) {
                log.error("[Scheduler-{}] Lỗi khi treo deTai id={}: {}", tag, deTai.getId(), e.getMessage());
            }
        }

        if (count > 0) {
            log.info("[Scheduler-{}] Đã treo {} đề tài {}.", tag, count, state);
        }
        return count;
    }
}
