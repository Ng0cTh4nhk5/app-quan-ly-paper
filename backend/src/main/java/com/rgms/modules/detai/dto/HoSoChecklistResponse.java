package com.rgms.modules.detai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Checklist điều kiện gửi hồ sơ giai đoạn DANG_KY (F-GV-06 / F-AD-03 BR-01, BR-02).
 * FE SubmitChecklist.vue hiển thị trực tiếp từ response này.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoSoChecklistResponse {

    /** DANG_KY | NGHIEM_THU | QUYET_TOAN */
    private String giaiDoan;

    /**
     * Nguồn quy định:
     *   SNAPSHOT     — đã chốt khi nộp hồ sơ (BR-02), không đổi theo cấu hình mới.
     *   CHUONG_TRINH — đọc trực tiếp document_requirement_configs của chương trình.
     *   MAC_DINH     — đề tài chưa gắn chương trình / chương trình chưa cấu hình giai đoạn: bắt buộc THUYET_MINH.
     */
    private String nguonQuyDinh;

    /** Thời điểm chốt snapshot — null nếu chưa chốt. */
    private LocalDateTime snapshotAt;

    private Long chuongTrinhId;
    private String chuongTrinh;

    private List<Item> taiLieu;

    private int phanBienDeXuatToiThieu;
    private long soPhanBienDeXuat;

    /** true khi đủ mọi tài liệu bắt buộc và đủ phản biện đề xuất. */
    private boolean daDuDieuKien;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private Long bieuMauId;
        /** Mã biểu mẫu — FE gửi đúng giá trị này làm tham số `loai` khi upload. */
        private String maBieuMau;
        private String tenBieuMau;
        private boolean batBuoc;
        private boolean nopNhieuFile;
        private int thuTu;
        private long soFileDaNop;
        /** true nếu đã nộp, hoặc không bắt buộc. */
        private boolean ok;
    }
}
