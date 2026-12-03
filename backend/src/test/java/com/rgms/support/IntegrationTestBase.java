package com.rgms.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Nền cho test tích hợp: PostgreSQL thật (Testcontainers, 1 container dùng chung cho cả JVM),
 * Flyway chạy đủ db/migration + db/dev (profile devdata → có tài khoản test, mật khẩu {@link #PASSWORD}).
 *
 * Test đi qua HTTP thật (MockMvc + JWT thật) — không mock service, không @WithMockUser —
 * để bắt được lỗi lệch giữa controller, service, FSM và DB.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("devdata")
public abstract class IntegrationTestBase {

    public static final String PASSWORD = "Rgms@2026";

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rgms_test")
            .withUsername("test")
            .withPassword("test");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.upload.dir", () -> System.getProperty("java.io.tmpdir") + "/rgms-it-uploads");
        // Test gọi login nhiều lần liên tục — không để rate limit làm test chập chờn.
        registry.add("app.security.login-rate-limit-per-minute", () -> "100000");
    }

    private static final Map<String, String> TOKENS = new ConcurrentHashMap<>();

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    /**
     * Không gửi mail thật trong test (không cần SMTP ở localhost:1025). Mock reset sau mỗi test;
     * test cần kiểm email thì verify {@code mailSender.send(...)} (gửi bất đồng bộ → dùng timeout).
     */
    @MockitoBean
    protected JavaMailSender mailSender;

    @BeforeEach
    void stubMailSender() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
    }

    /** JWT thật của tài khoản seed (cache theo username). */
    protected String tokenOf(String username) {
        return TOKENS.computeIfAbsent(username, u -> {
            try {
                MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("username", u, "password", PASSWORD))))
                        .andReturn();
                if (res.getResponse().getStatus() != 200) {
                    throw new IllegalStateException("Login " + u + " → " + res.getResponse().getStatus()
                            + " " + res.getResponse().getContentAsString());
                }
                return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    protected String bearer(String username) {
        return "Bearer " + tokenOf(username);
    }

    protected JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
