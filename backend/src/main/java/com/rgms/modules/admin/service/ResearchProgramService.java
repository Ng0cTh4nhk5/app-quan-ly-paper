package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.mapper.ResearchProgramMapper;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service: ResearchProgramService
 * Spec Ref: F-AD-01, admin.yaml
 *
 * Guard: soft delete when program has topics
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ResearchProgramService {

    private final ResearchProgramRepository programRepo;
    private final DeTaiRepository topicRepo;
    private final ResearchProgramMapper mapper;
    private final AuditLogWriter audit;

    public List<ResearchProgramResponse> listPrograms(ResearchProgramStatus status) {
        List<ResearchProgram> programs;

        if (status != null) {
            programs = programRepo.findByStatus(status);
        } else {
            programs = programRepo.findAll();
        }

        return programs.stream()
            .map(mapper::toResponse)
            .collect(Collectors.toList());
    }

    @Transactional
    public ResearchProgramResponse createProgram(CreateResearchProgramRequest request) {
        // Guard: mã chương trình không được trùng
        if (programRepo.existsByMaChuongTrinh(request.getMaChuongTrinh())) {
            throw new BusinessException("DUPLICATE_PROGRAM_CODE",
                "Mã chương trình này đã tồn tại trong hệ thống.");
        }

        var program = mapper.toEntity(request);
        var saved = programRepo.save(program);

        log.info("✅ Created research program: id={}, code={}",
            saved.getId(), saved.getMaChuongTrinh());
        audit.writeSystem("TAO_CHUONG_TRINH", AuditLogWriter.INFO, programMeta(saved));

        return mapper.toResponse(saved);
    }

    @Transactional
    public ResearchProgramResponse updateProgram(Long id, CreateResearchProgramRequest request) {
        var program = programRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương trình NCKH"));

        // Check duplicate code if changed
        if (!program.getMaChuongTrinh().equals(request.getMaChuongTrinh())) {
            if (programRepo.existsByMaChuongTrinh(request.getMaChuongTrinh())) {
                throw new BusinessException("DUPLICATE_PROGRAM_CODE",
                    "Mã chương trình này đã tồn tại trong hệ thống.");
            }
        }

        program.setMaChuongTrinh(request.getMaChuongTrinh());
        program.setTenChuongTrinh(request.getTenChuongTrinh());
        program.setCapQuanLy(request.getCapQuanLy());
        program.setStatus(request.getStatus() != null ? request.getStatus() : ResearchProgramStatus.ACTIVE);

        var updated = programRepo.save(program);

        log.info("✅ Updated research program: id={}", id);
        audit.writeSystem("CAP_NHAT_CHUONG_TRINH", AuditLogWriter.INFO, programMeta(updated));

        return mapper.toResponse(updated);
    }

    @Transactional
    public void deleteProgram(Long id) {
        var program = programRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương trình NCKH"));

        // F-AD-01 GUARD-2: không xóa chương trình đã có đề tài (de_tai.chuong_trinh_id — V024).
        // Không tự đổi trạng thái: người dùng tự chuyển sang 'Ngưng hoạt động'.
        if (programRepo.hasTopics(id)) {
            throw new BusinessException("PROGRAM_HAS_TOPICS",
                "Không thể xóa chương trình đã có đề tài đăng ký. " +
                "Vui lòng chuyển trạng thái sang 'Ngưng hoạt động'.",
                HttpStatus.CONFLICT);
        }

        // Hard delete if no topics
        programRepo.deleteById(id);
        audit.writeSystem("XOA_CHUONG_TRINH", AuditLogWriter.WARNING, programMeta(program));

        log.info("✅ Deleted research program: id={}", id);
    }

    private static java.util.Map<String, Object> programMeta(ResearchProgram p) {
        return AuditLogWriter.meta("chuongTrinhId", p.getId(), "maChuongTrinh", p.getMaChuongTrinh(),
            "tenChuongTrinh", p.getTenChuongTrinh(), "trangThai", p.getStatus() == null ? null : p.getStatus().name());
    }
}
