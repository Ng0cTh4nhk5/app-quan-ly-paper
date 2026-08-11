package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.mapper.ResearchProgramMapper;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import lombok.RequiredArgsConstructor;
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

        return mapper.toResponse(updated);
    }

    @Transactional
    public void deleteProgram(Long id) {
        var program = programRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương trình NCKH"));

        // Guard: soft delete if program has topics
        // NOTE: Assuming de_tai has chuong_trinh_id column (will be added in future migration)
        // For now, skip this check until topics are linked to programs
        boolean hasTopics = false; // topicRepo.existsByChuongTrinhId(id);

        if (hasTopics) {
            // Soft delete: set INACTIVE
            program.setStatus(ResearchProgramStatus.INACTIVE);
            programRepo.save(program);

            log.info("⚠️  Soft deleted research program (has topics): id={}", id);

            throw new BusinessException("PROGRAM_HAS_TOPICS",
                "Không thể xóa chương trình đã có đề tài đăng ký. " +
                "Đã chuyển trạng thái sang 'Ngưng hoạt động'.");
        }

        // Hard delete if no topics
        programRepo.deleteById(id);

        log.info("✅ Deleted research program: id={}", id);
    }
}
