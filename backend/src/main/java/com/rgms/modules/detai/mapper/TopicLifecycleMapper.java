package com.rgms.modules.detai.mapper;

import com.rgms.modules.detai.dto.TopicLifecycleResponse;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import org.springframework.stereotype.Component;

@Component
public class TopicLifecycleMapper {

    public TopicLifecycleResponse toResponse(DeTai topic, HopDong contract) {
        return new TopicLifecycleResponse(
                topic.getId(),
                topic.getMaSo(),
                topic.getTenDeTai(),
                topic.getStatus() == null ? null : topic.getStatus().name(),
                topic.getChuNhiem() == null ? null : topic.getChuNhiem().getId(),
                topic.getChuNhiem() == null ? null : topic.getChuNhiem().getHoTen(),
                topic.getKyNckh() == null ? null : topic.getKyNckh().getId(),
                topic.getKyNckh() == null ? null : topic.getKyNckh().getTenKy(),
                topic.getLinhVuc(),
                topic.getNgayBatDau(),
                topic.getNgayKetThuc(),
                topic.getKinhPhi(),
                topic.getTongTamUngDaGiaiNgan(),
                contract == null ? null : contract.getId(),
                topic.getCreatedAt());
    }
}
