-- V019: Bang document_requirement_configs (Quy dinh ho so - F-AD-03)
-- Dynamic configuration of required documents per program and stage

CREATE TABLE document_requirement_configs (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    chuong_trinh_id   BIGINT       NOT NULL,
    bieu_mau_id       BIGINT       NOT NULL,
    giai_doan         VARCHAR(50)  NOT NULL,
    is_required       BOOLEAN      NOT NULL DEFAULT TRUE,
    is_multiple       BOOLEAN      NOT NULL DEFAULT FALSE,
    thu_tu_hien_thi   INT          NOT NULL DEFAULT 0,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_drc_chuong_trinh
        FOREIGN KEY (chuong_trinh_id) REFERENCES research_programs(id) ON DELETE CASCADE,
    CONSTRAINT fk_drc_bieu_mau
        FOREIGN KEY (bieu_mau_id) REFERENCES bieu_mau_templates(id) ON DELETE RESTRICT,
    CONSTRAINT chk_drc_giai_doan
        CHECK (giai_doan IN ('DANG_KY', 'NGHIEM_THU', 'QUYET_TOAN')),
    CONSTRAINT ux_drc_program_template_stage
        UNIQUE (chuong_trinh_id, bieu_mau_id, giai_doan)
);

-- Index for querying by program and stage
CREATE INDEX idx_drc_program_stage ON document_requirement_configs(chuong_trinh_id, giai_doan, thu_tu_hien_thi);

-- Comments
COMMENT ON TABLE document_requirement_configs IS 'Quy dinh ho so yeu cau cho tung chuong trinh va giai doan';
COMMENT ON COLUMN document_requirement_configs.giai_doan IS 'DANG_KY | NGHIEM_THU | QUYET_TOAN';
COMMENT ON COLUMN document_requirement_configs.is_required IS 'TRUE neu bat buoc nop';
COMMENT ON COLUMN document_requirement_configs.is_multiple IS 'TRUE neu cho phep nop nhieu file cung loai';
