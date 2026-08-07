ALTER TABLE de_tai
    ADD COLUMN version INTEGER NOT NULL DEFAULT 0;

CREATE TABLE withdraw_requests (
    id              BIGSERIAL PRIMARY KEY,
    de_tai_id       BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    reason           TEXT NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    requested_by     BIGINT NOT NULL REFERENCES nguoi_dung(id),
    reviewed_by      BIGINT REFERENCES nguoi_dung(id),
    feedback         TEXT,
    requested_at     TIMESTAMP NOT NULL DEFAULT NOW(),
    reviewed_at      TIMESTAMP,
    version          INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_withdraw_request_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_withdraw_requests_topic
    ON withdraw_requests(de_tai_id);

CREATE INDEX idx_withdraw_requests_status
    ON withdraw_requests(status);
