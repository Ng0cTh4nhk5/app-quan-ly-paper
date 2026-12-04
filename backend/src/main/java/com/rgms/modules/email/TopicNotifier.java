package com.rgms.modules.email;

import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gửi email thông báo theo template {@code email/generic.html} — về một đề tài,
 * hoặc thông báo chung khi {@code topic} là {@code null} (vd mở kỳ NCKH).
 *
 * <ul>
 *   <li>Biến template đúng tên ({@code recipientName, title, message, maSo, tenDeTai}).</li>
 *   <li>Chỉ gửi SAU KHI transaction commit — thao tác bị rollback thì không có email nào đi.</li>
 *   <li>Người nhận theo vai trò lấy từ bảng người dùng (tài khoản đang hoạt động), không hard-code địa chỉ.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TopicNotifier {

    private static final String TEMPLATE = "generic";

    private final EmailService emailService;
    private final NguoiDungRepository nguoiDungRepository;

    public void toOwner(DeTai topic, String subject, String message) {
        if (topic.getChuNhiem() != null) {
            toUser(topic.getChuNhiem(), topic, subject, message);
        }
    }

    public void toRole(String role, DeTai topic, String subject, String message) {
        nguoiDungRepository.findByVaiTroAndTrangThai(role, "HOAT_DONG")
                .forEach(u -> toUser(u, topic, subject, message));
    }

    public void toUser(NguoiDung recipient, DeTai topic, String subject, String message) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("recipientName", recipient.getHoTen());
        vars.put("title", subject);
        vars.put("message", message);
        vars.put("maSo", topic == null ? null : topic.getMaSo());
        vars.put("tenDeTai", topic == null ? null : topic.getTenDeTai());
        String email = recipient.getEmail();
        afterCommit(() -> emailService.guiEmail(email, subject, TEMPLATE, vars));
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
