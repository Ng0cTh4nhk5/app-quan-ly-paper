package com.rgms.modules.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity: BieuMauTemplate (Kho biểu mẫu)
 * Spec Ref: F-AD-02, admin.yaml
 *
 * Supports versioning: upload same maBieuMau -> keep old file, increment version
 */
@Entity
@Table(name = "bieu_mau_templates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BieuMauTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_bieu_mau", nullable = false, length = 50)
    private String maBieuMau;

    @Column(name = "ten_bieu_mau", nullable = false)
    private String tenBieuMau;

    @Column(name = "mo_ta", columnDefinition = "TEXT")
    private String moTa;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @Column(name = "loai_file", nullable = false, length = 10)
    private String loaiFile;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    @Column(name = "uploaded_by", nullable = false)
    private String uploadedBy;

    @PrePersist
    void prePersist() {
        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }
        if (version == null) {
            version = 1;
        }
    }
}
