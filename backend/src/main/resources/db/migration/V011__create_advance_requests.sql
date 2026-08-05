-- ============================================================
-- V011: Tạm ứng kinh phí (Sprint N+1 — Module 1A)
-- Mỗi đề tài có thể có nhiều đợt tạm ứng.
-- Tại 1 thời điểm chỉ có 1 đề nghị ở trạng thái CHO_DUYET.
-- ============================================================

CREATE TABLE advance_requests (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    topic_id             BIGINT        NOT NULL,
    dot_thu              INT           NOT NULL COMMENT 'Số thứ tự đợt tạm ứng, tự tăng per topic',
    amount               DECIMAL(15,2) NOT NULL,
    purpose              TEXT,
    status               VARCHAR(20)   NOT NULL DEFAULT 'CHO_DUYET',
    feedback             TEXT,
    reviewed_by_user_id  BIGINT,
    reviewed_at          DATETIME,
    created_at           DATETIME      NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_advance_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id),
    CONSTRAINT chk_advance_status CHECK (status IN ('CHO_DUYET', 'DA_GIAI_NGAN', 'BI_TU_CHOI')),
    CONSTRAINT chk_advance_amount CHECK (amount > 0)
);

CREATE INDEX idx_advance_topic_status ON advance_requests(topic_id, status);
