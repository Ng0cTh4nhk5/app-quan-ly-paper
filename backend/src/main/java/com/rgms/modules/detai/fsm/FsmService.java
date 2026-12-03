package com.rgms.modules.detai.fsm;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Máy trạng thái đề tài — NƠI DUY NHẤT được đổi {@code DeTai.status} (BR-15).
 *
 * Bảng chuyển trạng thái khớp docs/reality/analysis/state-machine.md §3 (T01–T11, E01–E10, E18)
 * và docs/specs/luong-1/ngoai-le.md. Luồng 2/3 (T12–T20, E11–E17) chưa triển khai: mọi sự kiện ở
 * các trạng thái đó bị từ chối, trừ ADMIN_THU_HOI.
 *
 * Mỗi lần chuyển: kiểm tra bảng → đổi trạng thái (optimistic lock qua @Version) → ghi AuditLog
 * với mã hành động + mức độ theo đặc tả và meta (vd lý do).
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class FsmService {

    public static final String NGUON_RUT = "RUT";
    public static final String NGUON_HUY = "HUY";

    private final DeTaiRepository deTaiRepository;
    private final AuditLogWriter auditLogWriter;

    /** Kết quả chuyển trạng thái. */
    public record Outcome(TopicState next, String nguonChoHoanTra, boolean withAdvance) {
        static Outcome to(TopicState next) {
            return new Outcome(next, null, false);
        }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public DeTai transition(Long deTaiId, TopicEvent event, Long actorId) {
        return transition(deTaiId, event, actorId, null);
    }

    /**
     * @param actorId null = hệ thống (scheduler)
     * @param meta    dữ liệu ghi kèm AuditLog (vd {"lyDo": "..."}); có thể null
     */
    public DeTai transition(Long deTaiId, TopicEvent event, Long actorId, Map<String, ?> meta) {
        DeTai deTai = deTaiRepository.findById(deTaiId)
                .orElseThrow(() -> new BusinessException("FSM_NOT_FOUND",
                        "Không tìm thấy đề tài với id: " + deTaiId, HttpStatus.NOT_FOUND));

        TopicState current = deTai.getStatus();
        Outcome outcome = resolve(deTai, event)
                .orElseThrow(() -> invalid(current, event));

        deTai.setStatus(outcome.next());
        if (outcome.nguonChoHoanTra() != null) {
            deTai.setNguonChoHoanTra(outcome.nguonChoHoanTra());
        }
        DeTai saved = deTaiRepository.save(deTai);

        auditLogWriter.write(saved, actorId,
                outcome.withAdvance() ? event.auditActionWithAdvance() : event.auditAction(),
                event.severity(), current.name(), outcome.next().name(), meta);

        log.info("[FSM] DeTai={} | {} + {} → {} | Actor={}",
                deTaiId, current, event, outcome.next(), actorId == null ? "SYSTEM" : actorId);
        return saved;
    }

    /** Sự kiện có hợp lệ ở trạng thái hiện tại không — không throw, dùng cho can-actions. */
    @Transactional(readOnly = true)
    public boolean canTransition(DeTai deTai, TopicEvent event) {
        return resolve(deTai, event).isPresent();
    }

    // ── Bảng chuyển trạng thái ────────────────────────────────────────────────

    Optional<Outcome> resolve(DeTai deTai, TopicEvent event) {
        TopicState current = deTai.getStatus();

        // E18: Admin thu hồi từ bất kỳ trạng thái nào (kể cả đã kết thúc), trừ khi đã bị thu hồi.
        if (event == TopicEvent.ADMIN_THU_HOI) {
            return current == TopicState.BI_THU_HOI
                    ? Optional.empty()
                    : Optional.of(Outcome.to(TopicState.BI_THU_HOI));
        }
        if (current.isTerminal()) {
            return Optional.empty();
        }

        TopicState next = switch (current) {
            // S0 — E01 tự treo; §5.6 rút (chưa ký HĐ → thẳng DA_RUT)
            case DRAFT -> switch (event) {
                case GV_GUI_HO_SO -> TopicState.CHO_PNCKH_XEM_XET;
                case HE_THONG_TREO -> TopicState.BI_TREO;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            case CHO_PNCKH_XEM_XET -> switch (event) {
                case PNCKH_TIEP_NHAN -> TopicState.DANG_XEM_XET_BOI_PNCKH;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            case DANG_XEM_XET_BOI_PNCKH -> switch (event) {
                case PNCKH_YEU_CAU_BO_SUNG -> TopicState.CHO_BO_SUNG_HO_SO;
                case PNCKH_LAP_TO_PB -> TopicState.DANG_PHAN_BIEN;
                case PNCKH_TU_CHOI_HO_SO -> TopicState.BI_TU_CHOI;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            // E02: tự treo hoặc NCKH treo thủ công
            case CHO_BO_SUNG_HO_SO -> switch (event) {
                case GV_NOP_BO_SUNG -> TopicState.DANG_XEM_XET_BOI_PNCKH;
                case HE_THONG_TREO, PNCKH_TREO -> TopicState.BI_TREO;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            case DANG_PHAN_BIEN -> switch (event) {
                case PNCKH_ACCEPT_PB -> TopicState.DANG_LAP_HOP_DONG;
                case PNCKH_YEU_CAU_SUA_TM -> TopicState.CHO_CHINH_SUA_THUYET_MINH;
                case PNCKH_TU_CHOI_SAU_PB -> TopicState.BI_TU_CHOI;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            // E05
            case CHO_CHINH_SUA_THUYET_MINH -> switch (event) {
                case GV_NOP_SUA_TM -> TopicState.DANG_PHAN_BIEN;
                case HE_THONG_TREO, PNCKH_TREO -> TopicState.BI_TREO;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            // E06
            case DANG_LAP_HOP_DONG -> switch (event) {
                case HAI_BEN_KY_HD -> TopicState.DANG_THUC_HIEN;
                case HE_THONG_TREO, PNCKH_TREO -> TopicState.BI_TREO;
                case NCKH_XAC_NHAN_RUT -> TopicState.DA_RUT;
                default -> null;
            };
            // T11; E07–E10 xử lý riêng bên dưới vì phụ thuộc tạm ứng đã giải ngân
            case DANG_THUC_HIEN -> switch (event) {
                case PNCKH_XAC_NHAN_DU_DK_NT -> TopicState.CHO_NGHIEM_THU;
                default -> null;
            };
            // Luồng 2/3: chưa triển khai (Stage 1/2)
            default -> null;
        };
        if (next != null) {
            return Optional.of(Outcome.to(next));
        }

        if (current == TopicState.DANG_THUC_HIEN
                && (event == TopicEvent.NCKH_XAC_NHAN_RUT || event == TopicEvent.PNCKH_HUY_DE_TAI)) {
            boolean coTamUng = deTai.getTongTamUngDaGiaiNgan() != null
                    && deTai.getTongTamUngDaGiaiNgan().compareTo(BigDecimal.ZERO) > 0;
            String nguon = event == TopicEvent.NCKH_XAC_NHAN_RUT ? NGUON_RUT : NGUON_HUY;
            if (coTamUng) {
                // E08 / E10: có tạm ứng → chờ hoàn trả (xử lý tiếp ở Luồng 3)
                return Optional.of(new Outcome(TopicState.CHO_HOAN_TRA_TAM_UNG, nguon, true));
            }
            // E07 / E09
            return Optional.of(Outcome.to(
                    event == TopicEvent.NCKH_XAC_NHAN_RUT ? TopicState.DA_RUT : TopicState.DA_HUY));
        }
        return Optional.empty();
    }

    private BusinessException invalid(TopicState current, TopicEvent event) {
        if (current.isTerminal()) {
            return new BusinessException("FSM_TERMINAL_STATE",
                    "Đề tài đã kết thúc (trạng thái: " + current + "). Không thể thực hiện thêm thao tác.",
                    HttpStatus.CONFLICT);
        }
        return new BusinessException("FSM_INVALID_TRANSITION",
                "Thao tác [" + event + "] không hợp lệ khi đề tài đang ở trạng thái [" + current + "].",
                HttpStatus.CONFLICT);
    }
}
