package com.rgms.modules.detai;

import com.fasterxml.jackson.databind.JsonNode;
import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cổng Stage 0: Luồng 1 đi trọn CHỈ bằng API (không dựng trạng thái bằng JDBC),
 * đúng thứ tự người dùng thật bấm trên giao diện, mỗi bước bằng đúng tài khoản vai trò.
 */
@DisplayName("Cổng Stage 0 — Luồng 1 end-to-end qua API")
class Luong1EndToEndIntegrationTest extends IntegrationTestBase {

    private static final byte[] PDF = "%PDF-1.4\n%rgms-e2e\n".getBytes();

    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("Draft → bổ sung hồ sơ → phản biện → sửa TM → phản biện lại → HĐ (GV yêu cầu sửa) → ký → "
            + "tạm ứng / gia hạn / điều chỉnh dự toán → báo cáo → CHO_NGHIEM_THU")
    void luongChinhDayDu() throws Exception {
        long id = taoVaGuiHoSo("E2E — Luồng 1 đầy đủ");

        // GĐ 1.2–1.3: tiếp nhận, yêu cầu bổ sung, GV nộp bổ sung
        action(id, "tiep-nhan", "nckh_b", null).andExpect(status().isOk());
        assertState(id, "DANG_XEM_XET_BOI_PNCKH");
        action(id, "yeu-cau-bo-sung", "nckh_b",
                Map.of("noiDung", "Bổ sung CV chủ nhiệm", "deadlinePhanHoi", LocalDate.now().plusDays(7).toString()))
                .andExpect(status().isOk());
        assertState(id, "CHO_BO_SUNG_HO_SO");
        action(id, "nop-bo-sung", "gv_a", Map.of("ghiChu", "Đã bổ sung CV")).andExpect(status().isOk());
        assertState(id, "DANG_XEM_XET_BOI_PNCKH");

        // GĐ 1.4: lập tổ phản biện, PB nộp, NCKH yêu cầu sửa thuyết minh
        lapToPhanBien(id);
        pbNop(id, "pb_c", "CAN_SUA");
        assertThat(canAction(id, "nckh_b", "xetDuyetPB")).as("còn PB chưa nộp → ẩn nút xét duyệt").isFalse();
        pbNop(id, "pb_d", "CHAP_NHAN");
        assertThat(canAction(id, "nckh_b", "xetDuyetPB")).isTrue();
        action(id, "xet-duyet-pb", "nckh_b", Map.of("quyetDinh", "YEU_CAU_SUA",
                "noiDungYeuCauSua", "Làm rõ phương pháp", "deadlineNopLai", LocalDate.now().plusDays(14).toString()))
                .andExpect(status().isOk());
        assertState(id, "CHO_CHINH_SUA_THUYET_MINH");

        // T08: chưa upload bản sửa → 400; upload rồi nộp lại → phản biện vòng mới (kết quả cũ bị xoá)
        action(id, "nop-lai-thuyet-minh", "gv_a", null).andExpect(status().isBadRequest());
        upload(id, "THUYET_MINH", "thuyet-minh-v2.pdf");
        action(id, "nop-lai-thuyet-minh", "gv_a", null).andExpect(status().isOk());
        assertState(id, "DANG_PHAN_BIEN");
        assertThat(canAction(id, "nckh_b", "xetDuyetPB")).as("vòng mới chưa có kết quả").isFalse();
        action(id, "xet-duyet-pb", "nckh_b", Map.of("quyetDinh", "CHAP_NHAN"))
                .andExpect(status().is4xxClientError()); // chưa đủ kết quả vòng mới
        pbNop(id, "pb_c", "CHAP_NHAN");
        pbNop(id, "pb_d", "CHAP_NHAN");
        action(id, "xet-duyet-pb", "nckh_b", Map.of("quyetDinh", "CHAP_NHAN")).andExpect(status().isOk());
        assertState(id, "DANG_LAP_HOP_DONG");

        // GĐ 1.5: soạn HĐ → GV yêu cầu sửa → NCKH sửa → GV đồng ý → ký
        LocalDate batDau = LocalDate.now();
        LocalDate ketThuc = batDau.plusMonths(12);
        soanHopDong(id, 90_000_000, batDau, ketThuc);
        action(id, "phan-hoi-hop-dong", "gv_a", Map.of("dongY", false, "noiDungGhiChu", "Đề nghị tăng kinh phí"))
                .andExpect(status().isOk());
        soanHopDong(id, 100_000_000, batDau, ketThuc);
        action(id, "phan-hoi-hop-dong", "gv_a", Map.of("dongY", true)).andExpect(status().isOk());
        mockMvc.perform(multipart("/api/v1/de-tai/" + id + "/ky-hop-dong")
                        .file(new MockMultipartFile("fileScan", "hop-dong.pdf", "application/pdf", PDF))
                        .param("ngayKy", LocalDate.now().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer("nckh_b")))
                .andExpect(status().isOk());
        assertState(id, "DANG_THUC_HIEN");

        JsonNode detail = detail(id, "gv_a");
        assertThat(detail.get("kinhPhi").decimalValue()).isEqualByComparingTo("100000000");
        assertThat(detail.get("budgetProposalVersion").asInt()).isEqualTo(1);

        // GĐ 1.7: tạm ứng (hạn mức 70% × 100tr), Kế toán duyệt
        String adv = "/api/v1/topics/" + id + "/advances";
        postJson(adv, "gv_a", Map.of("amount", 80_000_000, "purpose", "Vượt hạn mức")).andExpect(status().isBadRequest());
        long advId = json(postJson(adv, "gv_a", Map.of("amount", 30_000_000, "purpose", "Mua thiết bị"))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        patchJson("/api/v1/advances/" + advId + "/review", "ketoan", Map.of("decision", "APPROVED"))
                .andExpect(status().isOk());

        // Gia hạn
        String ext = "/api/v1/topics/" + id + "/extensions";
        LocalDate hanMoi = ketThuc.plusMonths(2);
        long extId = json(postJson(ext, "gv_a", Map.of("proposedEndDate", hanMoi.toString(), "reason", "Chờ thiết bị"))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        patchJson("/api/v1/extensions/" + extId + "/review", "nckh_b",
                Map.of("decision", "APPROVED", "approvedEndDate", hanMoi.toString())).andExpect(status().isOk());

        // Điều chỉnh dự toán dựa trên phiên bản hiện tại lấy từ chi tiết đề tài
        int version = detail(id, "gv_a").get("budgetProposalVersion").asInt();
        long adjId = json(postJson("/api/v1/topics/" + id + "/budget-adjustments", "gv_a", Map.of(
                "basedOnVersion", version, "reason", "Giá vật tư tăng",
                "items", List.of(Map.of("itemName", "Vật tư", "oldAmount", 10_000_000, "newAmount", 15_000_000))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        patchJson("/api/v1/budget-adjustments/" + adjId + "/review", "nckh_b", Map.of("approved", true))
                .andExpect(status().isOk());

        detail = detail(id, "gv_a");
        assertThat(detail.get("budgetProposalVersion").asInt()).isEqualTo(2);
        assertThat(detail.get("ngayKetThuc").asText()).isEqualTo(hanMoi.toString());
        assertThat(jdbc.queryForObject("SELECT tong_tam_ung_da_giai_ngan FROM de_tai WHERE id = ?",
                java.math.BigDecimal.class, id)).isEqualByComparingTo("30000000");

        // Báo cáo kết quả → NCKH xác nhận đủ điều kiện nghiệm thu
        mockMvc.perform(multipart("/api/v1/topics/" + id + "/result-reports")
                        .file(new MockMultipartFile("reportFile", "bao-cao.pdf", "application/pdf", PDF))
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                .andExpect(status().isCreated());
        patchJson("/api/v1/topics/" + id + "/confirm-eligible", "nckh_b", Map.of("action", "CONFIRM_ELIGIBLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("CHO_NGHIEM_THU"));
        assertState(id, "CHO_NGHIEM_THU");

        // Lịch sử đủ và đúng thứ tự; mọi bản ghi gắn đúng người thao tác
        List<String> audit = jdbc.queryForList(
                "SELECT hanh_dong FROM audit_log WHERE de_tai_id = ? ORDER BY id", String.class, id);
        assertThat(audit).containsSubsequence(
                "TAO_DE_TAI", "GUI_HO_SO", "TIEP_NHAN_HO_SO", "YEU_CAU_BO_SUNG", "NOP_BO_SUNG", "LAP_TO_PHAN_BIEN",
                "YEU_CAU_SUA_THUYET_MINH", "NOP_LAI_THUYET_MINH", "CHAP_THUAN_PHAN_BIEN",
                "SOAN_HOP_DONG", "GV_PHAN_HOI_HOP_DONG", "SOAN_HOP_DONG", "GV_DONG_Y_HOP_DONG", "KY_HOP_DONG", "TAO_TAM_UNG", "DUYET_TAM_UNG", "TAO_GIA_HAN", "DUYET_GIA_HAN",
                "TAO_DIEU_CHINH_DU_TOAN", "DUYET_DIEU_CHINH_DU_TOAN", "NOP_BAO_CAO", "XAC_NHAN_DU_DIEU_KIEN_NT");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE de_tai_id = ? AND actor_id IS NULL", Integer.class, id))
                .isZero();
        // Không còn feedback mở sau khi đi hết luồng
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM feedback WHERE de_tai_id = ? AND trang_thai = 'CHO_XU_LY'", Integer.class, id))
                .isZero();
    }

    @Test
    @DisplayName("Nhánh từ chối: NCKH từ chối hồ sơ (E03) và từ chối sau phản biện (E04) → BI_TU_CHOI, không còn thao tác")
    void nhanhTuChoi() throws Exception {
        long e03 = taoVaGuiHoSo("E2E — từ chối hồ sơ");
        action(e03, "tiep-nhan", "nckh_b", null).andExpect(status().isOk());
        action(e03, "tu-choi-ho-so", "nckh_b", Map.of()).andExpect(status().isBadRequest()); // thiếu lý do
        action(e03, "tu-choi-ho-so", "nckh_b", Map.of("lyDo", "Ngoài phạm vi chương trình")).andExpect(status().isOk());
        assertState(e03, "BI_TU_CHOI");

        long e04 = taoVaGuiHoSo("E2E — từ chối sau phản biện");
        action(e04, "tiep-nhan", "nckh_b", null).andExpect(status().isOk());
        lapToPhanBien(e04);
        pbNop(e04, "pb_c", "TU_CHOI");
        pbNop(e04, "pb_d", "TU_CHOI");
        action(e04, "xet-duyet-pb", "nckh_b", Map.of("quyetDinh", "TU_CHOI", "ghiChu", "Không khả thi"))
                .andExpect(status().isOk());
        assertState(e04, "BI_TU_CHOI");

        for (long id : new long[]{e03, e04}) {
            JsonNode actions = json(mockMvc.perform(get("/api/v1/de-tai/" + id + "/can-actions")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk()).andReturn());
            actions.fields().forEachRemaining(e ->
                    assertThat(e.getValue().asBoolean()).as("action %s trên đề tài đã kết thúc", e.getKey()).isFalse());
            // Đề tài kết thúc: GV không gửi được yêu cầu nào nữa
            postJson("/api/v1/topics/" + id + "/withdraw", "gv_a", Map.of("reason", "x"))
                    .andExpect(status().is4xxClientError());
        }
    }

    // ── Bước dùng chung ──────────────────────────────────────────────────────

    /** GV tạo đề tài, nộp đủ hồ sơ theo checklist, thêm phản biện đề xuất đủ ngưỡng, gửi hồ sơ. */
    private long taoVaGuiHoSo(String ten) throws Exception {
        Long kyId = jdbc.queryForObject("SELECT id FROM ky_nckh WHERE trang_thai = 'DANG_MO'", Long.class);
        Long ctId = jdbc.queryForObject(
                "SELECT id FROM research_programs WHERE status = 'ACTIVE' ORDER BY id LIMIT 1", Long.class);
        long id = json(postJson("/api/v1/de-tai", "gv_a",
                Map.of("tenDeTai", ten, "moTa", "Mô tả", "linhVuc", "CNTT", "kyNckhId", kyId, "chuongTrinhId", ctId))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        assertState(id, "DRAFT");

        action(id, "gui-ho-so", "gv_a", null).andExpect(status().is4xxClientError()); // chưa đủ hồ sơ

        JsonNode checklist = json(mockMvc.perform(get("/api/v1/de-tai/" + id + "/ho-so-checklist")
                .header(HttpHeaders.AUTHORIZATION, bearer("gv_a"))).andExpect(status().isOk()).andReturn());
        for (JsonNode item : checklist.get("taiLieu")) {
            if (item.get("batBuoc").asBoolean()) upload(id, item.get("maBieuMau").asText(), "ho-so.pdf");
        }
        for (int i = 0; i < checklist.get("phanBienDeXuatToiThieu").asInt(); i++) {
            postJson("/api/v1/de-tai/" + id + "/phan-bien-de-xuat", "gv_a",
                    Map.of("hoTen", "PGS. Đề xuất " + i, "email", "pb" + i + "@example.edu.vn", "coQuan", "ĐH X"))
                    .andExpect(status().isCreated());
        }
        assertThat(json(mockMvc.perform(get("/api/v1/de-tai/" + id + "/ho-so-checklist")
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a"))).andReturn())
                .get("daDuDieuKien").asBoolean()).isTrue();

        action(id, "gui-ho-so", "gv_a", null).andExpect(status().isOk());
        assertState(id, "CHO_PNCKH_XEM_XET");
        return id;
    }

    private void lapToPhanBien(long id) throws Exception {
        List<Long> pb = jdbc.queryForList(
                "SELECT id FROM nguoi_dung WHERE username IN ('pb_c', 'pb_d') ORDER BY username", Long.class);
        action(id, "lap-to-phan-bien", "nckh_b",
                Map.of("thanhVienIds", pb, "deadlineNop", LocalDate.now().plusDays(14).toString()))
                .andExpect(status().isOk());
        assertState(id, "DANG_PHAN_BIEN");
    }

    private boolean canAction(long id, String user, String key) throws Exception {
        return json(mockMvc.perform(get("/api/v1/de-tai/" + id + "/can-actions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andReturn()).get(key).asBoolean();
    }

    private void pbNop(long id, String pb, String ketQua) throws Exception {
        action(id, "nop-ket-qua-pb", pb, Map.of("ketQua", ketQua, "nhanXet", "Nhận xét của " + pb))
                .andExpect(status().isOk());
    }

    private void soanHopDong(long id, long kinhPhi, LocalDate batDau, LocalDate ketThuc) throws Exception {
        action(id, "soan-hop-dong", "nckh_b", Map.of("kinhPhi", kinhPhi, "ngayBatDau", batDau.toString(),
                "ngayKetThuc", ketThuc.toString(), "tyLeTamUng", 0.7))
                .andExpect(status().isOk());
    }

    private void upload(long id, String loai, String name) throws Exception {
        mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(new MockMultipartFile("file", name, "application/pdf", PDF))
                        .param("deTaiId", String.valueOf(id))
                        .param("loai", loai)
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                .andExpect(status().is2xxSuccessful());
    }

    private ResultActions action(long id, String path, String user, Map<String, ?> body) throws Exception {
        var req = post("/api/v1/de-tai/" + id + "/" + path).header(HttpHeaders.AUTHORIZATION, bearer(user));
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(new HashMap<>(body)));
        }
        return mockMvc.perform(req);
    }

    private ResultActions postJson(String url, String user, Object body) throws Exception {
        return mockMvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions patchJson(String url, String user, Object body) throws Exception {
        return mockMvc.perform(patch(url).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode detail(long id, String user) throws Exception {
        return json(mockMvc.perform(get("/api/v1/de-tai/" + id).header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andReturn());
    }

    private void assertState(long id, String expected) {
        assertThat(jdbc.queryForObject("SELECT trang_thai FROM de_tai WHERE id = ?", String.class, id))
                .isEqualTo(expected);
    }
}
