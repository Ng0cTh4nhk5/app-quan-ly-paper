-- ============================================================
-- V014: Điều chỉnh dự toán (Sprint N+1 — Module 1E)
-- Optimistic Locking qua based_on_proposal_version.
-- APPROVED: tạo BudgetProposal version mới, bump version.
-- ============================================================

CREATE TABLE budget_adjustment_requests (
    id                         BIGSERIAL PRIMARY KEY,
    topic_id                   BIGINT      NOT NULL,
    based_on_proposal_version  INT         NOT NULL,
    reason                     TEXT,
    status                     VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    feedback                   TEXT,
    reviewed_by_user_id        BIGINT,
    created_at                 TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at                TIMESTAMP,

    CONSTRAINT fk_adj_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id),
    CONSTRAINT chk_adj_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE TABLE budget_adjustment_items (
    id             BIGSERIAL PRIMARY KEY,
    adjustment_id  BIGINT         NOT NULL,
    item_name      VARCHAR(255)   NOT NULL,
    old_amount     DECIMAL(15,2)  NOT NULL,
    new_amount     DECIMAL(15,2)  NOT NULL,

    CONSTRAINT fk_adj_item FOREIGN KEY (adjustment_id) REFERENCES budget_adjustment_requests(id) ON DELETE CASCADE,
    CONSTRAINT chk_adj_amounts CHECK (old_amount >= 0 AND new_amount >= 0)
);

CREATE INDEX idx_budget_adj_topic_status ON budget_adjustment_requests(topic_id, status);
CREATE INDEX idx_budget_adj_items ON budget_adjustment_items(adjustment_id);
