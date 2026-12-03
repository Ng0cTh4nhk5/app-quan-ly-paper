package com.rgms.modules.detai.mapper;

import com.rgms.modules.nguoidung.entity.NguoiDung;
import java.time.temporal.ChronoUnit;
import java.time.LocalDate;
import java.math.BigDecimal;
import com.rgms.modules.detai.dto.AuditLogEntry;
import com.rgms.modules.detai.dto.DeTaiDetailResponse;
import com.rgms.modules.detai.dto.DeTaiResponse;
import com.rgms.modules.detai.dto.ToPhanBienMemberResponse;
import com.rgms.modules.detai.entity.AuditLog;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.entity.HopDong;
import com.rgms.modules.detai.entity.ThanhVienToPhanBien;
import com.rgms.modules.files.dto.TaiLieuResponse;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class DeTaiMapper {

    private static final Set<String> HD_GV_DA_DONG_Y = Set.of("CHO_KY", "DA_KY");

    public DeTaiResponse toResponse(DeTai deTai) {
        return DeTaiResponse.builder()
                .id(deTai.getId())
                .maSo(deTai.getMaSo())
                .tenDeTai(deTai.getTenDeTai())
                .trangThai(deTai.getStatus() != null ? deTai.getStatus().name() : null)
                .chuNhiem(deTai.getChuNhiem() != null ? deTai.getChuNhiem().getHoTen() : null)
                .chuNhiemId(deTai.getChuNhiem() != null ? deTai.getChuNhiem().getId() : null)
                .kyNckh(deTai.getKyNckh() != null ? deTai.getKyNckh().getTenKy() : null)
                .kinhPhi(deTai.getKinhPhi())
                .baoCaoDaNop(deTai.getBaoCaoDaNop())
                .createdAt(deTai.getCreatedAt())
                .updatedAt(deTai.getUpdatedAt())
                .build();
    }

    /** Dữ liệu phụ của trang chi tiết, do service nạp từ các bảng liên quan. */
    public record DetailExtras(DeTaiDetailResponse.FeedbackInfo hopDongFeedback,
                               DeTaiDetailResponse.FeedbackInfo yeuCauBoSung,
                               DeTaiDetailResponse.FeedbackInfo yeuCauSuaThuyetMinh,
                               DeTaiDetailResponse.FeedbackInfo yeuCauBoSungNghiemThu,
                               DeTaiDetailResponse.WithdrawInfo withdrawRequest,
                               Integer budgetProposalVersion,
                               BigDecimal budgetTotal) {
    }

    public DeTaiDetailResponse toDetailResponse(DeTai deTai,
                                                List<TaiLieuResponse> taiLieu,
                                                List<AuditLogEntry> auditLog,
                                                HopDong hopDong,
                                                List<ThanhVienToPhanBien> tvList,
                                                DetailExtras extras) {
        String hdStatus = hopDong != null ? hopDong.getTrangThaiHopDong() : null;
        Boolean gvDaDongY = hdStatus != null ? HD_GV_DA_DONG_Y.contains(hdStatus) : null;

        List<ToPhanBienMemberResponse> pbMembers = tvList != null
                ? tvList.stream().map(tv -> ToPhanBienMemberResponse.builder()
                    .id(tv.getNguoiDung().getId())
                    .hoTen(tv.getNguoiDung().getHoTen())
                    .ketQua(tv.getKetQua())
                    .nhanXet(tv.getNhanXet())
                    .build()).toList()
                : null;
        LocalDate deadlineNopPhanBien = tvList == null || tvList.isEmpty() || tvList.get(0).getToPhanBien() == null
                ? null : tvList.get(0).getToPhanBien().getDeadlineNop();

        NguoiDung cn = deTai.getChuNhiem();
        DeTaiDetailResponse.UserInfo giangVien = cn == null ? null : new DeTaiDetailResponse.UserInfo(
                cn.getId(), cn.getHoTen(), cn.getEmail(), cn.getDonVi() != null ? cn.getDonVi().getTen() : null);
        DeTaiDetailResponse.HopDongInfo hd = hopDong == null ? null : new DeTaiDetailResponse.HopDongInfo(
                hopDong.getKinhPhi(), hopDong.getNgayBatDau(), hopDong.getNgayKetThuc(),
                hopDong.getTyLeTamUng(), hopDong.getTrangThaiHopDong(), hopDong.getNgayKy());
        DetailExtras ex = extras != null ? extras : new DetailExtras(null, null, null, null, null, null, null);

        return DeTaiDetailResponse.builder()
                .id(deTai.getId())
                .maSo(deTai.getMaSo())
                .tenDeTai(deTai.getTenDeTai())
                .trangThai(deTai.getStatus() != null ? deTai.getStatus().name() : null)
                .moTa(deTai.getMoTa())
                .linhVuc(deTai.getLinhVuc())
                .donVi(deTai.getDonVi() != null ? deTai.getDonVi().getTen() : null)
                .kyNckh(deTai.getKyNckh() != null ? deTai.getKyNckh().getTenKy() : null)
                .kyNckhId(deTai.getKyNckh() != null ? deTai.getKyNckh().getId() : null)
                .chuongTrinhId(deTai.getChuongTrinh() != null ? deTai.getChuongTrinh().getId() : null)
                .chuongTrinh(deTai.getChuongTrinh() != null ? deTai.getChuongTrinh().getTenChuongTrinh() : null)
                .createdAt(deTai.getCreatedAt())
                .updatedAt(deTai.getUpdatedAt())
                .chuNhiem(cn != null ? cn.getHoTen() : null)
                .chuNhiemId(cn != null ? cn.getId() : null)
                .giangVien(giangVien)
                .kinhPhi(deTai.getKinhPhi())
                .ngayBatDau(deTai.getNgayBatDau())
                .ngayKetThuc(deTai.getNgayKetThuc())
                .thoiGianThucHien(soThang(deTai.getNgayBatDau(), deTai.getNgayKetThuc()))
                .tongTamUngDaGiaiNgan(deTai.getTongTamUngDaGiaiNgan())
                .baoCaoDaNop(deTai.getBaoCaoDaNop())
                .nguonChoHoanTra(deTai.getNguonChoHoanTra())
                .hopDong(hd)
                .hopDongStatus(hdStatus)
                .gvDaDongYHopDong(gvDaDongY)
                .ngayKyHopDong(hopDong != null ? hopDong.getNgayKy() : null)
                .hopDongFeedback(ex.hopDongFeedback())
                .yeuCauBoSung(ex.yeuCauBoSung())
                .yeuCauSuaThuyetMinh(ex.yeuCauSuaThuyetMinh())
                .yeuCauBoSungNghiemThu(ex.yeuCauBoSungNghiemThu())
                .withdrawRequest(ex.withdrawRequest())
                .budgetProposalVersion(ex.budgetProposalVersion())
                .budgetTotal(ex.budgetTotal())
                .taiLieu(taiLieu)
                .auditLog(auditLog)
                .toPhanBien(pbMembers)
                .deadlineNopPhanBien(deadlineNopPhanBien)
                .build();
    }

    private static Integer soThang(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) return null;
        long months = ChronoUnit.MONTHS.between(from, to);
        return (int) (from.plusMonths(months).isBefore(to) ? months + 1 : months);
    }

    /**
     * Map AuditLog → AuditLogEntry DTO.
     * actor là NguoiDung reference, actorId lấy từ actor.getId().
     * Dùng trangThaiTruoc/trangThaiSau (field name của entity).
     */
    public AuditLogEntry toAuditLogEntry(AuditLog log) {
        String actorName = log.getActor() != null ? log.getActor().getHoTen() : "(system)";
        return AuditLogEntry.builder()
                .action(log.getHanhDong())
                .actor(actorName)
                .tuTrangThai(log.getTrangThaiTruoc())
                .sangTrangThai(log.getTrangThaiSau())
                .severity(log.getSeverity())
                .ghiChu(log.getMeta())
                .createdAt(log.getThoiGian())
                .build();
    }
}

