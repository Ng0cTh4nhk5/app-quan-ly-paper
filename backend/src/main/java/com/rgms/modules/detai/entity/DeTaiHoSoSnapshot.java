package com.rgms.modules.detai.entity;

import com.rgms.modules.admin.entity.DocumentStage;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Snapshot Quy định hồ sơ của một đề tài tại thời điểm nộp ở một giai đoạn
 * (gd-0-1-cau-hinh-chuong-trinh.md F-AD-03 BR-02).
 *
 * Sau khi đã chốt, thay đổi {@code document_requirement_configs} không làm đề tài
 * bị đánh giá lại "thiếu hồ sơ". Mã/tên biểu mẫu được sao chép để snapshot độc lập
 * với kho biểu mẫu.
 */
@Entity
@Table(name = "de_tai_ho_so_snapshot")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeTaiHoSoSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "de_tai_id", nullable = false)
    private Long deTaiId;

    @Enumerated(EnumType.STRING)
    @Column(name = "giai_doan", nullable = false, length = 50)
    private DocumentStage giaiDoan;

    /** NULL khi là quy định mặc định (đề tài không có chương trình / chương trình chưa cấu hình). */
    @Column(name = "bieu_mau_id")
    private Long bieuMauId;

    @Column(name = "ma_bieu_mau", nullable = false, length = 50)
    private String maBieuMau;

    @Column(name = "ten_bieu_mau", nullable = false)
    private String tenBieuMau;

    @Column(name = "is_required", nullable = false)
    private Boolean isRequired;

    @Column(name = "is_multiple", nullable = false)
    @Builder.Default
    private Boolean isMultiple = false;

    @Column(name = "thu_tu_hien_thi", nullable = false)
    @Builder.Default
    private Integer thuTuHienThi = 0;

    @Column(name = "snapshot_at", nullable = false)
    private LocalDateTime snapshotAt;

    @PrePersist
    void prePersist() {
        if (snapshotAt == null) {
            snapshotAt = LocalDateTime.now();
        }
    }
}
