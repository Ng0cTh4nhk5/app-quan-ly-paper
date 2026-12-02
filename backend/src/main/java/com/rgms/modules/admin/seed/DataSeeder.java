package com.rgms.modules.admin.seed;

import com.rgms.modules.admin.entity.*;
import com.rgms.modules.admin.repo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DataSeeder: Load seed data khi chạy Spring Boot với profile "dev"
 * Idempotent: chỉ insert khi chưa tồn tại (check exist trước)
 *
 * Spec Ref: Sprint N+2 - Module 2A
 * Usage: mvn spring-boot:run -Dspring-boot.run.profiles=dev
 */
@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final ResearchProgramRepository programRepo;
    private final BieuMauTemplateRepository templateRepo;
    private final KyNckhRepository cycleRepo;
    private final CauHinhHeThongRepository configRepo;
    private final DocumentRequirementConfigRepository docReqRepo;

    @Override
    @Transactional
    public void run(String... args) {
        log.info("🌱 DataSeeder started (profile=dev)...");

        seedResearchPrograms();
        seedBieuMauTemplates();
        seedKyNckh();
        seedSystemConfig();
        seedDocumentRequirements();

        log.info("✅ DataSeeder completed successfully!");
    }

    private void seedResearchPrograms() {
        if (programRepo.existsByMaChuongTrinh("NCKH_CS_2026")) {
            log.info("  ⏭️  Research programs already seeded");
            return;
        }

        var program1 = ResearchProgram.builder()
            .maChuongTrinh("NCKH_CS_2026")
            .tenChuongTrinh("NCKH Cấp Cơ Sở 2026")
            .capQuanLy(ResearchProgramLevel.CO_SO)
            .status(ResearchProgramStatus.ACTIVE)
            .build();

        var program2 = ResearchProgram.builder()
            .maChuongTrinh("NCKH_SV_2026")
            .tenChuongTrinh("NCKH Sinh Viên 2026")
            .capQuanLy(ResearchProgramLevel.CO_SO)
            .status(ResearchProgramStatus.INACTIVE)
            .build();

        programRepo.save(program1);
        programRepo.save(program2);
        log.info("  ✅ Seeded 2 research programs");
    }

    private void seedBieuMauTemplates() {
        if (templateRepo.existsByMaBieuMau("TM_CS")) {
            log.info("  ⏭️  Templates already seeded");
            return;
        }

        var templates = new BieuMauTemplate[] {
            BieuMauTemplate.builder()
                .maBieuMau("TM_CS")
                .tenBieuMau("Thuyết minh đề tài cấp cơ sở")
                .moTa("Mẫu thuyết minh đầy đủ theo quy định của Bộ")
                .fileUrl("/storage/templates/thuyet-minh-cs-v1.docx")
                .loaiFile("docx")
                .version(1)
                .uploadedBy("system")
                .build(),

            BieuMauTemplate.builder()
                .maBieuMau("HD_THUC_HIEN")
                .tenBieuMau("Hợp đồng thực hiện đề tài")
                .moTa("Hợp đồng giữa Nhà trường và Chủ nhiệm đề tài")
                .fileUrl("/storage/templates/hop-dong-thuc-hien-v1.docx")
                .loaiFile("docx")
                .version(1)
                .uploadedBy("system")
                .build(),

            BieuMauTemplate.builder()
                .maBieuMau("BC_KET_QUA")
                .tenBieuMau("Báo cáo kết quả nghiên cứu")
                .moTa("Báo cáo tổng kết kết quả thực hiện đề tài")
                .fileUrl("/storage/templates/bao-cao-ket-qua-v1.docx")
                .loaiFile("docx")
                .version(1)
                .uploadedBy("system")
                .build(),

            BieuMauTemplate.builder()
                .maBieuMau("BB_NGHIEM_THU")
                .tenBieuMau("Biên bản nghiệm thu")
                .moTa("Biên bản họp Hội đồng nghiệm thu")
                .fileUrl("/storage/templates/bien-ban-nghiem-thu-v1.docx")
                .loaiFile("docx")
                .version(1)
                .uploadedBy("system")
                .build(),

            BieuMauTemplate.builder()
                .maBieuMau("QUYET_TOAN")
                .tenBieuMau("Bảng quyết toán kinh phí")
                .moTa("Bảng tổng hợp chi tiết các khoản chi và hóa đơn")
                .fileUrl("/storage/templates/quyet-toan-kinh-phi-v1.xlsx")
                .loaiFile("xlsx")
                .version(1)
                .uploadedBy("system")
                .build()
        };

        for (var template : templates) {
            templateRepo.save(template);
        }
        log.info("  ✅ Seeded 5 template files");
    }

    private void seedKyNckh() {
        if (cycleRepo.count() > 0) {
            log.info("  ⏭️  KyNCKH already seeded");
            return;
        }

        var cycle = KyNckh.builder()
            .tenKy("Kỳ NCKH Cấp Cơ Sở 2026-2027")
            .namHoc(2026)
            .ngayBatDauNhanDangKy(LocalDate.of(2026, 9, 1))
            .ngayKetThucNhanDangKy(LocalDate.of(2026, 10, 31))
            .tongKinhPhiDot(new BigDecimal("5000000000.00"))
            .moTa("Kỳ NCKH đầu tiên của hệ thống")
            .trangThai(CycleStatus.CHUAN_BI)
            .build();

        cycleRepo.save(cycle);
        log.info("  ✅ Seeded 1 KyNCKH (status=CHUAN_BI)");
    }

    private void seedSystemConfig() {
        Long cycleId = 1L;

        if (configRepo.existsByCycleIdAndConfigKey(cycleId, "deadline_treo_draft_ngay")) {
            log.info("  ⏭️  System config already seeded");
            return;
        }

        var configs = new Object[][] {
            {"deadline_treo_draft_ngay", "90"},
            {"deadline_treo_bo_sung_ngay", "30"},
            {"deadline_treo_sua_thuyet_minh_ngay", "30"},
            {"deadline_treo_lap_hop_dong_ngay", "30"},
            {"phan_bien_de_xuat_toi_thieu", "2"},
            {"han_chinh_sua_sau_nghiem_thu_ngay", "30"}
        };

        for (var config : configs) {
            var entity = CauHinhHeThong.builder()
                .cycleId(cycleId)
                .configKey((String) config[0])
                .valueStr((String) config[1])
                .updatedBy("system")
                .build();
            configRepo.save(entity);
        }

        log.info("  ✅ Seeded 6 system config keys for cycle #1");
    }

    private void seedDocumentRequirements() {
        Long programId = 1L;

        if (docReqRepo.existsByChuongTrinhIdAndGiaiDoan(programId, DocumentStage.DANG_KY)) {
            log.info("  ⏭️  Document requirements already seeded");
            return;
        }

        // Giai doan DANG_KY
        docReqRepo.save(DocumentRequirementConfig.builder()
            .chuongTrinhId(programId).bieuMauId(1L).giaiDoan(DocumentStage.DANG_KY)
            .isRequired(true).isMultiple(false).thuTuHienThi(1).build());

        docReqRepo.save(DocumentRequirementConfig.builder()
            .chuongTrinhId(programId).bieuMauId(2L).giaiDoan(DocumentStage.DANG_KY)
            .isRequired(true).isMultiple(false).thuTuHienThi(2).build());

        // Giai doan NGHIEM_THU
        docReqRepo.save(DocumentRequirementConfig.builder()
            .chuongTrinhId(programId).bieuMauId(3L).giaiDoan(DocumentStage.NGHIEM_THU)
            .isRequired(true).isMultiple(false).thuTuHienThi(1).build());

        docReqRepo.save(DocumentRequirementConfig.builder()
            .chuongTrinhId(programId).bieuMauId(4L).giaiDoan(DocumentStage.NGHIEM_THU)
            .isRequired(false).isMultiple(false).thuTuHienThi(2).build());

        // Giai doan QUYET_TOAN
        docReqRepo.save(DocumentRequirementConfig.builder()
            .chuongTrinhId(programId).bieuMauId(5L).giaiDoan(DocumentStage.QUYET_TOAN)
            .isRequired(true).isMultiple(false).thuTuHienThi(1).build());

        log.info("  ✅ Seeded document requirements for program #1");
    }
}
