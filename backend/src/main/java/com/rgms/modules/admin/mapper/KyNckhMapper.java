package com.rgms.modules.admin.mapper;

import com.rgms.modules.admin.dto.CreateNckhCycleRequest;
import com.rgms.modules.admin.dto.NckhCycleDetailResponse;
import com.rgms.modules.admin.dto.NckhCycleResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.KyNckh;
import org.springframework.stereotype.Component;

/**
 * Mapper: KyNckhMapper
 */
@Component
public class KyNckhMapper {

    public KyNckh toEntity(CreateNckhCycleRequest request) {
        return KyNckh.builder()
            .tenKy(request.getTenKy())
            .namHoc(request.getNamHoc())
            .ngayBatDauNhanDangKy(request.getNgayBatDauNhanDangKy())
            .ngayKetThucNhanDangKy(request.getNgayKetThucNhanDangKy())
            .tongKinhPhiDot(request.getTongKinhPhiDot())
            .moTa(request.getMoTa())
            .trangThai(CycleStatus.CHUAN_BI)
            .build();
    }

    public NckhCycleResponse toResponse(KyNckh entity) {
        return NckhCycleResponse.builder()
            .id(entity.getId())
            .tenKy(entity.getTenKy())
            .namHoc(entity.getNamHoc())
            .ngayBatDauNhanDangKy(entity.getNgayBatDauNhanDangKy())
            .ngayKetThucNhanDangKy(entity.getNgayKetThucNhanDangKy())
            .tongKinhPhiDot(entity.getTongKinhPhiDot())
            .moTa(entity.getMoTa())
            .trangThai(entity.getTrangThai())
            .createdAt(entity.getCreatedAt())
            .build();
    }

    public NckhCycleDetailResponse toDetailResponse(
        KyNckh entity,
        Integer tongDeTai,
        Integer dangXuLy,
        Integer hoanTat,
        Integer biHuy
    ) {
        return NckhCycleDetailResponse.detailBuilder()
            .id(entity.getId())
            .tenKy(entity.getTenKy())
            .namHoc(entity.getNamHoc())
            .ngayBatDauNhanDangKy(entity.getNgayBatDauNhanDangKy())
            .ngayKetThucNhanDangKy(entity.getNgayKetThucNhanDangKy())
            .tongKinhPhiDot(entity.getTongKinhPhiDot())
            .moTa(entity.getMoTa())
            .trangThai(entity.getTrangThai())
            .createdAt(entity.getCreatedAt())
            .tongDeTai(tongDeTai)
            .dangXuLy(dangXuLy)
            .hoanTat(hoanTat)
            .biHuy(biHuy)
            .build();
    }
}
