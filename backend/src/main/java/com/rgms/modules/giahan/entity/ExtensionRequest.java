package com.rgms.modules.giahan.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entity ExtensionRequest — Đề nghị gia hạn thực hiện đề tài.
 *
 * Quy tắc nghiệp vụ:
 *  - Tại 1 thời điểm chỉ có 1 PENDING per topic.
 *  - APPROVED: cập nhật hop_dong.ngay_ket_thuc.
 *  - approvedEndDate có thể khác proposedEndDate (NCKH quyết định).
 *
 * DB: extension_requests (V012)
 */
@Entity
@Table(name = "extension_requests")
@Getter
@Setter
public class ExtensionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    /** Ngày kết thúc GV đề xuất */
    @Column(name = "proposed_end_date", nullable = false)
    private LocalDate proposedEndDate;

    /** Ngày NCKH chấp thuận — có thể khác đề xuất */
    @Column(name = "approved_end_date")
    private LocalDate approvedEndDate;

    /** Snapshot ngày kết thúc trước khi gia hạn */
    @Column(name = "previous_end_date")
    private LocalDate previousEndDate;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExtensionStatus status = ExtensionStatus.PENDING;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @PrePersist
    protected void onCreate() {
        this.requestedAt = LocalDateTime.now();
    }
}
