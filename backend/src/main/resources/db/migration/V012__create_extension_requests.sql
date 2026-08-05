-- ============================================================
-- V012: Gia hạn thực hiện (Sprint N+1 — Module 1B)
-- GV tạo yêu cầu, NCKH duyệt. Tại 1 thời điểm chỉ có 1 PENDING.
-- APPROVED: cập nhật ngay_ket_thuc trong hop_dong.
-- ============================================================

CREATE TABLE extension_requests (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    topic_id             BIGINT        NOT NULL,
    proposed_end_date    DATE          NOT NULL COMMENT 'Ngày kết thúc GV đề xuất',
    approved_end_date    DATE                   COMMENT 'Ngày NCKH chấp thuận (có thể khác đề xuất)',
    previous_end_date    DATE                   COMMENT 'Ngày kết thúc trước khi gia hạn (snapshot)',
    reason               TEXT,
    feedback             TEXT,
    status               VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    requested_at         DATETIME      NOT NULL DEFAULT NOW(),
    reviewed_at          DATETIME,
    reviewed_by_user_id  BIGINT,

    CONSTRAINT fk_ext_topic FOREIGN KEY (topic_id) REFERENCES de_tai(id),
    CONSTRAINT chk_ext_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_extension_topic_status ON extension_requests(topic_id, status);
