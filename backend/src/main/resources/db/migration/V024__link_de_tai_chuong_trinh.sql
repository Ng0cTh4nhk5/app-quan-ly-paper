-- V024: Lien ket de tai voi Chuong trinh NCKH + snapshot quy dinh ho so
-- Spec: gd-0-1-cau-hinh-chuong-trinh.md F-AD-03 BR-01 (kiem tra dong), BR-02 (snapshot)

-- ══════════════════════════════════════════════
-- 1. de_tai.chuong_trinh_id (BR-01)
-- ══════════════════════════════════════════════
-- Nullable: de tai tao truoc V024 chua co chuong trinh -> guard dung quy dinh mac dinh
-- (bat buoc 1 file THUYET_MINH). De tai moi bat buoc chon chuong trinh (TaoDeTaiRequest).
ALTER TABLE de_tai
    ADD COLUMN chuong_trinh_id BIGINT;

ALTER TABLE de_tai
    ADD CONSTRAINT fk_de_tai_chuong_trinh
        FOREIGN KEY (chuong_trinh_id) REFERENCES research_programs(id) ON DELETE RESTRICT;

CREATE INDEX idx_de_tai_chuong_trinh ON de_tai(chuong_trinh_id);

COMMENT ON COLUMN de_tai.chuong_trinh_id IS 'Chuong trinh NCKH (F-AD-01) - quyet dinh quy dinh ho so ap dung (F-AD-03)';

-- ══════════════════════════════════════════════
-- 2. tai_lieu.loai_file chap nhan ma bieu mau (BR-01)
-- ══════════════════════════════════════════════
-- Guard khop tai_lieu.loai_file voi bieu_mau_templates.ma_bieu_mau, nen bo CHECK enum cung
-- cua V004. Gia tri hop le duoc kiem tra o FileUploadService (loai co dinh hoac ma bieu mau ton tai).
ALTER TABLE tai_lieu DROP CONSTRAINT IF EXISTS chk_tai_lieu_loai_file;

COMMENT ON COLUMN tai_lieu.loai_file IS 'THUYET_MINH | BIEU_MAU | KET_QUA_PB | HOP_DONG | <ma_bieu_mau> theo Quy dinh ho so';

-- ══════════════════════════════════════════════
-- 3. de_tai_ho_so_snapshot (BR-02)
-- ══════════════════════════════════════════════
-- Chot cung danh sach ho so yeu cau tai thoi diem de tai nop ho so o mot giai doan.
-- Sau khi da co snapshot, thay doi document_requirement_configs khong anh huong de tai nay.
-- bieu_mau_id nullable + khong FK: snapshot phai song sot khi bieu mau bi xoa/doi;
-- ma_bieu_mau / ten_bieu_mau duoc sao chep lai tai thoi diem chot.
CREATE TABLE de_tai_ho_so_snapshot (
    id                BIGSERIAL    PRIMARY KEY,
    de_tai_id         BIGINT       NOT NULL,
    giai_doan         VARCHAR(50)  NOT NULL,
    bieu_mau_id       BIGINT,
    ma_bieu_mau       VARCHAR(50)  NOT NULL,
    ten_bieu_mau      VARCHAR(255) NOT NULL,
    is_required       BOOLEAN      NOT NULL,
    is_multiple       BOOLEAN      NOT NULL DEFAULT FALSE,
    thu_tu_hien_thi   INT          NOT NULL DEFAULT 0,
    snapshot_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_dths_de_tai
        FOREIGN KEY (de_tai_id) REFERENCES de_tai(id) ON DELETE CASCADE,
    CONSTRAINT chk_dths_giai_doan
        CHECK (giai_doan IN ('DANG_KY', 'NGHIEM_THU', 'QUYET_TOAN')),
    CONSTRAINT ux_dths_de_tai_stage_bieu_mau
        UNIQUE (de_tai_id, giai_doan, ma_bieu_mau)
);

CREATE INDEX idx_dths_de_tai_stage ON de_tai_ho_so_snapshot(de_tai_id, giai_doan);

COMMENT ON TABLE de_tai_ho_so_snapshot IS 'Snapshot quy dinh ho so cua de tai tai thoi diem nop (F-AD-03 BR-02)';
