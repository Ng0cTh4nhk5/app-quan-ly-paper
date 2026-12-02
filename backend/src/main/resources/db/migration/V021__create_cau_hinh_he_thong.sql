-- V021: Bang cau_hinh_he_thong (System config per-cycle - F-AD-10)
-- Configuration parameters stored per KyNCKH for flexibility

CREATE TABLE cau_hinh_he_thong (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cycle_id   BIGINT       NOT NULL,
    config_key VARCHAR(100) NOT NULL,
    value_str  VARCHAR(500) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_cht_cycle
        FOREIGN KEY (cycle_id) REFERENCES ky_nckh(id) ON DELETE CASCADE,
    CONSTRAINT ux_cht_cycle_key
        UNIQUE (cycle_id, config_key)
);

-- Index for fast lookup by cycle
CREATE INDEX idx_cht_cycle ON cau_hinh_he_thong(cycle_id);

-- Comments
COMMENT ON TABLE cau_hinh_he_thong IS 'Tham so he thong luu theo tung Ky NCKH (per-cycle)';
COMMENT ON COLUMN cau_hinh_he_thong.config_key IS 'Khoa cau hinh (vi du: deadline_treo_draft_ngay, phan_bien_de_xuat_toi_thieu)';
COMMENT ON COLUMN cau_hinh_he_thong.value_str IS 'Gia tri dang chuoi (parse thanh int/decimal khi su dung)';
COMMENT ON COLUMN cau_hinh_he_thong.updated_by IS 'Email nguoi cap nhat cuoi cung';
