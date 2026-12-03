-- F-NK-14 (GĐ 1.7): Phòng NCKH yêu cầu bổ sung hồ sơ nghiệm thu → feedback loại BO_SUNG_HO_SO_NT.
ALTER TABLE feedback DROP CONSTRAINT chk_feedback_loai;
ALTER TABLE feedback
    ADD CONSTRAINT chk_feedback_loai
        CHECK (loai IN ('BO_SUNG_HO_SO', 'HOP_DONG', 'KET_QUA_PB', 'BO_SUNG_HO_SO_NT'));
