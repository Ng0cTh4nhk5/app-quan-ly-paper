package com.rgms.modules.detai.dto;

import com.rgms.modules.detai.entity.DeTai;

/** Thông tin rút gọn của đề tài, kèm theo các danh sách chờ duyệt (tạm ứng, gia hạn, dự toán, rút). */
public record TopicSummary(Long id, String maSo, String tenDeTai, String trangThai, String chuNhiem) {

    public static TopicSummary of(DeTai d) {
        if (d == null) return null;
        return new TopicSummary(d.getId(), d.getMaSo(), d.getTenDeTai(),
                d.getStatus() == null ? null : d.getStatus().name(),
                d.getChuNhiem() == null ? null : d.getChuNhiem().getHoTen());
    }
}
