package com.rgms.shared.security;

/**
 * Mã vai trò chuẩn (docs/traceability/glossary.md, CHECK chk_nguoi_dung_vai_tro — V023).
 * Dùng hằng số này thay vì viết chuỗi rải rác.
 */
public final class Roles {

    public static final String GIANG_VIEN = "GIANG_VIEN";
    public static final String NCKH = "NCKH";
    public static final String TO_PHAN_BIEN = "TO_PHAN_BIEN";
    public static final String HOI_DONG = "HOI_DONG";
    public static final String KE_TOAN = "KE_TOAN";
    public static final String ADMIN = "ADMIN";
    public static final String LANH_DAO = "LANH_DAO";

    private Roles() {
    }
}
