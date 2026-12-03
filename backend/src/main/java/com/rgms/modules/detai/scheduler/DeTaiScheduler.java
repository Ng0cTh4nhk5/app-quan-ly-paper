package com.rgms.modules.detai.scheduler;

import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.Roles;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SYS-01 — tự động treo đề tài quá hạn không phản hồi (docs/specs/luong-1/ngoai-le.md §1).
 *
 * <ul>
 *   <li>Chỉ áp dụng cho Draft (E01), Cho_Bo_Sung_Ho_So (E02), Cho_Chinh_Sua_Thuyet_Minh (E05),
 *       Dang_Lap_Hop_Dong (E06).</li>
 *   <li>Mốc tính hạn = thời điểm đề tài chuyển VÀO trạng thái hiện tại (lấy từ AuditLog);
 *       Draft tính từ ngày tạo. Không dùng {@code updated_at} vì mọi lần lưu đề tài đều đổi nó.</li>
 *   <li>Ngưỡng ngày đọc theo Kỳ NCKH của đề tài ({@code cau_hinh_he_thong}), thiếu thì dùng mặc định.</li>
 *   <li>Mỗi đề tài treo trong transaction riêng: lỗi 1 đề tài không chặn các đề tài khác.
 *       Actor = hệ thống (null), AuditLog AUTO_TREO / WARNING, email GV + Phòng NCKH.</li>
 * </ul>
 */
@Slf4j
@Component
public class DeTaiScheduler {

    static final Map<TopicState, String> CONFIG_KEY_BY_STATE;
    static {
        Map<TopicState, String> m = new LinkedHashMap<>();
        m.put(TopicState.DRAFT, "deadline_treo_draft_ngay");
        m.put(TopicState.CHO_BO_SUNG_HO_SO, "deadline_treo_bo_sung_ngay");
        m.put(TopicState.CHO_CHINH_SUA_THUYET_MINH, "deadline_treo_sua_thuyet_minh_ngay");
        m.put(TopicState.DANG_LAP_HOP_DONG, "deadline_treo_lap_hop_dong_ngay");
        CONFIG_KEY_BY_STATE = Map.copyOf(m);
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DeTaiRepository deTaiRepository;
    private final AuditLogRepository auditLogRepository;
    private final SystemConfigService systemConfigService;
    private final FsmService fsmService;
    private final TopicNotifier notifier;
    private final TransactionTemplate tx;

    public DeTaiScheduler(DeTaiRepository deTaiRepository, AuditLogRepository auditLogRepository,
                          SystemConfigService systemConfigService, FsmService fsmService,
                          TopicNotifier notifier, PlatformTransactionManager txManager) {
        this.deTaiRepository = deTaiRepository;
        this.auditLogRepository = auditLogRepository;
        this.systemConfigService = systemConfigService;
        this.fsmService = fsmService;
        this.notifier = notifier;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Chạy hằng ngày lúc 01:00 (giờ Việt Nam). */
    @Scheduled(cron = "${app.scheduler.auto-treo-cron:0 0 1 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void chayHangNgay() {
        int tong = treoQuaHan(LocalDateTime.now());
        if (tong > 0) {
            log.info("[SYS-01] Đã tự động treo {} đề tài.", tong);
        }
    }

    /** @return số đề tài đã treo */
    public int treoQuaHan(LocalDateTime now) {
        int count = 0;
        for (Map.Entry<TopicState, String> e : CONFIG_KEY_BY_STATE.entrySet()) {
            for (DeTai deTai : deTaiRepository.findAllByStatus(e.getKey())) {
                try {
                    Boolean treo = tx.execute(s -> treoNeuQuaHan(deTai.getId(), e.getKey(), e.getValue(), now));
                    if (Boolean.TRUE.equals(treo)) count++;
                } catch (RuntimeException ex) {
                    log.error("[SYS-01] Lỗi khi xét treo đề tài id={}: {}", deTai.getId(), ex.getMessage(), ex);
                }
            }
        }
        return count;
    }

    private boolean treoNeuQuaHan(Long deTaiId, TopicState state, String configKey, LocalDateTime now) {
        DeTai deTai = deTaiRepository.findById(deTaiId).orElse(null);
        if (deTai == null || deTai.getStatus() != state) {
            return false; // đã đổi trạng thái kể từ lúc quét
        }
        LocalDateTime moc = mocKichHoat(deTai);
        if (moc == null) {
            log.warn("[SYS-01] Đề tài id={} ở {} không có mốc kích hoạt — bỏ qua.", deTaiId, state);
            return false;
        }
        int macDinh = Integer.parseInt(SystemConfigService.DEFAULT_CONFIGS.get(configKey));
        int soNgay = deTai.getKyNckh() != null
                ? systemConfigService.getConfigInt(deTai.getKyNckh().getId(), configKey, macDinh)
                : macDinh;
        if (!now.isAfter(moc.plusDays(soNgay))) {
            return false;
        }

        DeTai treo = fsmService.transition(deTaiId, TopicEvent.HE_THONG_TREO, null,
                AuditLogWriter.meta("lyDo", "Quá " + soNgay + " ngày không phản hồi",
                        "soNgay", soNgay, "mocKichHoat", moc.toString(), "trangThaiTruoc", state.name()));

        notifier.toOwner(treo, "QLNCKH - Đề tài bị tạm treo",
                "Đề tài [" + treo.getMaSo() + "] đã bị tạm treo do không có phản hồi trong " + soNgay
                        + " ngày (từ " + moc.format(DATE) + ").");
        notifier.toRole(Roles.NCKH, treo, "QLNCKH - Đề tài bị tự động tạm treo",
                "Đề tài [" + treo.getMaSo() + "] đã bị hệ thống tự động chuyển sang trạng thái tạm treo.");
        log.info("[SYS-01] Treo đề tài id={} ({}) mốc={} ngưỡng={} ngày", deTaiId, state, moc, soNgay);
        return true;
    }

    private LocalDateTime mocKichHoat(DeTai deTai) {
        if (deTai.getStatus() == TopicState.DRAFT) {
            return deTai.getCreatedAt();
        }
        return auditLogRepository.findLastEnteredAt(deTai.getId(), deTai.getStatus().name()).orElse(null);
    }
}
