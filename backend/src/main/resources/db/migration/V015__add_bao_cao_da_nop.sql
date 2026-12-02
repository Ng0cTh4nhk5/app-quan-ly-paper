-- V015: Thêm cột bao_cao_da_nop vào de_tai
-- GV nộp báo cáo kết quả => flag = true => guard cho confirmEligible
ALTER TABLE de_tai
    ADD COLUMN bao_cao_da_nop BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN de_tai.bao_cao_da_nop IS 'Flag: GV da nop bao cao ket qua (1C-BE-01)';
