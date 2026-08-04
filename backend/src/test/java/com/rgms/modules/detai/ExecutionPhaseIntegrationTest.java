package com.rgms.modules.detai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.tamung.dto.AdvanceDecision;
import com.rgms.modules.tamung.dto.CreateAdvanceRequest;
import com.rgms.modules.tamung.dto.ReviewAdvanceRequest;
import com.rgms.modules.tamung.service.AdvanceService;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.upload.dir=${java.io.tmpdir}/rgms-execution-phase-it")
@AutoConfigureMockMvc
@Testcontainers
class ExecutionPhaseIntegrationTest {

    private static final long TOPIC_ID = 1001L;
    private static final long SECOND_TOPIC_ID = 1002L;
    private static final long ACCOUNTING_ID = 50L;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rgms_execution_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired AdvanceService advanceService;
    @Autowired FsmService fsmService;
    @MockBean EmailService emailService;

    @BeforeEach
    void resetDatabase() {
        jdbc.update("DELETE FROM audit_log WHERE de_tai_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM feedback WHERE de_tai_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM tai_lieu WHERE de_tai_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM advance_requests WHERE topic_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM extension_requests WHERE topic_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM hop_dong WHERE de_tai_id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);
        jdbc.update("DELETE FROM de_tai WHERE id IN (?, ?)", TOPIC_ID, SECOND_TOPIC_ID);

        jdbc.update("""
                INSERT INTO nguoi_dung
                    (id, username, password_hash, ho_ten, email, vai_tro, don_vi_id)
                VALUES (?, 'accounting_it', '{noop}password', 'Accounting IT',
                        'accounting-it@test.local', 'PHONG_KE_TOAN', 5)
                ON CONFLICT (id) DO UPDATE SET vai_tro = EXCLUDED.vai_tro
                """, ACCOUNTING_ID);
        insertTopic(TOPIC_ID, "IT-EXEC-1001", "DANG_THUC_HIEN");
        insertTopic(SECOND_TOPIC_ID, "IT-EXEC-1002", "DANG_THUC_HIEN");
    }

    @Test
    void migrationV011_createsVersionsDocumentTypesAndRaceConstraints() {
        assertThat(columnExists("de_tai", "version")).isTrue();
        assertThat(columnExists("hop_dong", "version")).isTrue();
        assertThat(columnExists("advance_requests", "version")).isTrue();
        assertThat(columnExists("extension_requests", "version")).isTrue();

        jdbc.update("""
                INSERT INTO tai_lieu (de_tai_id, ten_file, loai_file, file_path, uploaded_by)
                VALUES (?, 'report.pdf', 'BAO_CAO', '/tmp/report.pdf', 1),
                       (?, 'evidence.pdf', 'MINH_CHUNG_NT', '/tmp/evidence.pdf', 1)
                """, TOPIC_ID, TOPIC_ID);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM tai_lieu WHERE de_tai_id = ?", Integer.class, TOPIC_ID)).isEqualTo(2);

        jdbc.update("""
                INSERT INTO advance_requests(topic_id, dot_thu, amount, status)
                VALUES (?, 1, 100, 'CHO_DUYET')
                """, TOPIC_ID);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO advance_requests(topic_id, dot_thu, amount, status)
                VALUES (?, 2, 100, 'CHO_DUYET')
                """, TOPIC_ID)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void advanceEndpoints_createListApproveAndRejectInvalidRequests() throws Exception {
        String createdBody = mockMvc.perform(post("/api/v1/topics/{id}/advances", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":200.00,\"purpose\":\"Materials\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CHO_DUYET"))
                .andExpect(jsonPath("$.dotThu").value(1))
                .andReturn().getResponse().getContentAsString();
        long advanceId = objectMapper.readTree(createdBody).get("id").asLong();

        mockMvc.perform(get("/api/v1/topics/{id}/advances", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(advanceId));

        mockMvc.perform(post("/api/v1/topics/{id}/advances", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ADVANCE_PENDING_EXISTS"));

        mockMvc.perform(patch("/api/v1/advances/{id}/review", advanceId)
                        .with(asUser(ACCOUNTING_ID, "PHONG_KE_TOAN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DA_GIAI_NGAN"));

        assertThat(jdbc.queryForObject(
                "SELECT tong_tam_ung_da_giai_ngan FROM de_tai WHERE id = ?", BigDecimal.class, TOPIC_ID))
                .isEqualByComparingTo("200");
        assertThat(auditCount(TOPIC_ID, "TAO_TAM_UNG")).isEqualTo(1);
        assertThat(auditCount(TOPIC_ID, "DUYET_TAM_UNG")).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/advances/{id}/review", advanceId)
                        .with(asUser(ACCOUNTING_ID, "PHONG_KE_TOAN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ADVANCE_ALREADY_REVIEWED"));

        mockMvc.perform(post("/api/v1/topics/{id}/advances", SECOND_TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":501}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ADVANCE_EXCEEDS_LIMIT"));
    }

    @Test
    void extensionEndpoints_approveUpdatesContractAndTopicAndValidateFeedback() throws Exception {
        String createdBody = mockMvc.perform(post("/api/v1/topics/{id}/extensions", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proposedEndDate\":\"2027-03-31\",\"reason\":\"Equipment delay\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        long extensionId = objectMapper.readTree(createdBody).get("id").asLong();

        mockMvc.perform(get("/api/v1/topics/{id}/extensions", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(extensionId));

        mockMvc.perform(post("/api/v1/topics/{id}/extensions", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proposedEndDate\":\"2027-04-30\",\"reason\":\"Second request\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("EXTENSION_CONFLICT"));

        mockMvc.perform(patch("/api/v1/extensions/{id}/review", extensionId)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/v1/extensions/{id}/review", extensionId)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"newEndDate\":\"2027-02-28\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedEndDate").value("2027-02-28"));

        assertThat(jdbc.queryForObject(
                "SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", String.class, TOPIC_ID)).isEqualTo("2027-02-28");
        assertThat(jdbc.queryForObject(
                "SELECT ngay_ket_thuc FROM hop_dong WHERE de_tai_id = ?", String.class, TOPIC_ID)).isEqualTo("2027-02-28");
        assertThat(auditCount(TOPIC_ID, "DUYET_GIA_HAN")).isEqualTo(1);
    }

    @Test
    void bulkExtensionEndpoint_updatesOnlyRunningTopicsAndAuditsEachTopic() throws Exception {
        jdbc.update("UPDATE de_tai SET trang_thai = 'DRAFT' WHERE id = ?", SECOND_TOPIC_ID);

        mockMvc.perform(post("/api/v1/extensions/bulk")
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"additionalDays\":30,\"reason\":\"Force majeure\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedCount").value(1));

        assertThat(jdbc.queryForObject(
                "SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", String.class, TOPIC_ID)).isEqualTo("2027-01-30");
        assertThat(jdbc.queryForObject(
                "SELECT ngay_ket_thuc FROM de_tai WHERE id = ?", String.class, SECOND_TOPIC_ID)).isEqualTo("2026-12-31");
        assertThat(auditCount(TOPIC_ID, "GIA_HAN_HANG_LOAT")).isEqualTo(1);
        assertThat(auditCount(SECOND_TOPIC_ID, "GIA_HAN_HANG_LOAT")).isZero();
    }

    @Test
    void mutationEndpoints_rejectWrongRoleBeforeRequestValidation() throws Exception {
        mockMvc.perform(post("/api/v1/topics/{id}/advances", TOPIC_ID)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/topics/{id}/extensions", TOPIC_ID)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/topics/{id}/confirm-eligible", TOPIC_ID)
                        .with(asUser(1L, "GIANG_VIEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void resultReportAndEligibilityEndpoints_reuseDocumentsAndTransitionOnlyOnConfirm() throws Exception {
        MockMultipartFile report = new MockMultipartFile(
                "reportFile", "result.pdf", "application/pdf", "report".getBytes());
        MockMultipartFile evidence = new MockMultipartFile(
                "evidenceFiles", "evidence.pdf", "application/pdf", "evidence".getBytes());

        mockMvc.perform(multipart("/api/v1/topics/{id}/result-reports", TOPIC_ID)
                        .file(report).file(evidence)
                        .with(asUser(1L, "GIANG_VIEN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadedFiles.length()").value(2));

        assertThat(topicStatus(TOPIC_ID)).isEqualTo("DANG_THUC_HIEN");
        assertThat(jdbc.queryForList(
                "SELECT loai_file FROM tai_lieu WHERE de_tai_id = ? ORDER BY id", String.class, TOPIC_ID))
                .containsExactly("BAO_CAO", "MINH_CHUNG_NT");

        mockMvc.perform(patch("/api/v1/topics/{id}/confirm-eligible", TOPIC_ID)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM_ELIGIBLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHO_NGHIEM_THU"));

        assertThat(topicStatus(TOPIC_ID)).isEqualTo("CHO_NGHIEM_THU");
        assertThat(auditCount(TOPIC_ID, "NOP_BAO_CAO")).isEqualTo(1);
        assertThat(auditCount(TOPIC_ID, "XAC_NHAN_DU_DIEU_KIEN_NT")).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/topics/{id}/confirm-eligible", SECOND_TOPIC_ID)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM_ELIGIBLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NO_RESULT_REPORT"));

        mockMvc.perform(patch("/api/v1/topics/{id}/confirm-eligible", SECOND_TOPIC_ID)
                        .with(asUser(2L, "NCKH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"REQUEST_SUPPLEMENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void concurrentAdvanceCreate_allowsExactlyOnePendingRequest() throws Exception {
        CustomUserDetails owner = principal(1L, "GIANG_VIEN");
        List<Boolean> outcomes = runConcurrently(() -> {
            advanceService.createAdvance(TOPIC_ID,
                    new CreateAdvanceRequest(new BigDecimal("100"), "Concurrent"), owner);
            return true;
        });

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM advance_requests
                WHERE topic_id = ? AND status = 'CHO_DUYET'
                """, Integer.class, TOPIC_ID)).isEqualTo(1);
    }

    @Test
    void concurrentAdvanceReview_disbursesOnlyOnceWithOptimisticLocking() throws Exception {
        jdbc.update("""
                INSERT INTO advance_requests(topic_id, dot_thu, amount, status)
                VALUES (?, 1, 100, 'CHO_DUYET')
                """, TOPIC_ID);
        Long advanceId = jdbc.queryForObject(
                "SELECT id FROM advance_requests WHERE topic_id = ?", Long.class, TOPIC_ID);
        CustomUserDetails accounting = principal(ACCOUNTING_ID, "PHONG_KE_TOAN");

        List<Boolean> outcomes = runConcurrently(() -> {
            advanceService.reviewAdvance(advanceId,
                    new ReviewAdvanceRequest(AdvanceDecision.APPROVED, null), accounting);
            return true;
        });

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(jdbc.queryForObject(
                "SELECT tong_tam_ung_da_giai_ngan FROM de_tai WHERE id = ?", BigDecimal.class, TOPIC_ID))
                .isEqualByComparingTo("100");
        assertThat(auditCount(TOPIC_ID, "DUYET_TAM_UNG")).isEqualTo(1);
    }

    @Test
    void concurrentFsmTransition_allowsExactlyOneStateChangeAndAudit() throws Exception {
        List<Boolean> outcomes = runConcurrently(() -> {
            fsmService.transition(TOPIC_ID, TopicEvent.XAC_NHAN_DU_DIEU_KIEN_NT, 2L);
            return true;
        });

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(topicStatus(TOPIC_ID)).isEqualTo("CHO_NGHIEM_THU");
        assertThat(auditCount(TOPIC_ID, "XAC_NHAN_DU_DIEU_KIEN_NT")).isEqualTo(1);
    }

    private List<Boolean> runConcurrently(Callable<Boolean> operation) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> task = () -> {
            ready.countDown();
            start.await();
            try {
                return operation.call();
            } catch (Exception ex) {
                return false;
            }
        };
        try {
            Future<Boolean> first = pool.submit(task);
            Future<Boolean> second = pool.submit(task);
            assertThat(ready.await(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(first.get(), second.get());
        } finally {
            pool.shutdownNow();
        }
    }

    private void insertTopic(long id, String code, String status) {
        jdbc.update("""
                INSERT INTO de_tai
                    (id, ma_so, ten_de_tai, trang_thai, chu_nhiem_id, ky_nckh_id,
                     ngay_bat_dau, ngay_ket_thuc, kinh_phi,
                     tong_tam_ung_da_giai_ngan, don_vi_id, version)
                VALUES (?, ?, 'Integration topic', ?, 1, 1,
                        DATE '2026-01-01', DATE '2026-12-31', 1000,
                        0, 1, 0)
                """, id, code, status);
        jdbc.update("""
                INSERT INTO hop_dong
                    (de_tai_id, kinh_phi, ngay_bat_dau, ngay_ket_thuc,
                     ty_le_tam_ung, trang_thai_hop_dong, version)
                VALUES (?, 1000, DATE '2026-01-01', DATE '2026-12-31',
                        0.50, 'DA_KY', 0)
                """, id);
    }

    private boolean columnExists(String table, String column) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                )
                """, Boolean.class, table, column));
    }

    private int auditCount(long topicId, String action) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE de_tai_id = ? AND hanh_dong = ?",
                Integer.class, topicId, action);
    }

    private String topicStatus(long topicId) {
        return jdbc.queryForObject(
                "SELECT trang_thai FROM de_tai WHERE id = ?", String.class, topicId);
    }

    private RequestPostProcessor asUser(long id, String role) {
        return authentication(authenticationFor(id, role));
    }

    private Authentication authenticationFor(long id, String role) {
        CustomUserDetails principal = principal(id, role);
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private static CustomUserDetails principal(long id, String role) {
        return new CustomUserDetails(id, "user" + id, "password", role, true, false);
    }
}
