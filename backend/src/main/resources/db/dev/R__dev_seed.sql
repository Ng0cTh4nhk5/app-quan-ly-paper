-- Du lieu CHI DANH CHO MOI TRUONG DEV / TEST (profile `devdata`, gom trong profile `dev`).
-- Khong bao gio nam trong spring.flyway.locations cua production.
--
-- Mat khau tat ca tai khoan: Rgms@2026  (bcrypt cost 12)
-- Repeatable migration: Flyway chay lai khi noi dung file thay doi.

INSERT INTO nguoi_dung (username, password_hash, ho_ten, email, vai_tro, don_vi_id, trang_thai)
VALUES
    ('gv_a',    '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Nguyễn Văn A',     'gv_a@test.com',    'GIANG_VIEN',   1, 'HOAT_DONG'),
    ('gv_e',    '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Phạm Thị E',       'gv_e@test.com',    'GIANG_VIEN',   1, 'HOAT_DONG'),
    ('nckh_b',  '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Trần Thị B',       'nckh_b@test.com',  'NCKH',         2, 'HOAT_DONG'),
    ('pb_c',    '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Hoàng Văn C',      'pb_c@test.com',    'TO_PHAN_BIEN', 3, 'HOAT_DONG'),
    ('pb_d',    '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Hoàng Văn D',      'pb_d@test.com',    'TO_PHAN_BIEN', 3, 'HOAT_DONG'),
    ('admin',   '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Quản trị viên',    'admin@test.com',   'ADMIN',        4, 'HOAT_DONG'),
    ('ketoan',  '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Kế toán viên',     'ketoan@test.com',  'KE_TOAN',      5, 'HOAT_DONG'),
    ('lanhdao', '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Lãnh đạo Trường',  'lanhdao@test.com', 'LANH_DAO',     4, 'HOAT_DONG'),
    ('hoidong', '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Thành viên Hội đồng','hoidong@test.com','HOI_DONG',     6, 'HOAT_DONG'),
    ('gv_khoa', '$2a$12$iY5N2rL8rZLzuF9lqTfjAuhk.lISuwba/dkpV9PJj6Kd2Tujw19uO', 'Giảng viên bị khoá','gv_khoa@test.com','GIANG_VIEN',   1, 'DA_KHOA')
ON CONFLICT (username) DO UPDATE
    SET password_hash = EXCLUDED.password_hash,
        ho_ten        = EXCLUDED.ho_ten,
        vai_tro       = EXCLUDED.vai_tro,
        don_vi_id     = EXCLUDED.don_vi_id,
        trang_thai    = EXCLUDED.trang_thai;

-- ── Cấu hình mẫu (trước ở V022, đã bỏ khỏi production bởi V027) ─────────────
-- Chương trình, biểu mẫu, kỳ NCKH, tham số kỳ, quy định hồ sơ. Chỉ thêm khi chưa có (không ghi đè chỉnh sửa trên dev).
INSERT INTO research_programs (id, ma_chuong_trinh, ten_chuong_trinh, cap_quan_ly, status)
VALUES (1, 'NCKH_CS_2026', 'NCKH Cấp Cơ Sở 2026', 'CO_SO', 'ACTIVE'),
       (2, 'NCKH_SV_2026', 'NCKH Sinh Viên 2026', 'CO_SO', 'INACTIVE')
ON CONFLICT DO NOTHING;

-- file_url trỏ tới file chưa có trên đĩa: tải về báo 404 cho tới khi Admin upload bản thật.
INSERT INTO bieu_mau_templates (id, ma_bieu_mau, ten_bieu_mau, mo_ta, file_url, loai_file, version, uploaded_by)
VALUES (1, 'TM_CS',         'Thuyết minh đề tài cấp cơ sở', 'Mẫu thuyết minh đầy đủ theo quy định của Bộ',
        '/storage/templates/thuyet-minh-cs-v1.docx', 'docx', 1, 'system'),
       (2, 'HD_THUC_HIEN',  'Hợp đồng thực hiện đề tài',    'Hợp đồng giữa Nhà trường và Chủ nhiệm đề tài',
        '/storage/templates/hop-dong-thuc-hien-v1.docx', 'docx', 1, 'system'),
       (3, 'BC_KET_QUA',    'Báo cáo kết quả nghiên cứu',   'Báo cáo tổng kết kết quả thực hiện đề tài',
        '/storage/templates/bao-cao-ket-qua-v1.docx', 'docx', 1, 'system'),
       (4, 'BB_NGHIEM_THU', 'Biên bản nghiệm thu',          'Biên bản họp Hội đồng nghiệm thu',
        '/storage/templates/bien-ban-nghiem-thu-v1.docx', 'docx', 1, 'system'),
       (5, 'QUYET_TOAN',    'Bảng quyết toán kinh phí',     'Bảng tổng hợp chi tiết các khoản chi và hóa đơn',
        '/storage/templates/quyet-toan-kinh-phi-v1.xlsx', 'xlsx', 1, 'system')
ON CONFLICT DO NOTHING;

-- Hạn nhận đăng ký tính theo ngày chạy seed để kỳ dev luôn còn trong hạn.
INSERT INTO ky_nckh (id, ten_ky, nam_hoc, ngay_bat_dau_nhan_dang_ky, ngay_ket_thuc_nhan_dang_ky,
                     tong_kinh_phi_dot, mo_ta, trang_thai)
VALUES (1, 'Kỳ NCKH Cấp Cơ Sở (dev)', EXTRACT(YEAR FROM CURRENT_DATE)::INT,
        CURRENT_DATE - 30, CURRENT_DATE + 180, 5000000000.00, 'Kỳ mẫu cho môi trường dev/test', 'CHUAN_BI')
ON CONFLICT DO NOTHING;

INSERT INTO cau_hinh_he_thong (cycle_id, config_key, value_str, updated_by)
SELECT 1, v.k, v.val, 'system'
FROM (VALUES ('deadline_treo_draft_ngay', '90'),
             ('deadline_treo_bo_sung_ngay', '30'),
             ('deadline_treo_sua_thuyet_minh_ngay', '30'),
             ('deadline_treo_lap_hop_dong_ngay', '30'),
             ('phan_bien_de_xuat_toi_thieu', '2'),
             ('han_chinh_sua_sau_nghiem_thu_ngay', '30')) AS v(k, val)
WHERE EXISTS (SELECT 1 FROM ky_nckh WHERE id = 1)
ON CONFLICT DO NOTHING;

-- Quy định hồ sơ mẫu cho chương trình #1. Hợp đồng KHÔNG thuộc hồ sơ Đăng ký (NCKH soạn ở GĐ 1.5).
DELETE FROM document_requirement_configs
WHERE chuong_trinh_id = 1 AND bieu_mau_id = 2 AND giai_doan = 'DANG_KY';

INSERT INTO document_requirement_configs (chuong_trinh_id, bieu_mau_id, giai_doan, is_required, is_multiple, thu_tu_hien_thi)
SELECT v.ct, v.bm, v.gd, v.req, FALSE, v.thu_tu
FROM (VALUES (1, 1, 'DANG_KY',    TRUE,  1),
             (1, 3, 'NGHIEM_THU', TRUE,  1),
             (1, 4, 'NGHIEM_THU', FALSE, 2),
             (1, 5, 'QUYET_TOAN', TRUE,  1)) AS v(ct, bm, gd, req, thu_tu)
WHERE EXISTS (SELECT 1 FROM research_programs WHERE id = v.ct)
  AND EXISTS (SELECT 1 FROM bieu_mau_templates WHERE id = v.bm)
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('research_programs', 'id'), GREATEST((SELECT MAX(id) FROM research_programs), 1));
SELECT setval(pg_get_serial_sequence('bieu_mau_templates', 'id'), GREATEST((SELECT MAX(id) FROM bieu_mau_templates), 1));
SELECT setval(pg_get_serial_sequence('ky_nckh', 'id'), GREATEST((SELECT MAX(id) FROM ky_nckh), 1));

-- Kỳ NCKH mở để GV tạo đề tài được ngay (chỉ khi chưa có kỳ nào đang mở).
UPDATE ky_nckh
SET trang_thai = 'DANG_MO'
WHERE id = (SELECT MIN(id) FROM ky_nckh)
  AND NOT EXISTS (SELECT 1 FROM ky_nckh WHERE trang_thai = 'DANG_MO');
