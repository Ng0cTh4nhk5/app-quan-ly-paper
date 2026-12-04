-- V025: Nen du lieu Stage 0 (xem docs: sổ vấn đề D1, D2, D4, D5, B2, C9)
--
-- Quy uoc tu V025: KHONG sua migration da commit; moi thay doi schema la migration moi.

-- ── 1. Audit log cap he thong (D1) ─────────────────────────────────────────
-- Thao tac khong gan voi de tai (cau hinh, nguoi dung, dang nhap...) cung phai ghi audit (BR-15).
ALTER TABLE audit_log ALTER COLUMN de_tai_id DROP NOT NULL;
ALTER TABLE audit_log
    ADD CONSTRAINT chk_audit_log_severity CHECK (severity IN ('INFO', 'WARNING', 'CRITICAL'));

-- ── 2. Nguoi dung ngoai truong (D2) ───────────────────────────────────────
-- Tai khoan tam hoi dong nghiem thu (BR-10) co the khong thuoc don vi nao.
ALTER TABLE nguoi_dung ALTER COLUMN don_vi_id DROP NOT NULL;
ALTER TABLE nguoi_dung
    ADD CONSTRAINT chk_nguoi_dung_trang_thai CHECK (trang_thai IN ('HOAT_DONG', 'DA_KHOA'));
ALTER TABLE nguoi_dung
    ADD CONSTRAINT chk_nguoi_dung_loai_tk CHECK (loai_tai_khoan IN ('CHINH_THUC', 'TAM_THOI'));

-- ── 3. Tai khoan test khong duoc dung o moi truong that (B2) ───────────────
-- V001/V007/V023 da seed tai khoan test voi mat khau '{noop}password'. Khong xoa (co the da
-- co du lieu tham chieu) ma khoa lai + vo hieu mat khau. Moi truong dev mo lai qua
-- db/dev/R__dev_seed.sql; tai khoan admin that duoc tao bang app.bootstrap.admin-* .
UPDATE nguoi_dung
SET trang_thai    = 'DA_KHOA',
    password_hash = '!disabled-seed-account'
WHERE username IN ('gv_a', 'nckh_b', 'pb_c', 'pb_d', 'admin', 'ketoan', 'lanhdao')
  AND password_hash = '{noop}password';

-- ── 4. Mot yeu cau dang cho duyet / de tai (D4) ───────────────────────────
CREATE UNIQUE INDEX ux_advance_one_pending
    ON advance_requests (topic_id) WHERE status = 'CHO_DUYET';
CREATE UNIQUE INDEX ux_advance_topic_dot
    ON advance_requests (topic_id, dot_thu);
CREATE UNIQUE INDEX ux_extension_one_pending
    ON extension_requests (topic_id) WHERE status = 'PENDING';
CREATE UNIQUE INDEX ux_withdraw_one_pending
    ON withdraw_requests (topic_id) WHERE status = 'PENDING';
CREATE UNIQUE INDEX ux_budget_adj_one_pending
    ON budget_adjustment_requests (topic_id) WHERE status = 'PENDING';

-- ── 5. Khoa ngoai con thieu (D5) ──────────────────────────────────────────
ALTER TABLE advance_requests
    ADD CONSTRAINT fk_advance_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES nguoi_dung(id);
ALTER TABLE extension_requests
    ADD CONSTRAINT fk_ext_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES nguoi_dung(id);
ALTER TABLE withdraw_requests
    ADD CONSTRAINT fk_wd_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES nguoi_dung(id);
ALTER TABLE budget_adjustment_requests
    ADD CONSTRAINT fk_adj_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES nguoi_dung(id);
ALTER TABLE budget_proposals
    ADD CONSTRAINT fk_bp_adjustment FOREIGN KEY (adjustment_request_id)
        REFERENCES budget_adjustment_requests(id);

-- ── 6. Rang buoc gia tri (D5) ─────────────────────────────────────────────
ALTER TABLE de_tai
    ADD CONSTRAINT chk_de_tai_nguon_hoan_tra
        CHECK (nguon_cho_hoan_tra IS NULL
            OR nguon_cho_hoan_tra IN ('HUY', 'RUT', 'KHONG_NGHIEM_THU', 'DU_TAM_UNG'));
ALTER TABLE de_tai
    ADD CONSTRAINT chk_de_tai_kinh_phi_khong_am
        CHECK ((kinh_phi IS NULL OR kinh_phi >= 0) AND tong_tam_ung_da_giai_ngan >= 0);

-- ── 7. Bang mo coi (D5) ───────────────────────────────────────────────────
-- V007 tao bieu_mau_template (so it), V018 tao bieu_mau_templates (dang dung). Khong entity nao map.
DROP TABLE IF EXISTS bieu_mau_template;

-- ── 8. Optimistic locking cho de tai (ADR-004, C9) ────────────────────────
ALTER TABLE de_tai ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
