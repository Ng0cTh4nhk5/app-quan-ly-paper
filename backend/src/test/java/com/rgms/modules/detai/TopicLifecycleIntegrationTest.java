package com.rgms.modules.detai;

import com.rgms.modules.detai.scheduler.DeTaiScheduler;
import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Luật nghiệp vụ Luồng 1 theo spec, đi qua HTTP thật + PostgreSQL thật.
 * Đề tài được dựng sẵn ở trạng thái cần kiểm bằng JDBC (fixture), rồi thao tác bằng API.
 */
@DisplayName("Integration — vòng đời đề tài (FSM + nghiệp vụ GĐ 1.7)")
class TopicLifecycleIntegrationTest extends IntegrationTestBase {

    private static final byte[] PDF = "%PDF-1.4\n%rgms-test\n".getBytes();

    @Autowired JdbcTemplate jdbc;
    @Autowired DeTaiScheduler scheduler;

    // ── Fixture ──────────────────────────────────────────────────────────────

    private long topic(String state) {
        return topic(state, BigDecimal.ZERO);
    }

    private long topic(String state, BigDecimal daTamUng) {
        Long gvId = userId("gv_a");
        Long kyId = jdbc.queryForObject("SELECT id FROM ky_nckh ORDER BY id LIMIT 1", Long.class);
        return jdbc.queryForObject("""
                INSERT INTO de_tai (ma_so, ten_de_tai, trang_thai, chu_nhiem_id, ky_nckh_id, don_vi_id,
                                    tong_tam_ung_da_giai_ngan)
                SELECT ?, 'Đề tài fixture', ?, u.id, ?, u.don_vi_id, ? FROM nguoi_dung u WHERE u.id = ?
                RETURNING id
                """, Long.class, "IT-" + UUID.randomUUID().toString().substring(0, 12), state, kyId, daTamUng, gvId);
    }

    /** Đề tài đang thực hiện đã ký HĐ: kinh phí, tỷ lệ tạm ứng, hạn kết thúc ghi ở cả HĐ và đề tài. */
    private long dangThucHien(BigDecimal kinhPhi, BigDecimal tyLe, LocalDate ketThuc, BigDecimal daTamUng) {
        long id = topic("DANG_THUC_HIEN", daTamUng);
        jdbc.update("UPDATE de_tai SET kinh_phi = ?, ngay_bat_dau = ?, ngay_ket_thuc = ? WHERE id = ?",
                kinhPhi, LocalDate.now().minusMonths(1), ketThuc, id);
        jdbc.update("""
                INSERT INTO hop_dong (de_tai_id, kinh_phi, ngay_bat_dau, ngay_ket_thuc, ty_le_tam_ung, trang_thai_hop_dong)
                VALUES (?, ?, ?, ?, ?, 'DA_KY')
                """, id, kinhPhi, LocalDate.now().minusMonths(1), ketThuc, tyLe);
        jdbc.update("INSERT INTO budget_proposals (topic_id, version, total_amount) VALUES (?, 1, ?)", id, kinhPhi);
        return id;
    }

    private Long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM nguoi_dung WHERE username = ?", Long.class, username);
    }

    private String state(long id) {
        return jdbc.queryForObject("SELECT trang_thai FROM de_tai WHERE id = ?", String.class, id);
    }

    private List<String> auditActions(long id) {
        return jdbc.queryForList("SELECT hanh_dong FROM audit_log WHERE de_tai_id = ? ORDER BY id", String.class, id);
    }

    private ResultActions postJson(String url, String user, Object body) throws Exception {
        return mockMvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions patchJson(String url, String user, Object body) throws Exception {
        return mockMvc.perform(patch(url).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    // ── Rút đề tài (F-GV-13 / F-NK-15, E09/E10) ──────────────────────────────

    @Nested
    @DisplayName("Rút đề tài")
    class RutDeTai {

        private long yeuCauRut(long topicId) throws Exception {
            var res = postJson("/api/v1/topics/" + topicId + "/withdraw", "gv_a", Map.of("reason", "Chuyển công tác"))
                    .andExpect(status().isCreated()).andReturn();
            return json(res).get("id").asLong();
        }

        @Test
        @DisplayName("GV yêu cầu → NCKH xác nhận → DA_RUT; audit YEU_CAU_RUT + XAC_NHAN_RUT")
        void rutTruocKyHopDong() throws Exception {
            long id = topic("DANG_PHAN_BIEN");
            long reqId = yeuCauRut(id);
            assertThat(state(id)).isEqualTo("DANG_PHAN_BIEN"); // chưa đổi khi GV mới yêu cầu

            patchJson("/api/v1/withdraw-requests/" + reqId + "/review", "nckh_b", Map.of("approved", true))
                    .andExpect(status().isOk());

            assertThat(state(id)).isEqualTo("DA_RUT");
            assertThat(auditActions(id)).containsSubsequence("YEU_CAU_RUT", "XAC_NHAN_RUT");
        }

        @Test
        @DisplayName("E10: đang thực hiện đã tạm ứng → CHO_HOAN_TRA_TAM_UNG, nguồn RUT")
        void rutCoTamUng() throws Exception {
            long id = dangThucHien(new BigDecimal("100000000"), new BigDecimal("0.50"),
                    LocalDate.now().plusMonths(6), new BigDecimal("10000000"));
            long reqId = yeuCauRut(id);
            patchJson("/api/v1/withdraw-requests/" + reqId + "/review", "nckh_b", Map.of("approved", true))
                    .andExpect(status().isOk());

            assertThat(state(id)).isEqualTo("CHO_HOAN_TRA_TAM_UNG");
            assertThat(jdbc.queryForObject("SELECT nguon_cho_hoan_tra FROM de_tai WHERE id = ?", String.class, id))
                    .isEqualTo("RUT");
            assertThat(auditActions(id)).contains("XAC_NHAN_RUT_CO_TAM_UNG");
        }

        @Test
        @DisplayName("Không rút được từ CHO_NGHIEM_THU (→ 409); không gửi 2 yêu cầu chờ cùng lúc (→ 409)")
        void guards() throws Exception {
            postJson("/api/v1/topics/" + topic("CHO_NGHIEM_THU") + "/withdraw", "gv_a", Map.of("reason", "x"))
                    .andExpect(status().isConflict());

            long id = topic("DRAFT");
            yeuCauRut(id);
            postJson("/api/v1/topics/" + id + "/withdraw", "gv_a", Map.of("reason", "lần 2"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("Đề tài đổi trạng thái sau khi GV yêu cầu (bị treo) → NCKH xác nhận bị 409, yêu cầu vẫn chờ")
        void kiemLaiTrangThaiLucXacNhan() throws Exception {
            long id = topic("CHO_BO_SUNG_HO_SO");
            long reqId = yeuCauRut(id);
            jdbc.update("UPDATE de_tai SET trang_thai = 'BI_TREO' WHERE id = ?", id);

            patchJson("/api/v1/withdraw-requests/" + reqId + "/review", "nckh_b", Map.of("approved", true))
                    .andExpect(status().isConflict());
            assertThat(jdbc.queryForObject("SELECT status FROM withdraw_requests WHERE id = ?", String.class, reqId))
                    .isEqualTo("PENDING");
            assertThat(state(id)).isEqualTo("BI_TREO");
        }

        @Test
        @DisplayName("Từ chối yêu cầu rút cần lý do; đề tài giữ nguyên trạng thái")
        void tuChoi() throws Exception {
            long id = topic("DANG_LAP_HOP_DONG");
            long reqId = yeuCauRut(id);
            patchJson("/api/v1/withdraw-requests/" + reqId + "/review", "nckh_b", Map.of("approved", false))
                    .andExpect(status().isBadRequest());
            patchJson("/api/v1/withdraw-requests/" + reqId + "/review", "nckh_b",
                    Map.of("approved", false, "feedback", "Đã gần hoàn tất"))
                    .andExpect(status().isOk());
            assertThat(state(id)).isEqualTo("DANG_LAP_HOP_DONG");
        }
    }

    // ── Huỷ / treo / thu hồi (E02/E05/E06, E07/E08, E18) ─────────────────────

    @Nested
    @DisplayName("Huỷ, treo, thu hồi")
    class NgoaiLe {

        @Test
        @DisplayName("E07: NCKH huỷ đề tài đang thực hiện chưa tạm ứng → DA_HUY (CRITICAL)")
        void huyKhongTamUng() throws Exception {
            long id = dangThucHien(new BigDecimal("50000000"), new BigDecimal("0.7"), LocalDate.now().plusMonths(3),
                    BigDecimal.ZERO);
            postJson("/api/v1/de-tai/" + id + "/huy", "nckh_b", Map.of("lyDo", "Vi phạm tiến độ"))
                    .andExpect(status().isOk());
            assertThat(state(id)).isEqualTo("DA_HUY");
            assertThat(jdbc.queryForObject(
                    "SELECT severity FROM audit_log WHERE de_tai_id = ? AND hanh_dong = 'HUY_DE_TAI'", String.class, id))
                    .isEqualTo("CRITICAL");
        }

        @Test
        @DisplayName("E08: huỷ khi đã tạm ứng → CHO_HOAN_TRA_TAM_UNG, nguồn HUY")
        void huyCoTamUng() throws Exception {
            long id = dangThucHien(new BigDecimal("50000000"), new BigDecimal("0.7"), LocalDate.now().plusMonths(3),
                    new BigDecimal("5000000"));
            postJson("/api/v1/de-tai/" + id + "/huy", "nckh_b", Map.of("lyDo", "x")).andExpect(status().isOk());
            assertThat(state(id)).isEqualTo("CHO_HOAN_TRA_TAM_UNG");
            assertThat(jdbc.queryForObject("SELECT nguon_cho_hoan_tra FROM de_tai WHERE id = ?", String.class, id))
                    .isEqualTo("HUY");
        }

        @Test
        @DisplayName("Huỷ cần lý do; không huỷ được đề tài chưa ký HĐ")
        void huyGuards() throws Exception {
            long id = dangThucHien(new BigDecimal("1000"), new BigDecimal("0.5"), LocalDate.now().plusDays(30),
                    BigDecimal.ZERO);
            postJson("/api/v1/de-tai/" + id + "/huy", "nckh_b", Map.of("lyDo", " ")).andExpect(status().isBadRequest());
            postJson("/api/v1/de-tai/" + topic("DANG_PHAN_BIEN") + "/huy", "nckh_b", Map.of("lyDo", "x"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("NCKH treo thủ công chỉ ở trạng thái chờ GV phản hồi (E02/E05/E06)")
        void treoThuCong() throws Exception {
            long id = topic("CHO_CHINH_SUA_THUYET_MINH");
            postJson("/api/v1/de-tai/" + id + "/treo", "nckh_b", Map.of("lyDo", "Quá hạn")).andExpect(status().isOk());
            assertThat(state(id)).isEqualTo("BI_TREO");

            postJson("/api/v1/de-tai/" + topic("DANG_PHAN_BIEN") + "/treo", "nckh_b", Map.of("lyDo", "x"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("E18: chỉ Admin thu hồi được, kể cả đề tài đã kết thúc")
        void thuHoi() throws Exception {
            long id = topic("HOAN_TAT");
            postJson("/api/v1/de-tai/" + id + "/thu-hoi", "nckh_b", Map.of("lyDo", "Đạo văn"))
                    .andExpect(status().isForbidden());
            postJson("/api/v1/de-tai/" + id + "/thu-hoi", "admin", Map.of("lyDo", "Đạo văn"))
                    .andExpect(status().isOk());
            assertThat(state(id)).isEqualTo("BI_THU_HOI");
            assertThat(auditActions(id)).contains("THU_HOI_VI_PHAM");
        }
    }

    // ── SYS-01: tự treo quá hạn ──────────────────────────────────────────────

    @Nested
    @DisplayName("SYS-01 tự động treo")
    class TuTreo {

        private void vaoTrangThaiLuc(long id, String from, String to, LocalDateTime at) {
            jdbc.update("""
                    INSERT INTO audit_log (de_tai_id, hanh_dong, trang_thai_truoc, trang_thai_sau, thoi_gian, severity)
                    VALUES (?, 'FIXTURE', ?, ?, ?, 'INFO')
                    """, id, from, to, at);
        }

        @Test
        @DisplayName("Mốc = lúc vào trạng thái (audit), không phải updated_at; quá ngưỡng mới treo")
        void tinhTheoMocKichHoat() {
            LocalDateTime now = LocalDateTime.now();
            long quaHan = topic("CHO_BO_SUNG_HO_SO");
            vaoTrangThaiLuc(quaHan, "DANG_XEM_XET_BOI_PNCKH", "CHO_BO_SUNG_HO_SO", now.minusDays(31));
            long chuaQuaHan = topic("CHO_BO_SUNG_HO_SO");
            vaoTrangThaiLuc(chuaQuaHan, "DANG_XEM_XET_BOI_PNCKH", "CHO_BO_SUNG_HO_SO", now.minusDays(29));
            // Bản ghi không đổi trạng thái (trước = sau) không được làm "reset" hay làm mốc
            vaoTrangThaiLuc(chuaQuaHan, "CHO_BO_SUNG_HO_SO", "CHO_BO_SUNG_HO_SO", now.minusDays(60));
            long draftCu = topic("DRAFT");
            jdbc.update("UPDATE de_tai SET created_at = ? WHERE id = ?", now.minusDays(91), draftCu);
            long dangThucHien = topic("DANG_THUC_HIEN");
            vaoTrangThaiLuc(dangThucHien, "DANG_LAP_HOP_DONG", "DANG_THUC_HIEN", now.minusDays(400));

            scheduler.treoQuaHan(now);

            assertThat(state(quaHan)).isEqualTo("BI_TREO");
            assertThat(state(chuaQuaHan)).isEqualTo("CHO_BO_SUNG_HO_SO");
            assertThat(state(draftCu)).isEqualTo("BI_TREO");
            assertThat(state(dangThucHien)).isEqualTo("DANG_THUC_HIEN");
            Map<String, Object> log = jdbc.queryForMap(
                    "SELECT actor_id, severity FROM audit_log WHERE de_tai_id = ? AND hanh_dong = 'AUTO_TREO'", quaHan);
            assertThat(log.get("actor_id")).isNull();
            assertThat(log.get("severity")).isEqualTo("WARNING");
        }
    }

    // ── Tạm ứng (F-GV-10 / F-KT-01) ──────────────────────────────────────────

    @Nested
    @DisplayName("Tạm ứng")
    class TamUng {

        @Test
        @DisplayName("Hạn mức = tỷ lệ HĐ × kinh phí − đã giải ngân; duyệt cộng dồn; chờ duyệt chỉ 1")
        void hanMucTheoHopDong() throws Exception {
            long id = dangThucHien(new BigDecimal("100000000"), new BigDecimal("0.50"),
                    LocalDate.now().plusMonths(6), BigDecimal.ZERO);
            String url = "/api/v1/topics/" + id + "/advances";

            postJson(url, "gv_a", Map.of("amount", 60_000_000, "purpose", "x")).andExpect(status().isBadRequest());
            var created = postJson(url, "gv_a", Map.of("amount", 30_000_000, "purpose", "Mua vật tư"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.dotThu").value(1)).andReturn();
            postJson(url, "gv_a", Map.of("amount", 1_000_000, "purpose", "y")).andExpect(status().isConflict());

            long advId = json(created).get("id").asLong();
            patchJson("/api/v1/advances/" + advId + "/review", "ketoan", Map.of("decision", "APPROVED"))
                    .andExpect(status().isOk());
            assertThat(jdbc.queryForObject("SELECT tong_tam_ung_da_giai_ngan FROM de_tai WHERE id = ?",
                    BigDecimal.class, id)).isEqualByComparingTo("30000000");

            postJson(url, "gv_a", Map.of("amount", 25_000_000, "purpose", "z")).andExpect(status().isBadRequest());
            postJson(url, "gv_a", Map.of("amount", 20_000_000, "purpose", "z"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.dotThu").value(2));
            assertThat(auditActions(id)).containsSubsequence("TAO_TAM_UNG", "DUYET_TAM_UNG", "TAO_TAM_UNG");
        }

        @Test
        @DisplayName("Từ chối cần lý do (TU_CHOI_TAM_UNG / WARNING); đề tài hết thực hiện thì không giải ngân")
        void tuChoiVaKiemLaiTrangThai() throws Exception {
            long id = dangThucHien(new BigDecimal("10000000"), new BigDecimal("0.7"), LocalDate.now().plusMonths(1),
                    BigDecimal.ZERO);
            long advId = json(postJson("/api/v1/topics/" + id + "/advances", "gv_a", Map.of("amount", 1_000_000))
                    .andExpect(status().isCreated()).andReturn()).get("id").asLong();

            patchJson("/api/v1/advances/" + advId + "/review", "ketoan", Map.of("decision", "REJECTED"))
                    .andExpect(status().isBadRequest());

            jdbc.update("UPDATE de_tai SET trang_thai = 'DA_HUY' WHERE id = ?", id);
            patchJson("/api/v1/advances/" + advId + "/review", "ketoan", Map.of("decision", "APPROVED"))
                    .andExpect(status().isConflict());
            patchJson("/api/v1/advances/" + advId + "/review", "ketoan",
                    Map.of("decision", "REJECTED", "feedback", "Đề tài đã huỷ"))
                    .andExpect(status().isOk());
            assertThat(jdbc.queryForObject(
                    "SELECT severity FROM audit_log WHERE de_tai_id = ? AND hanh_dong = 'TU_CHOI_TAM_UNG'", String.class, id))
                    .isEqualTo("WARNING");
        }
    }

    // ── Gia hạn (F-GV-11 / F-NK-12 / F-NK-13) ────────────────────────────────

    @Nested
    @DisplayName("Gia hạn")
    class GiaHan {

        @Test
        @DisplayName("Hạn mới phải sau hạn cũ; duyệt cập nhật CẢ de_tai và hop_dong (BR-13)")
        void duyetCapNhatHaiNoi() throws Exception {
            LocalDate end = LocalDate.now().plusMonths(2);
            long id = dangThucHien(new BigDecimal("1000000"), new BigDecimal("0.5"), end, BigDecimal.ZERO);
            String url = "/api/v1/topics/" + id + "/extensions";

            postJson(url, "gv_a", Map.of("proposedEndDate", end.minusDays(1).toString(), "reason", "x"))
                    .andExpect(status().isBadRequest());
            postJson(url, "gv_a", Map.of("proposedEndDate", end.plusMonths(3).toString()))
                    .andExpect(status().isBadRequest()); // thiếu lý do
            long extId = json(postJson(url, "gv_a",
                    Map.of("proposedEndDate", end.plusMonths(3).toString(), "reason", "Chờ thiết bị"))
                    .andExpect(status().isCreated()).andReturn()).get("id").asLong();

            LocalDate approved = end.plusMonths(2);
            patchJson("/api/v1/extensions/" + extId + "/review", "nckh_b",
                    Map.of("decision", "APPROVED", "approvedEndDate", approved.toString()))
                    .andExpect(status().isOk());

            assertThat(jdbc.queryForObject("SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", LocalDate.class, id))
                    .isEqualTo(approved);
            assertThat(jdbc.queryForObject("SELECT ngay_ket_thuc FROM hop_dong WHERE de_tai_id = ?", LocalDate.class, id))
                    .isEqualTo(approved);
            assertThat(auditActions(id)).containsSubsequence("TAO_GIA_HAN", "DUYET_GIA_HAN");
        }

        @Test
        @DisplayName("Đề tài không còn thực hiện lúc duyệt → 409")
        void kiemLaiTrangThai() throws Exception {
            LocalDate end = LocalDate.now().plusMonths(2);
            long id = dangThucHien(new BigDecimal("1000000"), new BigDecimal("0.5"), end, BigDecimal.ZERO);
            long extId = json(postJson("/api/v1/topics/" + id + "/extensions", "gv_a",
                    Map.of("proposedEndDate", end.plusMonths(1).toString(), "reason", "x"))
                    .andExpect(status().isCreated()).andReturn()).get("id").asLong();
            jdbc.update("UPDATE de_tai SET trang_thai = 'CHO_NGHIEM_THU' WHERE id = ?", id);

            patchJson("/api/v1/extensions/" + extId + "/review", "nckh_b", Map.of("decision", "APPROVED"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("Gia hạn hàng loạt: cộng ngày cho cả đề tài và HĐ; 1 audit GIA_HAN_HANG_LOAT cấp hệ thống")
        void hangLoat() throws Exception {
            LocalDate end = LocalDate.now().plusMonths(1);
            long id = dangThucHien(new BigDecimal("1000000"), new BigDecimal("0.5"), end, BigDecimal.ZERO);
            long thieuHan = topic("DANG_THUC_HIEN"); // dữ liệu thiếu hạn — phải bỏ qua, không NPE
            int before = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE hanh_dong = 'GIA_HAN_HANG_LOAT'", Integer.class);

            postJson("/api/v1/extensions/bulk", "nckh_b", Map.of("additionalDays", 10))
                    .andExpect(status().isBadRequest()); // thiếu lý do
            postJson("/api/v1/extensions/bulk", "nckh_b", Map.of("additionalDays", 10, "reason", "Bão lũ"))
                    .andExpect(status().isOk());

            assertThat(jdbc.queryForObject("SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", LocalDate.class, id))
                    .isEqualTo(end.plusDays(10));
            assertThat(jdbc.queryForObject("SELECT ngay_ket_thuc FROM hop_dong WHERE de_tai_id = ?", LocalDate.class, id))
                    .isEqualTo(end.plusDays(10));
            assertThat(jdbc.queryForObject("SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", LocalDate.class, thieuHan))
                    .isNull();
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE hanh_dong = 'GIA_HAN_HANG_LOAT' AND de_tai_id IS NULL",
                    Integer.class)).isEqualTo(before + 1);
        }
    }

    // ── Điều chỉnh dự toán (GĐ 1.7b) ─────────────────────────────────────────

    @Nested
    @DisplayName("Điều chỉnh dự toán")
    class DieuChinhDuToan {

        private Map<String, Object> body(int version, long oldAmount, long newAmount) {
            return Map.of("basedOnVersion", version, "reason", "Giá vật tư tăng",
                    "items", List.of(Map.of("itemName", "Vật tư", "oldAmount", oldAmount, "newAmount", newAmount)));
        }

        @Test
        @DisplayName("Duyệt → phiên bản mới, tổng = tổng cũ + chênh lệch; version cũ → 409; không đổi gì → 400")
        void duyet() throws Exception {
            long id = dangThucHien(new BigDecimal("100000000"), new BigDecimal("0.5"), LocalDate.now().plusMonths(6),
                    BigDecimal.ZERO);
            String url = "/api/v1/topics/" + id + "/budget-adjustments";

            postJson(url, "gv_a", body(1, 5_000_000, 5_000_000)).andExpect(status().isBadRequest());
            postJson(url, "gv_a", body(0, 5_000_000, 8_000_000)).andExpect(status().isConflict());
            long adjId = json(postJson(url, "gv_a", body(1, 5_000_000, 8_000_000))
                    .andExpect(status().isCreated()).andReturn()).get("id").asLong();
            postJson(url, "gv_a", body(1, 1, 2)).andExpect(status().isConflict()); // đã có PENDING

            patchJson("/api/v1/budget-adjustments/" + adjId + "/review", "nckh_b", Map.of("approved", true))
                    .andExpect(status().isOk());

            Map<String, Object> v2 = jdbc.queryForMap(
                    "SELECT version, total_amount FROM budget_proposals WHERE topic_id = ? ORDER BY version DESC LIMIT 1", id);
            assertThat(v2.get("version")).isEqualTo(2);
            assertThat((BigDecimal) v2.get("total_amount")).isEqualByComparingTo("103000000");
            assertThat(auditActions(id)).containsSubsequence("TAO_DIEU_CHINH_DU_TOAN", "DUYET_DIEU_CHINH_DU_TOAN");
        }

        @Test
        @DisplayName("GV rút yêu cầu đang chờ → WITHDRAWN + audit RUT_DIEU_CHINH_DU_TOAN")
        void rut() throws Exception {
            long id = dangThucHien(new BigDecimal("1000000"), new BigDecimal("0.5"), LocalDate.now().plusMonths(6),
                    BigDecimal.ZERO);
            long adjId = json(postJson("/api/v1/topics/" + id + "/budget-adjustments", "gv_a", body(1, 100, 200))
                    .andExpect(status().isCreated()).andReturn()).get("id").asLong();
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .delete("/api/v1/budget-adjustments/" + adjId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk());
            assertThat(jdbc.queryForObject("SELECT status FROM budget_adjustment_requests WHERE id = ?",
                    String.class, adjId)).isEqualTo("WITHDRAWN");
            assertThat(auditActions(id)).contains("RUT_DIEU_CHINH_DU_TOAN");
        }
    }

    // ── Báo cáo kết quả (F-GV-12 / F-NK-14, T11) ─────────────────────────────

    @Nested
    @DisplayName("Báo cáo kết quả & xác nhận đủ điều kiện nghiệm thu")
    class BaoCaoKetQua {

        private void nopBaoCao(long id) throws Exception {
            mockMvc.perform(multipart("/api/v1/topics/" + id + "/result-reports")
                            .file(new MockMultipartFile("reportFile", "bao-cao.pdf", "application/pdf", PDF))
                            .file(new MockMultipartFile("evidenceFiles", "minh-chung.pdf", "application/pdf", PDF))
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.uploadedFiles.length()").value(2))
                    .andExpect(jsonPath("$.uploadedFiles[0].loai").value("BAO_CAO"));
        }

        private ResultActions xacNhan(long id, Map<String, ?> body) throws Exception {
            return patchJson("/api/v1/topics/" + id + "/confirm-eligible", "nckh_b", body);
        }

        @Test
        @DisplayName("Chưa nộp → 409; nộp → yêu cầu bổ sung → phải nộp lại → xác nhận → CHO_NGHIEM_THU")
        void luongDayDu() throws Exception {
            long id = dangThucHien(new BigDecimal("1000000"), new BigDecimal("0.5"), LocalDate.now().plusMonths(1),
                    BigDecimal.ZERO);

            xacNhan(id, Map.of("action", "CONFIRM_ELIGIBLE")).andExpect(status().isConflict());
            nopBaoCao(id);

            xacNhan(id, Map.of("action", "REQUEST_SUPPLEMENT")).andExpect(status().isBadRequest());
            xacNhan(id, Map.of("action", "REQUEST_SUPPLEMENT", "feedback", "Thiếu minh chứng bài báo"))
                    .andExpect(status().isOk());
            xacNhan(id, Map.of("action", "CONFIRM_ELIGIBLE")).andExpect(status().isConflict());

            nopBaoCao(id);
            xacNhan(id, Map.of("action", "CONFIRM_ELIGIBLE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trangThai").value("CHO_NGHIEM_THU"));

            assertThat(state(id)).isEqualTo("CHO_NGHIEM_THU");
            assertThat(auditActions(id)).containsSubsequence(
                    "NOP_BAO_CAO", "YEU_CAU_BO_SUNG_HO_SO_NT", "NOP_BAO_CAO", "XAC_NHAN_DU_DIEU_KIEN_NT");
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM feedback WHERE de_tai_id = ? AND loai = 'BO_SUNG_HO_SO_NT' AND trang_thai = 'CHO_XU_LY'",
                    Integer.class, id)).isZero();
        }

        @Test
        @DisplayName("Nộp báo cáo: thiếu tệp báo cáo → 400; sai trạng thái → 409; không phải chủ nhiệm → 403")
        void guards() throws Exception {
            long id = topic("DANG_PHAN_BIEN");
            mockMvc.perform(multipart("/api/v1/topics/" + id + "/result-reports")
                            .file(new MockMultipartFile("reportFile", "bao-cao.pdf", "application/pdf", PDF))
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isConflict());
            long dth = dangThucHien(new BigDecimal("1000"), new BigDecimal("0.5"), LocalDate.now().plusDays(9),
                    BigDecimal.ZERO);
            mockMvc.perform(multipart("/api/v1/topics/" + dth + "/result-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(multipart("/api/v1/topics/" + dth + "/result-reports")
                            .file(new MockMultipartFile("reportFile", "bao-cao.pdf", "application/pdf", PDF))
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isForbidden());
        }
    }

    // ── Phản biện lại, sửa & ký hợp đồng, can-actions ────────────────────────

    @Nested
    @DisplayName("Phản biện lại & hợp đồng")
    class PhanBienVaHopDong {

        @Test
        @DisplayName("T08: GV nộp lại TM → DANG_PHAN_BIEN, kết quả PB cũ bị xoá, hạn mới = độ dài vòng cũ")
        void phanBienLaiResetKetQua() throws Exception {
            long id = topic("CHO_CHINH_SUA_THUYET_MINH");
            long tpb = jdbc.queryForObject("""
                    INSERT INTO to_phan_bien (de_tai_id, deadline_nop, ket_qua_tong_hop, created_at)
                    VALUES (?, ?, 'CAN_SUA', ?) RETURNING id
                    """, Long.class, id, LocalDate.now().minusDays(10), LocalDateTime.now().minusDays(20));
            for (String pb : List.of("pb_c", "pb_d")) {
                jdbc.update("""
                        INSERT INTO thanh_vien_to_phan_bien (to_phan_bien_id, nguoi_dung_id, ket_qua, nhan_xet, ngay_nop)
                        VALUES (?, ?, 'CAN_SUA', 'Sửa phần phương pháp', NOW())
                        """, tpb, userId(pb));
            }
            jdbc.update("""
                    INSERT INTO feedback (de_tai_id, loai, noi_dung, deadline_phan_hoi, trang_thai, created_at)
                    VALUES (?, 'KET_QUA_PB', 'Sửa phương pháp', ?, 'CHO_XU_LY', ?)
                    """, id, LocalDateTime.now().plusDays(5), LocalDateTime.now().minusDays(2));

            // Chưa upload thuyết minh mới → 400
            postJson("/api/v1/de-tai/" + id + "/nop-lai-thuyet-minh", "gv_a", Map.of()).andExpect(status().isBadRequest());
            mockMvc.perform(multipart("/api/v1/files/upload")
                            .file(new MockMultipartFile("file", "thuyet-minh-v2.pdf", "application/pdf", PDF))
                            .param("deTaiId", String.valueOf(id)).param("loai", "THUYET_MINH")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isCreated());
            postJson("/api/v1/de-tai/" + id + "/nop-lai-thuyet-minh", "gv_a", Map.of()).andExpect(status().isOk());

            assertThat(state(id)).isEqualTo("DANG_PHAN_BIEN");
            assertThat(jdbc.queryForList("SELECT ket_qua FROM thanh_vien_to_phan_bien WHERE to_phan_bien_id = ?",
                    String.class, tpb)).containsOnly("CHUA_NOP");
            Map<String, Object> team = jdbc.queryForMap(
                    "SELECT ket_qua_tong_hop, deadline_nop FROM to_phan_bien WHERE id = ?", tpb);
            assertThat(team.get("ket_qua_tong_hop")).isEqualTo("CHUA_CO");
            assertThat(((java.sql.Date) team.get("deadline_nop")).toLocalDate()).isEqualTo(LocalDate.now().plusDays(10));
        }

        @Test
        @DisplayName("GV yêu cầu sửa HĐ → NCKH soạn lại → CHO_PHAN_HOI, góp ý được đóng")
        void suaHopDongTheoGopY() throws Exception {
            long id = topic("DANG_LAP_HOP_DONG");
            jdbc.update("""
                    INSERT INTO hop_dong (de_tai_id, kinh_phi, ngay_bat_dau, ngay_ket_thuc, ty_le_tam_ung, trang_thai_hop_dong)
                    VALUES (?, 50000000, ?, ?, 0.5, 'YEU_CAU_SUA')
                    """, id, LocalDate.now(), LocalDate.now().plusMonths(12));
            jdbc.update("INSERT INTO feedback (de_tai_id, loai, noi_dung, trang_thai) VALUES (?, 'HOP_DONG', 'Tăng kinh phí', 'CHO_XU_LY')", id);

            postJson("/api/v1/de-tai/" + id + "/soan-hop-dong", "nckh_b", Map.of(
                    "kinhPhi", 60_000_000, "ngayBatDau", LocalDate.now().toString(),
                    "ngayKetThuc", LocalDate.now().plusMonths(12).toString(), "tyLeTamUng", 0.5))
                    .andExpect(status().isOk());

            Map<String, Object> hd = jdbc.queryForMap("SELECT kinh_phi, trang_thai_hop_dong FROM hop_dong WHERE de_tai_id = ?", id);
            assertThat(hd.get("trang_thai_hop_dong")).isEqualTo("CHO_PHAN_HOI");
            assertThat((BigDecimal) hd.get("kinh_phi")).isEqualByComparingTo("60000000");
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM feedback WHERE de_tai_id = ? AND loai = 'HOP_DONG' AND trang_thai = 'CHO_XU_LY'",
                    Integer.class, id)).isZero();
        }

        @Test
        @DisplayName("T10: ký HĐ → DANG_THUC_HIEN, kinh phí/ngày chép sang đề tài, tạo dự toán gốc v1")
        void kyHopDong() throws Exception {
            long id = topic("DANG_LAP_HOP_DONG");
            LocalDate start = LocalDate.now();
            LocalDate end = LocalDate.now().plusMonths(12);
            jdbc.update("UPDATE de_tai SET gv_da_dong_y_hop_dong = TRUE WHERE id = ?", id);
            jdbc.update("""
                    INSERT INTO hop_dong (de_tai_id, kinh_phi, ngay_bat_dau, ngay_ket_thuc, ty_le_tam_ung, trang_thai_hop_dong)
                    VALUES (?, 80000000, ?, ?, 0.6, 'CHO_KY')
                    """, id, start, end);

            mockMvc.perform(multipart("/api/v1/de-tai/" + id + "/ky-hop-dong")
                            .file(new MockMultipartFile("fileScan", "hop-dong.pdf", "application/pdf", PDF))
                            .param("ngayKy", LocalDate.now().toString())
                            .header(HttpHeaders.AUTHORIZATION, bearer("nckh_b")))
                    .andExpect(status().isOk());

            Map<String, Object> dt = jdbc.queryForMap(
                    "SELECT trang_thai, kinh_phi, ngay_ket_thuc FROM de_tai WHERE id = ?", id);
            assertThat(dt.get("trang_thai")).isEqualTo("DANG_THUC_HIEN");
            assertThat((BigDecimal) dt.get("kinh_phi")).isEqualByComparingTo("80000000");
            assertThat(((java.sql.Date) dt.get("ngay_ket_thuc")).toLocalDate()).isEqualTo(end);
            Map<String, Object> v1 = jdbc.queryForMap(
                    "SELECT version, total_amount FROM budget_proposals WHERE topic_id = ?", id);
            assertThat(v1.get("version")).isEqualTo(1);
            assertThat((BigDecimal) v1.get("total_amount")).isEqualByComparingTo("80000000");
        }

        @Test
        @DisplayName("can-actions dẫn xuất từ FSM: nút đúng theo trạng thái và vai trò")
        void canActions() throws Exception {
            mockMvc.perform(get("/api/v1/de-tai/" + topic("DRAFT") + "/can-actions")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rutDeTai").value(true))
                    .andExpect(jsonPath("$.kyHopDong").value(false));

            mockMvc.perform(get("/api/v1/de-tai/" + topic("CHO_BO_SUNG_HO_SO") + "/can-actions")
                            .header(HttpHeaders.AUTHORIZATION, bearer("nckh_b")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.treoDeTai").value(true))
                    .andExpect(jsonPath("$.huyDeTai").value(false))
                    .andExpect(jsonPath("$.rutDeTai").value(false)); // NCKH không tự gửi yêu cầu rút

            mockMvc.perform(get("/api/v1/de-tai/" + topic("DA_RUT") + "/can-actions")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rutDeTai").value(false));
        }
    }
}
