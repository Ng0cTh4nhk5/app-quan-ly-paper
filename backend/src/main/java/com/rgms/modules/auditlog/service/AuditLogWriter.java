package com.rgms.modules.auditlog.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.AuditLogRepository;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ghi AuditLog dùng chung (BR-15) — thay cho 5 bản copy `writeAuditLog` cũ.
 *
 * <ul>
 *   <li>meta luôn là JSON hợp lệ (serialize bằng ObjectMapper, không ghép chuỗi từ input người dùng).</li>
 *   <li>actorId = null → thao tác của hệ thống (scheduler).</li>
 *   <li>topic = null → thao tác cấp hệ thống (cấu hình, người dùng…), cho phép từ V025.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AuditLogWriter {

    public static final String INFO = "INFO";
    public static final String WARNING = "WARNING";
    public static final String CRITICAL = "CRITICAL";

    private final AuditLogRepository auditLogRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final ObjectMapper objectMapper;

    public AuditLog write(DeTai topic, Long actorId, String action, String severity,
                          String stateBefore, String stateAfter, Map<String, ?> meta) {
        AuditLog log = AuditLog.builder()
                .deTai(topic)
                .actor(actorId == null ? null : nguoiDungRepository.getReferenceById(actorId))
                .hanhDong(action)
                .severity(severity == null ? INFO : severity)
                .trangThaiTruoc(stateBefore)
                .trangThaiSau(stateAfter)
                .meta(toJson(meta))
                .build();
        return auditLogRepository.save(log);
    }

    /** Thao tác không đổi trạng thái đề tài (vd TAO_TAM_UNG): trạng thái trước = sau = hiện tại. */
    public AuditLog writeNoTransition(DeTai topic, Long actorId, String action, String severity,
                                      Map<String, ?> meta) {
        String state = topic == null ? null : topic.getStatus().name();
        return write(topic, actorId, action, severity, state, state, meta);
    }

    /**
     * Thao tác cấp hệ thống (cấu hình, kỳ NCKH, biểu mẫu…): không gắn đề tài, actor = người đang đăng nhập.
     */
    public AuditLog writeSystem(String action, String severity, Map<String, ?> meta) {
        return write(null, CurrentUser.idOrNull(), action, severity, null, null, meta);
    }

    /** Tiện ích tạo meta có thứ tự, bỏ qua giá trị null. */
    public static Map<String, Object> meta(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
            }
        }
        return m;
    }

    private String toJson(Map<String, ?> meta) {
        if (meta == null || meta.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(meta);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không serialize được audit meta", e);
        }
    }
}
