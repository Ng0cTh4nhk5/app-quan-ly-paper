package com.rgms.modules.detai;

import com.rgms.support.IntegrationTestBase;
import com.rgms.support.TopicFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Hình dạng API mà FE dựa vào (bước 4 Stage 0): chi tiết đề tài đủ field, danh sách chờ duyệt kèm thông tin
 * đề tài, tra cứu người dùng theo vai trò, phản biện đề xuất, kho biểu mẫu.
 */
@DisplayName("Integration — API cho FE (chi tiết, danh sách chờ duyệt, tra cứu)")
class TopicApiIntegrationTest extends IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;
    private TopicFixtures fx;

    @BeforeEach
    void init() {
        fx = new TopicFixtures(jdbc);
    }

    private ResultActions getAs(String url, String user) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private ResultActions postJson(String url, String user, Object body) throws Exception {
        return mockMvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    @DisplayName("Chi tiết: kinh phí, hạn, hợp đồng, dự toán, yêu cầu rút đang chờ, góp ý HĐ")
    void chiTietDayDu() throws Exception {
        long id = fx.dangThucHien(new BigDecimal("120000000"), new BigDecimal("0.6"), LocalDate.now().plusMonths(10),
                new BigDecimal("1000000"));
        jdbc.update("INSERT INTO withdraw_requests (topic_id, reason, status) VALUES (?, 'Lý do rút', 'PENDING')", id);

        getAs("/api/v1/de-tai/" + id, "gv_a")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kinhPhi").value(120000000.0))
                .andExpect(jsonPath("$.tongTamUngDaGiaiNgan").value(1000000.0))
                .andExpect(jsonPath("$.ngayKetThuc").value(LocalDate.now().plusMonths(10).toString()))
                .andExpect(jsonPath("$.thoiGianThucHien").value(11))
                .andExpect(jsonPath("$.hopDong.tyLeTamUng").value(0.6))
                .andExpect(jsonPath("$.hopDong.trangThai").value("DA_KY"))
                .andExpect(jsonPath("$.budgetProposalVersion").value(1))
                .andExpect(jsonPath("$.withdrawRequest.reason").value("Lý do rút"))
                .andExpect(jsonPath("$.giangVien.hoTen").isNotEmpty())
                .andExpect(jsonPath("$.hopDongFeedback").doesNotExist());
    }

    @Test
    @DisplayName("Chi tiết: yêu cầu bổ sung đang mở (nội dung + hạn + người yêu cầu)")
    void chiTietYeuCauBoSung() throws Exception {
        long id = fx.topic("CHO_BO_SUNG_HO_SO");
        LocalDateTime han = LocalDateTime.now().plusDays(7).withNano(0);
        jdbc.update("""
                INSERT INTO feedback (de_tai_id, loai, noi_dung, deadline_phan_hoi, trang_thai, nguoi_tao_id)
                VALUES (?, 'BO_SUNG_HO_SO', 'Bổ sung lý lịch khoa học', ?, 'CHO_XU_LY', ?)
                """, id, han, fx.userId("nckh_b"));

        getAs("/api/v1/de-tai/" + id, "gv_a")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yeuCauBoSung.noiDung").value("Bổ sung lý lịch khoa học"))
                .andExpect(jsonPath("$.yeuCauBoSung.deadlinePhanHoi").isNotEmpty())
                .andExpect(jsonPath("$.yeuCauBoSung.actor").isNotEmpty());
    }

    @Test
    @DisplayName("Nộp bổ sung: ghi chú của GV lưu vào audit NOP_BO_SUNG")
    void nopBoSungCoGhiChu() throws Exception {
        long id = fx.topic("CHO_BO_SUNG_HO_SO");
        jdbc.update("""
                INSERT INTO feedback (de_tai_id, loai, noi_dung, deadline_phan_hoi, trang_thai)
                VALUES (?, 'BO_SUNG_HO_SO', 'Thiếu bảng dự toán', ?, 'CHO_XU_LY')
                """, id, LocalDateTime.now().plusDays(3));

        postJson("/api/v1/de-tai/" + id + "/nop-bo-sung", "gv_a", Map.of("ghiChu", "Đã thêm bảng dự toán"))
                .andExpect(status().isOk());

        assertThat(fx.state(id)).isEqualTo("DANG_XEM_XET_BOI_PNCKH");
        assertThat(jdbc.queryForObject("SELECT meta FROM audit_log WHERE de_tai_id = ? AND hanh_dong = 'NOP_BO_SUNG'",
                String.class, id)).contains("Đã thêm bảng dự toán");
    }

    @Test
    @DisplayName("Danh sách đề tài lọc theo trạng thái + đã nộp báo cáo")
    void locDaNopBaoCao() throws Exception {
        long daNop = fx.dangThucHien(new BigDecimal("1000"), new BigDecimal("0.5"), LocalDate.now().plusDays(30), BigDecimal.ZERO);
        jdbc.update("UPDATE de_tai SET bao_cao_da_nop = TRUE WHERE id = ?", daNop);
        long chuaNop = fx.dangThucHien(new BigDecimal("1000"), new BigDecimal("0.5"), LocalDate.now().plusDays(30), BigDecimal.ZERO);

        getAs("/api/v1/de-tai?trangThai=DANG_THUC_HIEN&baoCaoDaNop=true&size=50", "nckh_b")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) daNop)))
                .andExpect(jsonPath("$.content[*].id", not(hasItem((int) chuaNop))));
    }

    @Test
    @DisplayName("Danh sách chờ duyệt kèm thông tin đề tài: tạm ứng (KT), gia hạn / dự toán / rút (NCKH)")
    void danhSachChoDuyet() throws Exception {
        long id = fx.dangThucHien(new BigDecimal("100000000"), new BigDecimal("0.5"), LocalDate.now().plusMonths(5),
                BigDecimal.ZERO);
        String maSo = jdbc.queryForObject("SELECT ma_so FROM de_tai WHERE id = ?", String.class, id);
        postJson("/api/v1/topics/" + id + "/advances", "gv_a", Map.of("amount", 10_000_000)).andExpect(status().isCreated());
        postJson("/api/v1/topics/" + id + "/extensions", "gv_a",
                Map.of("proposedEndDate", LocalDate.now().plusMonths(8).toString(), "reason", "Chờ mẫu"))
                .andExpect(status().isCreated());
        postJson("/api/v1/topics/" + id + "/budget-adjustments", "gv_a", Map.of("basedOnVersion", 1, "reason", "x",
                "items", java.util.List.of(Map.of("itemName", "A", "oldAmount", 1, "newAmount", 2))))
                .andExpect(status().isCreated());
        postJson("/api/v1/topics/" + id + "/withdraw", "gv_a", Map.of("reason", "Đi học")).andExpect(status().isCreated());

        getAs("/api/v1/advances", "ketoan").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].deTai.maSo").value(maSo))
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].hanMuc.conLai").value(50000000.0));
        getAs("/api/v1/extensions", "nckh_b").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].deTai.maSo").value(maSo));
        getAs("/api/v1/budget-adjustments", "nckh_b").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].deTai.maSo").value(maSo))
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].items[0].itemName").value("A"));
        getAs("/api/v1/withdraw-requests", "nckh_b").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.topicId == " + id + ")].deTai.maSo").value(maSo));

        getAs("/api/v1/advances", "gv_a").andExpect(status().isForbidden());
        getAs("/api/v1/extensions", "ketoan").andExpect(status().isForbidden());
        getAs("/api/v1/budget-adjustments", "gv_a").andExpect(status().isForbidden());
        getAs("/api/v1/advances?status=KHONG_CO", "ketoan").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Tra cứu người dùng theo vai trò: NCKH thấy danh sách PB; GV bị chặn; vai trò khác không hỗ trợ")
    void traCuuNguoiDung() throws Exception {
        getAs("/api/v1/users?role=TO_PHAN_BIEN", "nckh_b")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItems("pb_c", "pb_d")))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        getAs("/api/v1/users?role=TO_PHAN_BIEN", "gv_a").andExpect(status().isForbidden());
        getAs("/api/v1/users?role=ADMIN", "nckh_b").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Phản biện đề xuất: thêm → có trong chi tiết → xoá (chỉ Draft, chỉ chủ nhiệm)")
    void phanBienDeXuat() throws Exception {
        long id = fx.topic("DRAFT");
        long pbId = json(postJson("/api/v1/de-tai/" + id + "/phan-bien-de-xuat", "gv_a",
                Map.of("hoTen", "TS. Trần Văn X", "email", "x@uni.edu.vn", "coQuan", "ĐH Y"))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        getAs("/api/v1/de-tai/" + id, "gv_a").andExpect(jsonPath("$.phanBienDeXuat[0].hoTen").value("TS. Trần Văn X"));

        mockMvc.perform(delete("/api/v1/de-tai/" + id + "/phan-bien-de-xuat/" + pbId)
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/de-tai/" + id + "/phan-bien-de-xuat/" + pbId)
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                .andExpect(status().isNoContent());
        getAs("/api/v1/de-tai/" + id, "gv_a").andExpect(jsonPath("$.phanBienDeXuat").isEmpty());
    }

    @Test
    @DisplayName("Kho biểu mẫu: admin tải lên → GV xem danh sách (bản mới nhất) và tải về được")
    void khoBieuMau() throws Exception {
        String code = "IT_" + System.nanoTime() % 1_000_000;
        byte[] docx = minimalDocx();
        mockMvc.perform(multipart("/api/v1/admin/templates")
                        .file(new MockMultipartFile("file", "mau.docx",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docx))
                        .param("maBieuMau", code).param("tenBieuMau", "Mẫu kiểm thử")
                        .header(HttpHeaders.AUTHORIZATION, bearer("admin")))
                .andExpect(status().is2xxSuccessful());

        var list = json(getAs("/api/v1/templates", "gv_a").andExpect(status().isOk()).andReturn());
        long templateId = -1;
        for (var t : list) {
            if (code.equals(t.get("maBieuMau").asText())) templateId = t.get("id").asLong();
        }
        assertThat(templateId).isPositive();

        var res = getAs("/api/v1/templates/" + templateId + "/download", "gv_a")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString(code + "-v1.docx")))
                .andReturn();
        assertThat(res.getResponse().getContentAsByteArray()).isEqualTo(docx);

        // Biểu mẫu seed dev có tệp mẫu (DevTemplateFiles chép từ classpath:dev-templates) → tải được
        long seeded = jdbc.queryForObject("SELECT id FROM bieu_mau_templates WHERE ma_bieu_mau = 'TM_CS' AND uploaded_by = 'system'",
                Long.class);
        var seededRes = getAs("/api/v1/templates/" + seeded + "/download", "gv_a")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("TM_CS-v1.docx")))
                .andReturn();
        assertThat(seededRes.getResponse().getContentAsByteArray()).startsWith((byte) 0x50, (byte) 0x4B);   // zip/docx

        // Bản ghi trỏ tới tệp không tồn tại → 404 rõ ràng, không 500
        String missingCode = "IT_MISS_" + System.nanoTime() % 1_000_000;
        long missing = jdbc.queryForObject("""
                INSERT INTO bieu_mau_templates (ma_bieu_mau, ten_bieu_mau, file_url, loai_file, version, uploaded_by)
                VALUES (?, 'Thiếu tệp', '/storage/templates/khong-ton-tai.docx', 'docx', 1, 'test') RETURNING id
                """, Long.class, missingCode);
        getAs("/api/v1/templates/" + missing + "/download", "gv_a").andExpect(status().isNotFound());
    }

    /** DOCX tối thiểu (zip có [Content_Types].xml) để qua kiểm tra magic bytes. */
    private static byte[] minimalDocx() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bos)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>".getBytes());
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"/>".getBytes());
            zip.closeEntry();
        }
        return bos.toByteArray();
    }
}
