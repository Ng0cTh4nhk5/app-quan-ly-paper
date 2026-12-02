-- V023: Dong bo vai tro nguoi dung voi glossary va khoi phuc FK de_tai -> ky_nckh
--
-- 1. Glossary (docs/traceability/glossary.md) dinh nghia 7 vai tro:
--    GIANG_VIEN, NCKH, TO_PHAN_BIEN, HOI_DONG, KE_TOAN, ADMIN, LANH_DAO.
--    V007 dang cho phep 'PHONG_KE_TOAN' va 'HOI_DONG_NGHIEM_THU' trong khi code dung 'KE_TOAN'.
-- 2. V020 DROP TABLE ky_nckh CASCADE da xoa luon FK de_tai.ky_nckh_id -> ky_nckh(id).
-- 3. V022 seed bang id tuong minh nhung khong day sequence -> lan INSERT dau tien
--    (vd admin tao chuong trinh NCKH) bi trung khoa chinh.

-- ── 1. Vai tro ────────────────────────────────────────────────────────────
ALTER TABLE nguoi_dung DROP CONSTRAINT chk_nguoi_dung_vai_tro;

UPDATE nguoi_dung SET vai_tro = 'KE_TOAN'  WHERE vai_tro = 'PHONG_KE_TOAN';
UPDATE nguoi_dung SET vai_tro = 'HOI_DONG' WHERE vai_tro = 'HOI_DONG_NGHIEM_THU';

ALTER TABLE nguoi_dung
    ADD CONSTRAINT chk_nguoi_dung_vai_tro
        CHECK (vai_tro IN (
            'GIANG_VIEN',
            'NCKH',
            'TO_PHAN_BIEN',
            'HOI_DONG',
            'KE_TOAN',
            'ADMIN',
            'LANH_DAO'
        ));

-- Tai khoan test cho Ke toan va Lanh dao (cung mau voi tai khoan admin o V007)
INSERT INTO nguoi_dung (username, password_hash, ho_ten, email, vai_tro, don_vi_id)
VALUES ('ketoan', '{noop}password', 'Kế toán viên', 'ketoan@test.com', 'KE_TOAN', 5)
ON CONFLICT (username) DO NOTHING;

INSERT INTO nguoi_dung (username, password_hash, ho_ten, email, vai_tro, don_vi_id)
VALUES ('lanhdao', '{noop}password', 'Lãnh đạo Trường', 'lanhdao@test.com', 'LANH_DAO', 4)
ON CONFLICT (username) DO NOTHING;

-- ── 2. FK de_tai.ky_nckh_id ──────────────────────────────────────────────
-- Them NOT VALID de khong fail tren DB dev co de_tai tro toi ky da bi xoa o V020;
-- chi VALIDATE khi du lieu cu sach. Du lieu moi luon duoc kiem tra.
ALTER TABLE de_tai
    ADD CONSTRAINT fk_de_tai_ky_nckh
        FOREIGN KEY (ky_nckh_id) REFERENCES ky_nckh(id) NOT VALID;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM de_tai d
        LEFT JOIN ky_nckh k ON k.id = d.ky_nckh_id
        WHERE k.id IS NULL
    ) THEN
        ALTER TABLE de_tai VALIDATE CONSTRAINT fk_de_tai_ky_nckh;
    ELSE
        RAISE WARNING 'de_tai co ban ghi tro toi ky_nckh khong ton tai; fk_de_tai_ky_nckh de o trang thai NOT VALID';
    END IF;
END $$;

-- ── 3. Dong bo sequence sau seed V022 ────────────────────────────────────
SELECT setval(pg_get_serial_sequence('research_programs', 'id'),
              GREATEST((SELECT COALESCE(MAX(id), 0) FROM research_programs), 1),
              (SELECT COUNT(*) > 0 FROM research_programs));
SELECT setval(pg_get_serial_sequence('bieu_mau_templates', 'id'),
              GREATEST((SELECT COALESCE(MAX(id), 0) FROM bieu_mau_templates), 1),
              (SELECT COUNT(*) > 0 FROM bieu_mau_templates));
SELECT setval(pg_get_serial_sequence('ky_nckh', 'id'),
              GREATEST((SELECT COALESCE(MAX(id), 0) FROM ky_nckh), 1),
              (SELECT COUNT(*) > 0 FROM ky_nckh));
