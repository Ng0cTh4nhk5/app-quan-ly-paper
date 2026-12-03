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

-- Kỳ NCKH mở để GV tạo đề tài được ngay (chỉ khi chưa có kỳ nào đang mở).
UPDATE ky_nckh
SET trang_thai = 'DANG_MO'
WHERE id = (SELECT MIN(id) FROM ky_nckh)
  AND NOT EXISTS (SELECT 1 FROM ky_nckh WHERE trang_thai = 'DANG_MO');
