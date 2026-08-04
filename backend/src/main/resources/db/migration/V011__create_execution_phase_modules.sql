ALTER TABLE de_tai
    ADD COLUMN version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE hop_dong
    ADD COLUMN version INTEGER NOT NULL DEFAULT 0;

CREATE TABLE advance_requests (
    id                  BIGSERIAL PRIMARY KEY,
    topic_id            BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    dot_thu             INTEGER NOT NULL,
    amount              DECIMAL(19, 2) NOT NULL,
    purpose             TEXT,
    status              VARCHAR(20) NOT NULL DEFAULT 'CHO_DUYET',
    feedback            TEXT,
    reviewed_by_user_id BIGINT REFERENCES nguoi_dung(id),
    reviewed_at         TIMESTAMP,
    created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    version             INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT chk_advance_amount CHECK (amount > 0),
    CONSTRAINT chk_advance_status CHECK (status IN ('CHO_DUYET', 'DA_GIAI_NGAN', 'BI_TU_CHOI')),
    CONSTRAINT uq_advance_topic_dot UNIQUE (topic_id, dot_thu)
);

CREATE INDEX idx_advance_topic_created
    ON advance_requests(topic_id, created_at DESC);

CREATE UNIQUE INDEX uq_advance_one_pending_per_topic
    ON advance_requests(topic_id)
    WHERE status = 'CHO_DUYET';

CREATE TABLE extension_requests (
    id                  BIGSERIAL PRIMARY KEY,
    topic_id            BIGINT NOT NULL REFERENCES de_tai(id) ON DELETE RESTRICT,
    proposed_end_date   DATE NOT NULL,
    approved_end_date   DATE,
    previous_end_date   DATE NOT NULL,
    reason              TEXT NOT NULL,
    feedback            TEXT,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    requested_by_user_id BIGINT NOT NULL REFERENCES nguoi_dung(id),
    reviewed_by_user_id BIGINT REFERENCES nguoi_dung(id),
    requested_at        TIMESTAMP NOT NULL DEFAULT NOW(),
    reviewed_at         TIMESTAMP,
    version             INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT chk_extension_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_extension_proposed_date CHECK (proposed_end_date > previous_end_date)
);

CREATE INDEX idx_extension_topic_requested
    ON extension_requests(topic_id, requested_at DESC);

CREATE UNIQUE INDEX uq_extension_one_pending_per_topic
    ON extension_requests(topic_id)
    WHERE status = 'PENDING';

ALTER TABLE tai_lieu DROP CONSTRAINT chk_tai_lieu_loai_file;
ALTER TABLE tai_lieu
    ADD CONSTRAINT chk_tai_lieu_loai_file CHECK (loai_file IN (
        'THUYET_MINH',
        'BIEU_MAU',
        'KET_QUA_PB',
        'HOP_DONG',
        'BAO_CAO',
        'MINH_CHUNG_NT'
    ));

ALTER TABLE feedback DROP CONSTRAINT chk_feedback_loai;
ALTER TABLE feedback
    ADD CONSTRAINT chk_feedback_loai CHECK (loai IN (
        'BO_SUNG_HO_SO',
        'HOP_DONG',
        'KET_QUA_PB',
        'HO_SO_NGHIEM_THU'
    ));
