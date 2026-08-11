package com.rgms.modules.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity: ResearchProgram (Chương trình NCKH)
 * Spec Ref: F-AD-01, admin.yaml
 *
 * Supports soft delete: when program has topics, set status=INACTIVE instead of delete
 */
@Entity
@Table(name = "research_programs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearchProgram {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_chuong_trinh", nullable = false, unique = true, length = 50)
    private String maChuongTrinh;

    @Column(name = "ten_chuong_trinh", nullable = false)
    private String tenChuongTrinh;

    @Enumerated(EnumType.STRING)
    @Column(name = "cap_quan_ly", nullable = false, length = 50)
    private ResearchProgramLevel capQuanLy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ResearchProgramStatus status;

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
        if (status == null) {
            status = ResearchProgramStatus.ACTIVE;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
