package com.rgms.modules.detai.ctrl;

import org.springframework.security.access.prepost.PreAuthorize;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import com.rgms.modules.detai.dto.ChuongTrinhOptionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

/**
 * Danh sách Chương trình NCKH đang hoạt động cho mọi người dùng đã đăng nhập.
 * FE TaoDetai.vue gọi GET /api/v1/chuong-trinh để GV chọn chương trình (F-AD-03 BR-01).
 * Quản trị chương trình vẫn ở /api/v1/admin/research-programs (ADMIN, NCKH).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/chuong-trinh")
@Tag(name = "ChuongTrinh", description = "Danh mục Chương trình NCKH đang hoạt động")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("isAuthenticated()")
public class ChuongTrinhController {

    private final ResearchProgramRepository researchProgramRepository;

    @GetMapping
    @Operation(summary = "Danh sách chương trình NCKH đang hoạt động",
            description = "Chỉ trả về chương trình có status = ACTIVE, dùng cho dropdown khi GV tạo đề tài.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lấy danh sách thành công"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ")
    })
    public ResponseEntity<List<ChuongTrinhOptionResponse>> danhSach() {
        List<ChuongTrinhOptionResponse> result = researchProgramRepository
                .findByStatus(ResearchProgramStatus.ACTIVE).stream()
                .sorted(Comparator.comparing(p -> p.getTenChuongTrinh() == null ? "" : p.getTenChuongTrinh()))
                .map(p -> ChuongTrinhOptionResponse.builder()
                        .id(p.getId())
                        .ma(p.getMaChuongTrinh())
                        .ten(p.getTenChuongTrinh())
                        .capQuanLy(p.getCapQuanLy() != null ? p.getCapQuanLy().name() : null)
                        .build())
                .toList();
        return ResponseEntity.ok(result);
    }
}
