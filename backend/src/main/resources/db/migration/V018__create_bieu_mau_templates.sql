-- V018: Bang bieu_mau_templates (Kho bieu mau - F-AD-02)
-- Supports versioning: upload same code -> keep old file, increment version

CREATE TABLE bieu_mau_templates (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ma_bieu_mau   VARCHAR(50)  NOT NULL,
    ten_bieu_mau  VARCHAR(255) NOT NULL,
    mo_ta         TEXT         NULL,
    file_url      VARCHAR(500) NOT NULL,
    loai_file     VARCHAR(10)  NOT NULL,
    version       INT          NOT NULL DEFAULT 1,
    uploaded_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    uploaded_by   VARCHAR(255) NOT NULL,

    CONSTRAINT chk_bmt_loai_file
        CHECK (loai_file IN ('docx', 'doc', 'xlsx', 'xls', 'pdf'))
);

-- Composite index for finding latest version
CREATE INDEX idx_bmt_ma_version ON bieu_mau_templates(ma_bieu_mau, version DESC);

-- Comments
COMMENT ON TABLE bieu_mau_templates IS 'Kho bieu mau hanh chinh (Thuyet minh, Hop dong, Bao cao, ...)';
COMMENT ON COLUMN bieu_mau_templates.ma_bieu_mau IS 'Ma bieu mau (co the co nhieu version)';
COMMENT ON COLUMN bieu_mau_templates.version IS 'Version tang tu dong khi upload lai cung ma';
COMMENT ON COLUMN bieu_mau_templates.file_url IS 'Duong dan luu file tren storage';
