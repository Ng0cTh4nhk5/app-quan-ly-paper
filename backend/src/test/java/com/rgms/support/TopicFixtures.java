package com.rgms.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Dựng sẵn đề tài ở một trạng thái bất kỳ bằng JDBC để test thao tác tiếp theo qua API,
 * không phải đi lại toàn bộ luồng trước đó. Chủ nhiệm mặc định: gv_a.
 */
public class TopicFixtures {

    private final JdbcTemplate jdbc;

    public TopicFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long topic(String state) {
        return topic(state, BigDecimal.ZERO);
    }

    public long topic(String state, BigDecimal daTamUng) {
        Long gvId = userId("gv_a");
        Long kyId = jdbc.queryForObject("SELECT id FROM ky_nckh ORDER BY id LIMIT 1", Long.class);
        return jdbc.queryForObject("""
                INSERT INTO de_tai (ma_so, ten_de_tai, trang_thai, chu_nhiem_id, ky_nckh_id, don_vi_id,
                                    tong_tam_ung_da_giai_ngan)
                SELECT ?, 'Đề tài fixture', ?, u.id, ?, u.don_vi_id, ? FROM nguoi_dung u WHERE u.id = ?
                RETURNING id
                """, Long.class, "IT-" + UUID.randomUUID().toString().substring(0, 12), state, kyId, daTamUng, gvId);
    }

    /** Đề tài đang thực hiện đã ký HĐ: kinh phí, tỷ lệ tạm ứng, hạn kết thúc ở cả HĐ và đề tài; dự toán v1. */
    public long dangThucHien(BigDecimal kinhPhi, BigDecimal tyLe, LocalDate ketThuc, BigDecimal daTamUng) {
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

    public Long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM nguoi_dung WHERE username = ?", Long.class, username);
    }

    public String state(long id) {
        return jdbc.queryForObject("SELECT trang_thai FROM de_tai WHERE id = ?", String.class, id);
    }

    public List<String> auditActions(long id) {
        return jdbc.queryForList("SELECT hanh_dong FROM audit_log WHERE de_tai_id = ? ORDER BY id", String.class, id);
    }
}
