package com.rgms.modules.email;

import com.rgms.support.IntegrationTestBase;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * E1: email đúng người nhận, đủ nội dung, chỉ gửi sau khi transaction commit.
 * Email gửi bất đồng bộ → lọc theo tiêu đề riêng của từng test (tránh lẫn email trễ của test khác) và chờ có hạn.
 */
class EmailNotificationIntegrationTest extends IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired TopicNotifier notifier;
    @Autowired TransactionTemplate tx;

    @Test
    @DisplayName("Mở kỳ NCKH → email chỉ tới giảng viên đang hoạt động, có nội dung kỳ")
    void moKyChiGuiGiangVien() throws Exception {
        Long cycleId = jdbc.queryForObject(
                "SELECT id FROM ky_nckh WHERE trang_thai = 'DANG_MO' ORDER BY id LIMIT 1", Long.class);
        String tenKy = jdbc.queryForObject("SELECT ten_ky FROM ky_nckh WHERE id = ?", String.class, cycleId);
        String admin = bearer("admin");
        mockMvc.perform(patch("/api/v1/admin/nckh-cycles/{id}/close", cycleId).header("Authorization", admin))
                .andExpect(status().isOk());
        try {
            mockMvc.perform(patch("/api/v1/admin/nckh-cycles/{id}/open", cycleId).header("Authorization", admin))
                    .andExpect(status().isOk());

            Set<String> expected = Set.copyOf(jdbc.queryForList(
                    "SELECT email FROM nguoi_dung WHERE vai_tro = 'GIANG_VIEN' AND trang_thai = 'HOAT_DONG'"
                            + " AND email IS NOT NULL AND email <> ''", String.class));
            assertThat(expected).isNotEmpty();

            String subjectPart = "Kỳ NCKH " + tenKy;
            awaitSent(subjectPart, expected.size());
            Thread.sleep(300); // không có email thừa đi sau
            List<MimeMessage> sent = sentWithSubject(subjectPart);

            assertThat(sent).hasSize(expected.size());
            assertThat(sent.stream().flatMap(m -> recipientsOf(m).stream()).collect(Collectors.toSet()))
                    .isEqualTo(expected);
            assertThat(bodyOf(sent.get(0))).contains(tenKy).contains("mở nhận đăng ký");
        } finally {
            jdbc.update("UPDATE ky_nckh SET trang_thai = 'DANG_MO' WHERE id = ?", cycleId);
        }
    }

    @Test
    @DisplayName("Transaction rollback → không email nào được gửi")
    void rollbackKhongGui() throws Exception {
        String subject = "QLNCKH - rollback " + UUID.randomUUID();
        tx.executeWithoutResult(st -> {
            notifier.toRole("NCKH", null, subject, "Không được gửi");
            st.setRollbackOnly();
        });
        Thread.sleep(500);
        assertThat(sentWithSubject(subject)).isEmpty();
    }

    @Test
    @DisplayName("Transaction commit → email đi, thân email có lời nhắn, không có khối đề tài khi không gắn đề tài")
    void commitThiGui() throws Exception {
        String subject = "QLNCKH - commit " + UUID.randomUUID();
        tx.executeWithoutResult(st -> notifier.toRole("NCKH", null, subject, "Lời nhắn kiểm thử"));
        List<MimeMessage> sent = awaitSent(subject, 1);
        assertThat(sent).isNotEmpty();
        assertThat(bodyOf(sent.get(0))).contains("Lời nhắn kiểm thử").doesNotContain("Mã đề tài");
    }

    private List<MimeMessage> awaitSent(String subjectPart, int count) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        List<MimeMessage> found = sentWithSubject(subjectPart);
        while (found.size() < count && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
            found = sentWithSubject(subjectPart);
        }
        return found;
    }

    private List<MimeMessage> sentWithSubject(String subjectPart) {
        return mockingDetails(mailSender).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("send") && i.getArguments().length == 1
                        && i.getArgument(0) instanceof MimeMessage)
                .map(i -> (MimeMessage) i.getArgument(0))
                .filter(m -> subjectOf(m).contains(subjectPart))
                .toList();
    }

    private static String subjectOf(MimeMessage m) {
        try {
            return String.valueOf(m.getSubject());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> recipientsOf(MimeMessage m) {
        try {
            return Arrays.stream(m.getRecipients(Message.RecipientType.TO)).map(Object::toString).toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String bodyOf(MimeMessage m) throws Exception {
        Object content = m.getContent();
        return content instanceof String s ? s : String.valueOf(content);
    }
}
