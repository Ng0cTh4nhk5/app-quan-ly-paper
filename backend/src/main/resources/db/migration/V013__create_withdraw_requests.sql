-- ============================================================
-- V013: Rút đề tài (Sprint N+1 — Module 1D)
-- GV tạo 1 yêu cầu rút, NCKH duyệt/từ chối.
-- UNIQUE per topic vì mỗi đề tài chỉ rút 1 lần.
-- ============================================================

CREATE TABLE withdraw_requests (
    id                   BIGSERIAL PRIMARY KEY,
    topic_id             BIGINT        NOT NULL,
    reason               TEXT,
    status               VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    feedback             TEXT,
    reviewed_by_user_id  BIGINT,
    requested_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at          TIMESTAMP,

    CONSTRAINT fk_wd_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id),
    CONSTRAINT chk_wd_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_withdraw_topic ON withdraw_requests(topic_id);
CREATE INDEX idx_withdraw_status ON withdraw_requests(status);
