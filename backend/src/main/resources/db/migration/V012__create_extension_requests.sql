-- ============================================================
-- V012: Gia hạn thực hiện (Sprint N+1 — Module 1B)
-- GV tạo yêu cầu, NCKH duyệt. Tại 1 thời điểm chỉ có 1 PENDING.
-- APPROVED: cập nhật ngay_ket_thuc trong hop_dong.
-- ============================================================

CREATE TABLE extension_requests (
    id                   BIGSERIAL PRIMARY KEY,
    topic_id             BIGINT        NOT NULL,
    proposed_end_date    DATE          NOT NULL,
    approved_end_date    DATE                  ,
    previous_end_date    DATE                  ,
    reason               TEXT,
    feedback             TEXT,
    status               VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    requested_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at          TIMESTAMP,
    reviewed_by_user_id  BIGINT,

    CONSTRAINT fk_ext_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id),
    CONSTRAINT chk_ext_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_extension_topic_status ON extension_requests(topic_id, status);
