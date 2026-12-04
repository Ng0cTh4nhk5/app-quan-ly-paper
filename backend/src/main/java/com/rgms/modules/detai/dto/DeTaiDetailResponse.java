package com.rgms.modules.detai.dto;

import com.rgms.modules.files.dto.TaiLieuResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Chi tiết đề tài — GET /api/v1/de-tai/{id}. Mọi trang chi tiết (GV, NCKH, PB, KT) đọc từ đây.
 * Các object con (hopDong, yeuCauBoSung, ...) là null khi không áp dụng.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeTaiDetailResponse {

    private Long id;
    private String maSo;
    private String tenDeTai;
    private String trangThai;
    private String moTa;
    private String linhVuc;
    private String donVi;
    private String kyNckh;
    private Long kyNckhId;
    private Long chuongTrinhId;
    private String chuongTrinh;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Tên chủ nhiệm (giữ cho tương thích) + thông tin đầy đủ. */
    private String chuNhiem;
    private Long chuNhiemId;
    private UserInfo giangVien;

    // ── Thực hiện (ghi khi ký HĐ, cập nhật khi gia hạn / tạm ứng) ──
    private BigDecimal kinhPhi;
    private LocalDate ngayBatDau;
    private LocalDate ngayKetThuc;
    /** Số tháng thực hiện (từ ngày bắt đầu tới ngày kết thúc), null nếu chưa ký HĐ. */
    private Integer thoiGianThucHien;
    private BigDecimal tongTamUngDaGiaiNgan;
    private Boolean baoCaoDaNop;
    /** RUT | HUY | KHONG_NGHIEM_THU | DU_TAM_UNG khi ở CHO_HOAN_TRA_TAM_UNG. */
    private String nguonChoHoanTra;

    // ── Hợp đồng ──
    private HopDongInfo hopDong;
    private String hopDongStatus;
    private Boolean gvDaDongYHopDong;
    private LocalDate ngayKyHopDong;
    /** Góp ý HĐ của GV đang chờ NCKH xử lý (null nếu không có). */
    private FeedbackInfo hopDongFeedback;

    // ── Yêu cầu đang mở từ Phòng NCKH ──
    private FeedbackInfo yeuCauBoSung;
    private FeedbackInfo yeuCauSuaThuyetMinh;
    private FeedbackInfo yeuCauBoSungNghiemThu;

    /** Yêu cầu rút đang chờ Phòng NCKH xác nhận (null nếu không có). */
    private WithdrawInfo withdrawRequest;

    // ── Dự toán (GĐ 1.7b) ──
    private Integer budgetProposalVersion;
    private BigDecimal budgetTotal;

    /** Phản biện đề xuất do GV khai khi đăng ký (GĐ 1.2). */
    private List<PhanBienDeXuatResponse> phanBienDeXuat;
    private List<TaiLieuResponse> taiLieu;
    private List<AuditLogEntry> auditLog;
    private List<ToPhanBienMemberResponse> toPhanBien;
    /** Hạn nộp kết quả của tổ phản biện hiện tại (null khi chưa lập tổ). */
    private LocalDate deadlineNopPhanBien;

    public record UserInfo(Long id, String hoTen, String email, String donVi) {}

    public record HopDongInfo(BigDecimal kinhPhi, LocalDate ngayBatDau, LocalDate ngayKetThuc,
                              BigDecimal tyLeTamUng, String trangThai, LocalDate ngayKy) {}

    public record FeedbackInfo(Long id, String noiDung, LocalDateTime deadlinePhanHoi,
                               LocalDateTime createdAt, String actor) {}

    public record WithdrawInfo(Long id, String reason, String status, LocalDateTime requestedAt) {}
}
