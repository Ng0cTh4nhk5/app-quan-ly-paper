package com.rgms.modules.detai.fsm;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static com.rgms.shared.enums.TopicEvent.*;
import static com.rgms.shared.enums.TopicState.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bảng chuyển trạng thái đối chiếu với docs/reality/analysis/state-machine.md §3 và
 * docs/specs/luong-1/ngoai-le.md. Kiểm TOÀN BỘ cặp (trạng thái × sự kiện): cặp nào không có trong
 * bảng mong đợi phải bị từ chối — bắt được cả transition thừa lẫn thiếu.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FsmService — bảng chuyển trạng thái theo spec")
class FsmServiceTest {

    @Mock DeTaiRepository deTaiRepository;
    @Mock AuditLogWriter auditLogWriter;
    @InjectMocks FsmService fsm;

    /** Chuyển trạng thái không phụ thuộc tạm ứng (Luồng 1 + ngoại lệ). */
    private static final Map<TopicState, Map<TopicEvent, TopicState>> EXPECTED = new EnumMap<>(TopicState.class);

    private static void t(TopicState from, TopicEvent event, TopicState to) {
        EXPECTED.computeIfAbsent(from, k -> new EnumMap<>(TopicEvent.class)).put(event, to);
    }

    static {
        // T02, E01, rút trước ký HĐ
        t(DRAFT, GV_GUI_HO_SO, CHO_PNCKH_XEM_XET);
        t(DRAFT, HE_THONG_TREO, BI_TREO);
        t(DRAFT, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T03
        t(CHO_PNCKH_XEM_XET, PNCKH_TIEP_NHAN, DANG_XEM_XET_BOI_PNCKH);
        t(CHO_PNCKH_XEM_XET, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T04, T06, E03
        t(DANG_XEM_XET_BOI_PNCKH, PNCKH_YEU_CAU_BO_SUNG, CHO_BO_SUNG_HO_SO);
        t(DANG_XEM_XET_BOI_PNCKH, PNCKH_LAP_TO_PB, DANG_PHAN_BIEN);
        t(DANG_XEM_XET_BOI_PNCKH, PNCKH_TU_CHOI_HO_SO, BI_TU_CHOI);
        t(DANG_XEM_XET_BOI_PNCKH, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T05, E02
        t(CHO_BO_SUNG_HO_SO, GV_NOP_BO_SUNG, DANG_XEM_XET_BOI_PNCKH);
        t(CHO_BO_SUNG_HO_SO, HE_THONG_TREO, BI_TREO);
        t(CHO_BO_SUNG_HO_SO, PNCKH_TREO, BI_TREO);
        t(CHO_BO_SUNG_HO_SO, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T07, T09, E04
        t(DANG_PHAN_BIEN, PNCKH_ACCEPT_PB, DANG_LAP_HOP_DONG);
        t(DANG_PHAN_BIEN, PNCKH_YEU_CAU_SUA_TM, CHO_CHINH_SUA_THUYET_MINH);
        t(DANG_PHAN_BIEN, PNCKH_TU_CHOI_SAU_PB, BI_TU_CHOI);
        t(DANG_PHAN_BIEN, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T08, E05
        t(CHO_CHINH_SUA_THUYET_MINH, GV_NOP_SUA_TM, DANG_PHAN_BIEN);
        t(CHO_CHINH_SUA_THUYET_MINH, HE_THONG_TREO, BI_TREO);
        t(CHO_CHINH_SUA_THUYET_MINH, PNCKH_TREO, BI_TREO);
        t(CHO_CHINH_SUA_THUYET_MINH, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T10, E06
        t(DANG_LAP_HOP_DONG, HAI_BEN_KY_HD, DANG_THUC_HIEN);
        t(DANG_LAP_HOP_DONG, HE_THONG_TREO, BI_TREO);
        t(DANG_LAP_HOP_DONG, PNCKH_TREO, BI_TREO);
        t(DANG_LAP_HOP_DONG, NCKH_XAC_NHAN_RUT, DA_RUT);
        // T11 (E07–E10 phụ thuộc tạm ứng — kiểm riêng)
        t(DANG_THUC_HIEN, PNCKH_XAC_NHAN_DU_DK_NT, CHO_NGHIEM_THU);
    }

    private static boolean dependsOnAdvance(TopicState s, TopicEvent e) {
        return s == DANG_THUC_HIEN && (e == NCKH_XAC_NHAN_RUT || e == PNCKH_HUY_DE_TAI);
    }

    static Stream<Arguments> allPairs() {
        List<Arguments> args = new ArrayList<>();
        for (TopicState s : TopicState.values()) {
            for (TopicEvent e : TopicEvent.values()) {
                if (e == ADMIN_THU_HOI || dependsOnAdvance(s, e)) continue;
                args.add(Arguments.of(s, e));
            }
        }
        return args.stream();
    }

    @ParameterizedTest(name = "{0} + {1}")
    @MethodSource("allPairs")
    @DisplayName("Mọi cặp (trạng thái, sự kiện) khớp bảng spec; ngoài bảng → bị từ chối")
    void tableMatchesSpec(TopicState state, TopicEvent event) {
        Optional<FsmService.Outcome> outcome = fsm.resolve(topic(state, null), event);
        TopicState expected = EXPECTED.getOrDefault(state, Map.of()).get(event);
        if (expected == null) {
            assertThat(outcome).as("%s + %s phải bị từ chối", state, event).isEmpty();
        } else {
            assertThat(outcome).isPresent();
            assertThat(outcome.get().next()).isEqualTo(expected);
            assertThat(outcome.get().nguonChoHoanTra()).isNull();
            assertThat(outcome.get().withAdvance()).isFalse();
        }
    }

    @Test
    @DisplayName("E09/E07: rút/huỷ khi đang thực hiện, chưa tạm ứng → DA_RUT / DA_HUY")
    void withdrawOrCancelWithoutAdvance() {
        for (BigDecimal noAdvance : new BigDecimal[]{null, BigDecimal.ZERO}) {
            assertThat(fsm.resolve(topic(DANG_THUC_HIEN, noAdvance), NCKH_XAC_NHAN_RUT))
                    .get().isEqualTo(new FsmService.Outcome(DA_RUT, null, false));
            assertThat(fsm.resolve(topic(DANG_THUC_HIEN, noAdvance), PNCKH_HUY_DE_TAI))
                    .get().isEqualTo(new FsmService.Outcome(DA_HUY, null, false));
        }
    }

    @Test
    @DisplayName("E10/E08: rút/huỷ khi đã giải ngân tạm ứng → CHO_HOAN_TRA_TAM_UNG + nguồn RUT/HUY")
    void withdrawOrCancelWithAdvance() {
        BigDecimal daUng = new BigDecimal("1000000");
        assertThat(fsm.resolve(topic(DANG_THUC_HIEN, daUng), NCKH_XAC_NHAN_RUT))
                .get().isEqualTo(new FsmService.Outcome(CHO_HOAN_TRA_TAM_UNG, "RUT", true));
        assertThat(fsm.resolve(topic(DANG_THUC_HIEN, daUng), PNCKH_HUY_DE_TAI))
                .get().isEqualTo(new FsmService.Outcome(CHO_HOAN_TRA_TAM_UNG, "HUY", true));
    }

    @ParameterizedTest
    @EnumSource(TopicState.class)
    @DisplayName("E18: Admin thu hồi từ mọi trạng thái, trừ khi đã bị thu hồi")
    void adminRevokeFromAnyState(TopicState state) {
        Optional<FsmService.Outcome> outcome = fsm.resolve(topic(state, null), ADMIN_THU_HOI);
        if (state == BI_THU_HOI) {
            assertThat(outcome).isEmpty();
        } else {
            assertThat(outcome).get().extracting(FsmService.Outcome::next).isEqualTo(BI_THU_HOI);
        }
    }

    @Test
    @DisplayName("transition(): đổi trạng thái, ghi nguồn hoàn trả, audit đúng mã + mức độ + meta")
    void transitionPersistsAndAudits() {
        DeTai dt = topic(DANG_THUC_HIEN, new BigDecimal("500000"));
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(dt));
        when(deTaiRepository.save(dt)).thenReturn(dt);
        Map<String, Object> meta = Map.of("lyDo", "x");

        DeTai result = fsm.transition(1L, PNCKH_HUY_DE_TAI, 9L, meta);

        assertThat(result.getStatus()).isEqualTo(CHO_HOAN_TRA_TAM_UNG);
        assertThat(result.getNguonChoHoanTra()).isEqualTo("HUY");
        verify(auditLogWriter).write(dt, 9L, "HUY_DE_TAI_CO_TAM_UNG", "CRITICAL",
                "DANG_THUC_HIEN", "CHO_HOAN_TRA_TAM_UNG", meta);
    }

    @Test
    @DisplayName("transition(): hệ thống (actor null) tự treo → AUTO_TREO / WARNING")
    void systemTransitionHasNullActor() {
        DeTai dt = topic(DRAFT, null);
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(dt));
        when(deTaiRepository.save(dt)).thenReturn(dt);

        fsm.transition(1L, HE_THONG_TREO, null);

        verify(auditLogWriter).write(dt, null, "AUTO_TREO", "WARNING", "DRAFT", "BI_TREO", null);
    }

    @Test
    @DisplayName("transition(): đề tài không tồn tại → 404 FSM_NOT_FOUND")
    void notFound() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> fsm.transition(1L, GV_GUI_HO_SO, 2L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("transition(): trạng thái cuối → 409 FSM_TERMINAL_STATE, không lưu, không audit")
    void terminalStateRejected() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic(DA_RUT, null)));
        assertThatThrownBy(() -> fsm.transition(1L, GV_GUI_HO_SO, 2L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(be.getErrorCode()).isEqualTo("FSM_TERMINAL_STATE");
                });
        verify(deTaiRepository, never()).save(any());
        verify(auditLogWriter, never()).write(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("transition(): sự kiện sai trạng thái → 409 FSM_INVALID_TRANSITION")
    void invalidTransitionRejected() {
        when(deTaiRepository.findById(1L)).thenReturn(Optional.of(topic(DRAFT, null)));
        assertThatThrownBy(() -> fsm.transition(1L, HAI_BEN_KY_HD, 2L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("FSM_INVALID_TRANSITION"));
    }

    private static DeTai topic(TopicState state, BigDecimal daGiaiNgan) {
        DeTai dt = new DeTai();
        dt.setId(1L);
        dt.setStatus(state);
        dt.setTongTamUngDaGiaiNgan(daGiaiNgan);
        return dt;
    }
}
