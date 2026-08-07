-- V016: Bang budget_proposals luu snapshot du toan theo version (Optimistic Locking - ADR-004)
CREATE TABLE budget_proposals (
    id                    BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    topic_id              BIGINT       NOT NULL,
    version               INT          NOT NULL,
    total_amount          DECIMAL(15,2) NOT NULL,
    adjustment_request_id BIGINT       NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ux_budget_proposal_topic_version UNIQUE (topic_id, version),
    CONSTRAINT fk_bp_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id) ON DELETE CASCADE
);

-- Index de query nhanh version moi nhat
CREATE INDEX idx_bp_topic_version ON budget_proposals(topic_id, version DESC);
