-- V027: Du lieu mau cua V022 (chuong trinh, bieu mau, ky NCKH, cau hinh, quy dinh ho so) khong thuoc production:
--   * bieu mau tro toi file /storage/templates/... khong ton tai → tai ve loi;
--   * quy dinh mau bat nop "Hop dong thuc hien" ngay khi Dang ky (sai nghiep vu).
-- Production bat dau rong; Admin tu tao chuong trinh / ky / bieu mau (GD 0.1, 0.2).
-- Du lieu mau cho dev/test chuyen sang db/dev/R__dev_seed.sql (chi chay o profile devdata).
--
-- An toan: chi xoa khi he thong chua co de tai nao (cai moi). He thong da dung that → giu nguyen.

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM de_tai) THEN
        RAISE NOTICE 'V027: da co de tai — giu nguyen du lieu cau hinh hien co';
        RETURN;
    END IF;

    DELETE FROM document_requirement_configs
    WHERE chuong_trinh_id IN (SELECT id FROM research_programs WHERE ma_chuong_trinh IN ('NCKH_CS_2026', 'NCKH_SV_2026'))
      AND bieu_mau_id IN (SELECT id FROM bieu_mau_templates
                          WHERE uploaded_by = 'system'
                            AND file_url IN ('/storage/templates/thuyet-minh-cs-v1.docx',
                                             '/storage/templates/hop-dong-thuc-hien-v1.docx',
                                             '/storage/templates/bao-cao-ket-qua-v1.docx',
                                             '/storage/templates/bien-ban-nghiem-thu-v1.docx',
                                             '/storage/templates/quyet-toan-kinh-phi-v1.xlsx'));

    DELETE FROM bieu_mau_templates
    WHERE uploaded_by = 'system'
      AND file_url IN ('/storage/templates/thuyet-minh-cs-v1.docx',
                       '/storage/templates/hop-dong-thuc-hien-v1.docx',
                       '/storage/templates/bao-cao-ket-qua-v1.docx',
                       '/storage/templates/bien-ban-nghiem-thu-v1.docx',
                       '/storage/templates/quyet-toan-kinh-phi-v1.xlsx')
      AND NOT EXISTS (SELECT 1 FROM document_requirement_configs d WHERE d.bieu_mau_id = bieu_mau_templates.id);

    DELETE FROM research_programs
    WHERE ma_chuong_trinh IN ('NCKH_CS_2026', 'NCKH_SV_2026')
      AND NOT EXISTS (SELECT 1 FROM document_requirement_configs d WHERE d.chuong_trinh_id = research_programs.id);

    -- cau_hinh_he_thong cua ky xoa theo ON DELETE CASCADE
    DELETE FROM ky_nckh
    WHERE ten_ky = 'Kỳ NCKH Cấp Cơ Sở 2026-2027'
      AND mo_ta = 'Kỳ NCKH đầu tiên của hệ thống';
END $$;
