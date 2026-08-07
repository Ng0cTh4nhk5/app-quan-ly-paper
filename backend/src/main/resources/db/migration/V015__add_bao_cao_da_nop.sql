-- V015: Thêm c?t bao_cao_da_nop vào de_tai
-- GV n?p báo cáo k?t qu? => flag = true => guard cho confirmEligible
ALTER TABLE de_tai
    ADD COLUMN bao_cao_da_nop TINYINT(1) NOT NULL DEFAULT 0
        COMMENT 'Flag: GV da nop bao cao ket qua (1C-BE-01)';
