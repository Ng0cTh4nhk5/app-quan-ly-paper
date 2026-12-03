package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.modules.admin.dto.CreateDocumentRequirementRequest;
import com.rgms.modules.admin.dto.DocumentRequirementResponse;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.mapper.DocumentRequirementMapper;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.DocumentRequirementConfigRepository;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service: DocumentRequirementService
 * Spec Ref: F-AD-03, admin.yaml
 *
 * Guard: không trùng biểu mẫu trong cùng giai đoạn + program
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentRequirementService {

    private final DocumentRequirementConfigRepository docReqRepo;
    private final ResearchProgramRepository programRepo;
    private final BieuMauTemplateRepository templateRepo;
    private final DocumentRequirementMapper mapper;
    private final AuditLogWriter audit;

    public List<DocumentRequirementResponse> listRequirements(Long programId) {
        // Verify program exists
        if (!programRepo.existsById(programId)) {
            throw new ResourceNotFoundException("Không tìm thấy chương trình NCKH");
        }

        var requirements = docReqRepo.findByChuongTrinhIdOrderByGiaiDoanAscThuTuHienThiAsc(programId);

        // Lấy tên biểu mẫu một lần cho cả danh sách (tránh N+1 query)
        var templateNames = templateRepo.findAllById(requirements.stream()
                .map(DocumentRequirementConfig::getBieuMauId).distinct().toList())
            .stream()
            .collect(Collectors.toMap(t -> t.getId(), t -> t.getTenBieuMau()));

        return requirements.stream()
            .map(req -> mapper.toResponse(req, templateNames.get(req.getBieuMauId())))
            .collect(Collectors.toList());
    }

    @Transactional
    public DocumentRequirementResponse createRequirement(
        Long programId,
        CreateDocumentRequirementRequest request
    ) {
        // Verify program exists
        if (!programRepo.existsById(programId)) {
            throw new ResourceNotFoundException("Không tìm thấy chương trình NCKH");
        }

        // Verify template exists
        var template = templateRepo.findById(request.getBieuMauId())
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy biểu mẫu"));

        // Guard: không trùng biểu mẫu trong cùng giai đoạn
        if (docReqRepo.existsByChuongTrinhIdAndBieuMauIdAndGiaiDoan(
            programId, request.getBieuMauId(), request.getGiaiDoan()
        )) {
            throw new BusinessException("DUPLICATE_DOCUMENT_REQUIREMENT",
                "Biểu mẫu này đã được quy định trong giai đoạn hiện tại.");
        }

        var config = DocumentRequirementConfig.builder()
            .chuongTrinhId(programId)
            .bieuMauId(request.getBieuMauId())
            .giaiDoan(request.getGiaiDoan())
            .isRequired(request.getIsRequired())
            .isMultiple(request.getIsMultiple() != null ? request.getIsMultiple() : false)
            .thuTuHienThi(request.getThuTuHienThi() != null ? request.getThuTuHienThi() : 0)
            .build();

        var saved = docReqRepo.save(config);

        log.info("✅ Created document requirement: programId={}, templateId={}, stage={}",
            programId, request.getBieuMauId(), request.getGiaiDoan());
        audit.writeSystem("TAO_QUY_DINH_HO_SO", AuditLogWriter.INFO, requirementMeta(saved, template.getMaBieuMau()));

        return mapper.toResponse(saved, template.getTenBieuMau());
    }

    /** F-AD-03: Xoá một quy định hồ sơ khỏi chương trình. */
    @Transactional
    public void deleteRequirement(Long programId, Long requirementId) {
        var config = docReqRepo.findById(requirementId)
            .filter(c -> c.getChuongTrinhId().equals(programId))
            .orElseThrow(() -> new ResourceNotFoundException(
                "Không tìm thấy quy định hồ sơ trong chương trình NCKH này"));

        docReqRepo.delete(config);
        audit.writeSystem("XOA_QUY_DINH_HO_SO", AuditLogWriter.WARNING, requirementMeta(config,
            templateRepo.findById(config.getBieuMauId()).map(t -> t.getMaBieuMau()).orElse(null)));

        log.info("Deleted document requirement: programId={}, requirementId={}",
            programId, requirementId);
    }

    private static java.util.Map<String, Object> requirementMeta(DocumentRequirementConfig c, String maBieuMau) {
        return AuditLogWriter.meta("quyDinhId", c.getId(), "chuongTrinhId", c.getChuongTrinhId(),
            "maBieuMau", maBieuMau, "giaiDoan", c.getGiaiDoan() == null ? null : c.getGiaiDoan().toString(),
            "batBuoc", c.getIsRequired());
    }
}
