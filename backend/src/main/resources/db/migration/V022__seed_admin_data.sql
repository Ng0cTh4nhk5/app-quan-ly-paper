-- V022: Seed data cho Admin module (dev environment)
-- Idempotent: chi insert neu chua ton tai

-- ══════════════════════════════════════════════
-- 1. Research Programs (2 chuong trinh mau)
-- ══════════════════════════════════════════════

INSERT INTO research_programs (id, ma_chuong_trinh, ten_chuong_trinh, cap_quan_ly, status)
SELECT 1, 'NCKH_CS_2026', 'NCKH Cấp Cơ Sở 2026', 'CO_SO', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM research_programs WHERE ma_chuong_trinh = 'NCKH_CS_2026');

INSERT INTO research_programs (id, ma_chuong_trinh, ten_chuong_trinh, cap_quan_ly, status)
SELECT 2, 'NCKH_SV_2026', 'NCKH Sinh Viên 2026', 'CO_SO', 'INACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM research_programs WHERE ma_chuong_trinh = 'NCKH_SV_2026');

-- ══════════════════════════════════════════════
-- 2. Bieu mau Templates (5 bieu mau mau)
-- ══════════════════════════════════════════════

INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
SELECT 1, 'TM_CS', 'Thuyết minh đề tài cấp cơ sở',
       'Mẫu thuyết minh đầy đủ theo quy định của Bộ',
       '/storage/templates/thuyet-minh-cs-v1.docx', 'docx', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM bieu_mau_templates WHERE ma_bieu_mau = 'TM_CS');

INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
SELECT 2, 'HD_THUC_HIEN', 'Hợp đồng thực hiện đề tài',
       'Hợp đồng giữa Nhà trường và Chủ nhiệm đề tài',
       '/storage/templates/hop-dong-thuc-hien-v1.docx', 'docx', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM bieu_mau_templates WHERE ma_bieu_mau = 'HD_THUC_HIEN');

INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
SELECT 3, 'BC_KET_QUA', 'Báo cáo kết quả nghiên cứu',
       'Báo cáo tổng kết kết quả thực hiện đề tài',
       '/storage/templates/bao-cao-ket-qua-v1.docx', 'docx', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM bieu_mau_templates WHERE ma_bieu_mau = 'BC_KET_QUA');

INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
SELECT 4, 'BB_NGHIEM_THU', 'Biên bản nghiệm thu',
       'Biên bản họp Hội đồng nghiệm thu',
       '/storage/templates/bien-ban-nghiem-thu-v1.docx', 'docx', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM bieu_mau_templates WHERE ma_bieu_mau = 'BB_NGHIEM_THU');

INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
SELECT 5, 'QUYET_TOAN', 'Bảng quyết toán kinh phí',
       'Bảng tổng hợp chi tiết các khoản chi và hóa đơn',
       '/storage/templates/quyet-toan-kinh-phi-v1.xlsx', 'xlsx', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM bieu_mau_templates WHERE ma_bieu_mau = 'QUYET_TOAN');

-- ══════════════════════════════════════════════
-- 3. Ky NCKH mau (1 ky CHUAN_BI)
-- ══════════════════════════════════════════════

INSERT INTO ky_nckh (id, ten_ky, nam_hoc, ngay_bat_dau_nhan_dang_ky, ngay_ket_thuc_nhan_dang_ky,
                     tong_kinh_phi_dot, mo_ta, trang_thai)
SELECT 1, 'Kỳ NCKH Cấp Cơ Sở 2026-2027', 2026, '2026-09-01', '2026-10-31',
       5000000000.00, 'Kỳ NCKH đầu tiên của hệ thống', 'CHUAN_BI'
WHERE NOT EXISTS (SELECT 1 FROM ky_nckh WHERE id = 1);

-- ══════════════════════════════════════════════
-- 4. System Config (6 tham so mac dinh cho ky #1)
-- ══════════════════════════════════════════════

-- Deadline treo o Draft: 90 ngay
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'deadline_treo_draft_ngay', '90', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'deadline_treo_draft_ngay'
);

-- Deadline treo Cho_Bo_Sung_Ho_So: 30 ngay
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'deadline_treo_bo_sung_ngay', '30', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'deadline_treo_bo_sung_ngay'
);

-- Deadline treo Cho_Chinh_Sua_Thuyet_Minh: 30 ngay
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'deadline_treo_sua_thuyet_minh_ngay', '30', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'deadline_treo_sua_thuyet_minh_ngay'
);

-- Deadline treo Dang_Lap_Hop_Dong: 30 ngay
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'deadline_treo_lap_hop_dong_ngay', '30', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'deadline_treo_lap_hop_dong_ngay'
);

-- So phan bien toi thieu: 2
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'phan_bien_de_xuat_toi_thieu', '2', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'phan_bien_de_xuat_toi_thieu'
);

-- Han chinh sua sau nghiem thu: 30 ngay
INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, 'han_chinh_sua_sau_nghiem_thu_ngay', '30', 'system'
WHERE NOT EXISTS (
    SELECT 1 FROM cau_hinh_he_thong
    WHERE cycle_id = 1 AND config_key = 'han_chinh_sua_sau_nghiem_thu_ngay'
);

-- ══════════════════════════════════════════════
-- 5. Document Requirements mau (cho chuong trinh #1)
-- ══════════════════════════════════════════════

-- Giai doan DANG_KY
INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT 1, 1, 'DANG_KY', TRUE, FALSE, 1
WHERE NOT EXISTS (
    SELECT 1 FROM document_requirement_configs
    WHERE chuong_trinh_id = 1 AND bieu_mau_id = 1 AND giai_doan = 'DANG_KY'
);

INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT 1, 2, 'DANG_KY', TRUE, FALSE, 2
WHERE NOT EXISTS (
    SELECT 1 FROM document_requirement_configs
    WHERE chuong_trinh_id = 1 AND bieu_mau_id = 2 AND giai_doan = 'DANG_KY'
);

-- Giai doan NGHIEM_THU
INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT 1, 3, 'NGHIEM_THU', TRUE, FALSE, 1
WHERE NOT EXISTS (
    SELECT 1 FROM document_requirement_configs
    WHERE chuong_trinh_id = 1 AND bieu_mau_id = 3 AND giai_doan = 'NGHIEM_THU'
);

INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT 1, 4, 'NGHIEM_THU', FALSE, FALSE, 2
WHERE NOT EXISTS (
    SELECT 1 FROM document_requirement_configs
    WHERE chuong_trinh_id = 1 AND bieu_mau_id = 4 AND giai_doan = 'NGHIEM_THU'
);

-- Giai doan QUYET_TOAN
INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT 1, 5, 'QUYET_TOAN', TRUE, FALSE, 1
WHERE NOT EXISTS (
    SELECT 1 FROM document_requirement_configs
    WHERE chuong_trinh_id = 1 AND bieu_mau_id = 5 AND giai_doan = 'QUYET_TOAN'
);

-- Comments
COMMENT ON TABLE research_programs IS 'Seed: 2 programs (ACTIVE + INACTIVE example)';
COMMENT ON TABLE bieu_mau_templates IS 'Seed: 5 templates covering all lifecycle stages';
COMMENT ON TABLE ky_nckh IS 'Seed: 1 cycle in CHUAN_BI state ready to be opened';
COMMENT ON TABLE cau_hinh_he_thong IS 'Seed: 6 system config keys with sensible defaults';
COMMENT ON TABLE document_requirement_configs IS 'Seed: Document requirements for program #1';
