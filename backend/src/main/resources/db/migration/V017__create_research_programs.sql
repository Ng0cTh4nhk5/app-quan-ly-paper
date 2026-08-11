-- V017: Bang research_programs (Chuong trinh NCKH - F-AD-01)
-- Support multiple research program types with soft delete pattern

CREATE TABLE research_programs (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ma_chuong_trinh   VARCHAR(50)  NOT NULL UNIQUE,
    ten_chuong_trinh  VARCHAR(255) NOT NULL,
    cap_quan_ly       VARCHAR(50)  NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_rp_cap_quan_ly
        CHECK (cap_quan_ly IN ('CO_SO', 'CAP_BO', 'QUOC_GIA')),
    CONSTRAINT chk_rp_status
        CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- Index for filtering by status
CREATE INDEX idx_rp_status ON research_programs(status);

-- Comments for documentation
COMMENT ON TABLE research_programs IS 'Danh muc chuong trinh NCKH (cap Co so, cap Bo, Quoc gia)';
COMMENT ON COLUMN research_programs.ma_chuong_trinh IS 'Ma dinh danh unique (vi du: NCKH_CS, NCKH_SV)';
COMMENT ON COLUMN research_programs.cap_quan_ly IS 'Cap quan ly: CO_SO | CAP_BO | QUOC_GIA';
COMMENT ON COLUMN research_programs.status IS 'ACTIVE khi dang su dung, INACTIVE khi da co de tai (soft delete)';
