package com.rgms.modules.auditlog;

import com.fasterxml.jackson.databind.JsonNode;
import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Thao tác quản trị ghi AuditLog cấp hệ thống (de_tai_id NULL, actor = người thao tác) — spec GĐ 0.1/0.2. */
class AdminAuditIntegrationTest extends IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("Đổi cấu hình → CAP_NHAT_CAU_HINH (WARNING) ghi giá trị cũ và mới, actor = admin")
    void capNhatCauHinh() throws Exception {
        Long cycleId = jdbc.queryForObject(
                "SELECT id FROM ky_nckh WHERE trang_thai = 'DANG_MO' ORDER BY id LIMIT 1", Long.class);
        String admin = bearer("admin");
        JsonNode before = json(mockMvc.perform(put("/api/v1/admin/nckh-cycles/{id}/system-config", cycleId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("han_chinh_sua_sau_nghiem_thu_ngay", 30))))
                .andExpect(status().isOk()).andReturn());
        assertThat(before.isObject()).isTrue();
        long startId = maxAuditId();

        mockMvc.perform(put("/api/v1/admin/nckh-cycles/{id}/system-config", cycleId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("han_chinh_sua_sau_nghiem_thu_ngay", 31))))
                .andExpect(status().isOk());

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT a.hanh_dong, a.severity, a.de_tai_id, u.username, a.meta::text AS meta FROM audit_log a"
                        + " LEFT JOIN nguoi_dung u ON u.id = a.actor_id WHERE a.id > ? ORDER BY a.id DESC LIMIT 1",
                startId);
        assertThat(row.get("hanh_dong")).isEqualTo("CAP_NHAT_CAU_HINH");
        assertThat(row.get("severity")).isEqualTo("WARNING");
        assertThat(row.get("de_tai_id")).isNull();
        assertThat(row.get("username")).isEqualTo("admin");
        JsonNode meta = objectMapper.readTree((String) row.get("meta"));
        assertThat(meta.get("configKey").asText()).isEqualTo("han_chinh_sua_sau_nghiem_thu_ngay");
        assertThat(meta.get("giaTriCu").asText()).isEqualTo("30");
        assertThat(meta.get("giaTriMoi").asText()).isEqualTo("31");

        // Ghi lại cùng giá trị → không sinh audit thừa
        long afterChange = maxAuditId();
        mockMvc.perform(put("/api/v1/admin/nckh-cycles/{id}/system-config", cycleId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("han_chinh_sua_sau_nghiem_thu_ngay", 31))))
                .andExpect(status().isOk());
        assertThat(maxAuditId()).isEqualTo(afterChange);

        jdbc.update("UPDATE cau_hinh_he_thong SET value_str = '30' WHERE cycle_id = ? AND config_key = ?",
                cycleId, "han_chinh_sua_sau_nghiem_thu_ngay");
    }

    @Test
    @DisplayName("Đóng/mở kỳ → DONG_KY_NCKH (WARNING) và MO_KY_NCKH (INFO)")
    void dongMoKy() throws Exception {
        Long cycleId = jdbc.queryForObject(
                "SELECT id FROM ky_nckh WHERE trang_thai = 'DANG_MO' ORDER BY id LIMIT 1", Long.class);
        String admin = bearer("admin");
        long startId = maxAuditId();
        try {
            mockMvc.perform(patch("/api/v1/admin/nckh-cycles/{id}/close", cycleId).header("Authorization", admin))
                    .andExpect(status().isOk());
            mockMvc.perform(patch("/api/v1/admin/nckh-cycles/{id}/open", cycleId).header("Authorization", admin))
                    .andExpect(status().isOk());
        } finally {
            jdbc.update("UPDATE ky_nckh SET trang_thai = 'DANG_MO' WHERE id = ?", cycleId);
        }
        var rows = jdbc.queryForList(
                "SELECT hanh_dong, severity FROM audit_log WHERE id > ? AND de_tai_id IS NULL ORDER BY id", startId);
        assertThat(rows).extracting(r -> r.get("hanh_dong") + "/" + r.get("severity"))
                .containsExactly("DONG_KY_NCKH/WARNING", "MO_KY_NCKH/INFO");
    }

    private long maxAuditId() {
        Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM audit_log", Long.class);
        return id == null ? 0 : id;
    }
}
