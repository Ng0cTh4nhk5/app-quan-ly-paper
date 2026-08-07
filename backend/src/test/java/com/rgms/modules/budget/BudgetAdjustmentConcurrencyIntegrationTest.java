package com.rgms.modules.budget;

import com.rgms.exception.BusinessException;
import com.rgms.modules.budget.dto.AdjustmentLineItemRequest;
import com.rgms.modules.budget.dto.CreateAdjustmentRequest;
import com.rgms.modules.budget.entity.BudgetProposal;
import com.rgms.modules.budget.entity.BudgetProposalItem;
import com.rgms.modules.budget.entity.BudgetProposalStatus;
import com.rgms.modules.budget.repo.BudgetAdjustmentRequestRepository;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.budget.service.BudgetAdjustmentService;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BudgetAdjustmentConcurrencyIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rgms_budget_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired BudgetAdjustmentService service;
    @Autowired BudgetProposalRepository budgetProposalRepository;
    @Autowired BudgetAdjustmentRequestRepository adjustmentRepository;
    @Autowired DeTaiRepository deTaiRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    @MockBean EmailService emailService;

    private Long topicId;
    private Long lineItemId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM budget_adjustment_items");
        jdbcTemplate.update("DELETE FROM budget_adjustment_requests");
        jdbcTemplate.update("DELETE FROM budget_proposal_items");
        jdbcTemplate.update("DELETE FROM budget_proposals");
        jdbcTemplate.update("DELETE FROM settlement_requests");
        jdbcTemplate.update("DELETE FROM audit_log");
        jdbcTemplate.update("DELETE FROM de_tai");

        topicId = jdbcTemplate.queryForObject("""
                INSERT INTO de_tai (
                    ma_so, ten_de_tai, trang_thai, chu_nhiem_id, ky_nckh_id,
                    don_vi_id, tong_tam_ung_da_giai_ngan, gv_da_dong_y_hop_dong, version
                ) VALUES (?, ?, 'DANG_THUC_HIEN', 1, 1, 1, 0, FALSE, 0)
                RETURNING id
                """, Long.class, "NCKH-CONCURRENT", "Đề tài kiểm thử đồng thời");

        DeTai topic = deTaiRepository.findById(topicId).orElseThrow();
        BudgetProposal proposal = new BudgetProposal();
        proposal.setDeTai(topic);
        proposal.setTotalProposed(new BigDecimal("20000000.00"));
        proposal.setTotalApproved(new BigDecimal("30000000.00"));
        proposal.setStatus(BudgetProposalStatus.APPROVED);
        proposal.setVersion(1);
        proposal.setApprovedAt(LocalDateTime.now());

        BudgetProposalItem item = new BudgetProposalItem();
        item.setCategory("Vật tư");
        item.setItemName("Vật tư nghiên cứu");
        item.setUnit("gói");
        item.setQuantity(BigDecimal.ONE);
        item.setUnitPrice(new BigDecimal("20000000.00"));
        item.setProposedAmount(new BigDecimal("20000000.00"));
        item.setApprovedAmount(new BigDecimal("20000000.00"));
        proposal.addItem(item);

        budgetProposalRepository.saveAndFlush(proposal);
        lineItemId = proposal.getItems().get(0).getId();
    }

    @Test
    void twoConcurrentRequestsWithSameVersion_oneSucceedsAndOneReturns409() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Callable<String> task = () -> {
            ready.countDown();
            start.await(10, TimeUnit.SECONDS);
            try {
                service.createAdjustment(topicId, request(), 1L);
                return "SUCCESS";
            } catch (BusinessException ex) {
                return ex.getStatus().value() + ":" + ex.getErrorCode();
            }
        };

        Future<String> first = executor.submit(task);
        Future<String> second = executor.submit(task);
        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        List<String> outcomes;
        try {
            outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        assertThat(outcomes).containsExactlyInAnyOrder("SUCCESS", "409:ADJUSTMENT_CONFLICT");
        assertThat(adjustmentRepository.count()).isEqualTo(1);
    }

    private CreateAdjustmentRequest request() {
        AdjustmentLineItemRequest line = new AdjustmentLineItemRequest();
        line.setBudgetLineItemId(lineItemId);
        line.setNewAmount(new BigDecimal("25000000.00"));
        line.setJustification("Giá vật tư tăng");

        CreateAdjustmentRequest request = new CreateAdjustmentRequest();
        request.setReason("Điều chỉnh vật tư");
        request.setBasedOnProposalVersion(1);
        request.setLines(List.of(line));
        return request;
    }
}
