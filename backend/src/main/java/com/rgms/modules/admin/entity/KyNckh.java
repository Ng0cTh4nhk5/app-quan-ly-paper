package com.rgms.modules.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entity: KyNckh (Kỳ NCKH)
 * Spec Ref: F-AD-04/05/06, admin.yaml
 *
 * Lifecycle: CHUAN_BI -> DANG_MO -> DA_DONG -> DA_KET_THUC
 * Guard: only one cycle can be DANG_MO at a time
 */
@Entity
@Table(name = "ky_nckh")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KyNckh {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ten_ky", nullable = false)
    private String tenKy;

    @Column(name = "nam_hoc", nullable = false)
    private Integer namHoc;

    @Column(name = "ngay_bat_dau_nhan_dang_ky", nullable = false)
    private LocalDate ngayBatDauNhanDangKy;

    @Column(name = "ngay_ket_thuc_nhan_dang_ky", nullable = false)
    private LocalDate ngayKetThucNhanDangKy;

    @Column(name = "tong_kinh_phi_dot", precision = 15, scale = 2)
    private BigDecimal tongKinhPhiDot;

    @Column(name = "mo_ta", columnDefinition = "TEXT")
    private String moTa;

    @Enumerated(EnumType.STRING)
    @Column(name = "trang_thai", nullable = false, length = 50)
    private CycleStatus trangThai;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (trangThai == null) {
            trangThai = CycleStatus.CHUAN_BI;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
