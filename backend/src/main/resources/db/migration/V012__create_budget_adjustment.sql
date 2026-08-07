CREATE TABLE budget_proposals (
    id                      BIGSERIAL PRIMARY KEY,
    de_tai_id               BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    based_on_template_id    BIGINT,
    total_proposed          DECIMAL(15,2) NOT NULL,
    total_approved          DECIMAL(15,2),
    status                  VARCHAR(20) NOT NULL,
    version                 INTEGER NOT NULL,
    approved_at             TIMESTAMP,
    created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_budget_proposal_topic_version UNIQUE (de_tai_id, version),
    CONSTRAINT chk_budget_proposal_status
        CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_budget_proposal_amounts
        CHECK (total_proposed >= 0 AND (total_approved IS NULL OR total_approved >= 0)),
    CONSTRAINT chk_budget_proposal_version CHECK (version >= 1)
);

CREATE INDEX idx_budget_proposals_topic_status
    ON budget_proposals(de_tai_id, status, version DESC);

CREATE TABLE budget_proposal_items (
    id                      BIGSERIAL PRIMARY KEY,
    proposal_id             BIGINT NOT NULL REFERENCES budget_proposals(id) ON DELETE RESTRICT,
    template_item_code      VARCHAR(100),
    category                VARCHAR(255) NOT NULL,
    item_name               VARCHAR(500) NOT NULL,
    unit                    VARCHAR(100),
    quantity                DECIMAL(15,4) NOT NULL,
    unit_price              DECIMAL(15,2) NOT NULL,
    proposed_amount         DECIMAL(15,2) NOT NULL,
    approved_amount         DECIMAL(15,2),
    is_custom               BOOLEAN NOT NULL DEFAULT FALSE,
    note                    TEXT,
    created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_budget_proposal_item_amounts
        CHECK (quantity >= 0 AND unit_price >= 0 AND proposed_amount >= 0
            AND (approved_amount IS NULL OR approved_amount >= 0))
);

CREATE INDEX idx_budget_proposal_items_proposal
    ON budget_proposal_items(proposal_id);

CREATE TABLE budget_adjustment_requests (
    id                      BIGSERIAL PRIMARY KEY,
    de_tai_id               BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    base_proposal_id        BIGINT NOT NULL REFERENCES budget_proposals(id) ON DELETE RESTRICT,
    reason                  TEXT NOT NULL,
    status                  VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    requested_by            BIGINT NOT NULL REFERENCES nguoi_dung(id),
    reviewed_by             BIGINT REFERENCES nguoi_dung(id),
    feedback                TEXT,
    requested_at            TIMESTAMP NOT NULL DEFAULT NOW(),
    reviewed_at             TIMESTAMP,
    new_proposal_version    INTEGER,
    version                 INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_budget_adjustment_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE INDEX idx_budget_adjustments_topic
    ON budget_adjustment_requests(de_tai_id, requested_at DESC);

CREATE INDEX idx_budget_adjustments_status
    ON budget_adjustment_requests(status);

CREATE UNIQUE INDEX uq_budget_adjustment_one_pending_per_topic
    ON budget_adjustment_requests(de_tai_id)
    WHERE status = 'PENDING';

CREATE TABLE budget_adjustment_items (
    id                      BIGSERIAL PRIMARY KEY,
    adjustment_id           BIGINT NOT NULL REFERENCES budget_adjustment_requests(id) ON DELETE RESTRICT,
    line_item_id            BIGINT NOT NULL REFERENCES budget_proposal_items(id) ON DELETE RESTRICT,
    old_amount              DECIMAL(15,2) NOT NULL,
    new_amount              DECIMAL(15,2) NOT NULL,
    justification           TEXT,
    CONSTRAINT uq_budget_adjustment_line UNIQUE (adjustment_id, line_item_id),
    CONSTRAINT chk_budget_adjustment_item_amounts CHECK (old_amount >= 0 AND new_amount >= 0)
);

CREATE INDEX idx_budget_adjustment_items_request
    ON budget_adjustment_items(adjustment_id);

CREATE TABLE settlement_requests (
    id                      BIGSERIAL PRIMARY KEY,
    de_tai_id               BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    status                  VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    auto_check_status       VARCHAR(20),
    submitted_at            TIMESTAMP,
    created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_settlement_request_status
        CHECK (status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_settlement_requests_topic_status
    ON settlement_requests(de_tai_id, status);
