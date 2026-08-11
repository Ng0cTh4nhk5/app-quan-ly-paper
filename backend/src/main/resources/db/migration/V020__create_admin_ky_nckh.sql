-- V020: Refactor ky_nckh table for full admin lifecycle management (F-AD-04/05/06)
-- Drop old simple table and create complete cycle management table

DROP TABLE IF EXISTS ky_nckh CASCADE;

CREATE TABLE ky_nckh (
    id                          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ten_ky                      VARCHAR(255) NOT NULL,
    nam_hoc                     INT          NOT NULL,
    ngay_bat_dau_nhan_dang_ky   DATE         NOT NULL,
    ngay_ket_thuc_nhan_dang_ky  DATE         NOT NULL,
    tong_kinh_phi_dot           DECIMAL(15,2) NULL,
    mo_ta                       TEXT         NULL,
    trang_thai                  VARCHAR(50)  NOT NULL DEFAULT 'CHUAN_BI',
    created_at                  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_ky_nckh_trang_thai
        CHECK (trang_thai IN ('CHUAN_BI', 'DANG_MO', 'DA_DONG', 'DA_KET_THUC')),
    CONSTRAINT chk_ky_nckh_dates
        CHECK (ngay_ket_thuc_nhan_dang_ky > ngay_bat_dau_nhan_dang_ky)
);

-- Index for filtering by status and year
CREATE INDEX idx_ky_nckh_trang_thai ON ky_nckh(trang_thai);
CREATE INDEX idx_ky_nckh_nam_hoc ON ky_nckh(nam_hoc DESC);

-- Unique constraint: only one DANG_MO cycle at a time (enforced at application layer + this helps)
CREATE UNIQUE INDEX ux_ky_nckh_dang_mo ON ky_nckh(trang_thai)
    WHERE trang_thai = 'DANG_MO';

-- Comments
COMMENT ON TABLE ky_nckh IS 'Ky NCKH voi lifecycle: CHUAN_BI -> DANG_MO -> DA_DONG -> DA_KET_THUC';
COMMENT ON COLUMN ky_nckh.trang_thai IS 'CHUAN_BI: chua mo | DANG_MO: GV dang ky duoc | DA_DONG: ngung nhan ho so | DA_KET_THUC: ket thuc hoan toan';
COMMENT ON COLUMN ky_nckh.ngay_bat_dau_nhan_dang_ky IS 'Ngay mo cong cho GV tao de tai';
COMMENT ON COLUMN ky_nckh.ngay_ket_thuc_nhan_dang_ky IS 'Ngay dong cong nhan ho so moi';
