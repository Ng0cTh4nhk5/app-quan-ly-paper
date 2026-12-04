package com.rgms.modules.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity: DocumentRequirementConfig (Quy định hồ sơ)
 * Spec Ref: F-AD-03, admin.yaml
 *
 * Dynamic configuration: what documents are required per program + stage
 */
@Entity
@Table(name = "document_requirement_configs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentRequirementConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chuong_trinh_id", nullable = false)
    private Long chuongTrinhId;

    @Column(name = "bieu_mau_id", nullable = false)
    private Long bieuMauId;

    @Enumerated(EnumType.STRING)
    @Column(name = "giai_doan", nullable = false, length = 50)
    private DocumentStage giaiDoan;

    @Column(name = "is_required", nullable = false)
    @Builder.Default
    private Boolean isRequired = true;

    @Column(name = "is_multiple", nullable = false)
    @Builder.Default
    private Boolean isMultiple = false;

    @Column(name = "thu_tu_hien_thi", nullable = false)
    @Builder.Default
    private Integer thuTuHienThi = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
