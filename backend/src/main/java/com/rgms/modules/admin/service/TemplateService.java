package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.admin.dto.TemplateResponse;
import com.rgms.modules.admin.entity.BieuMauTemplate;
import com.rgms.modules.admin.mapper.TemplateMapper;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service: TemplateService
 * Spec Ref: F-AD-02, admin.yaml
 *
 * Supports versioning: upload same maBieuMau -> keep old file, increment version
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TemplateService {

    private final BieuMauTemplateRepository templateRepo;
    private final TemplateMapper mapper;

    @Value("${file.upload.templates-dir:./uploads/templates}")
    private String uploadDir;

    private static final List<String> ALLOWED_TYPES = Arrays.asList("docx", "doc", "xlsx", "xls", "pdf");
    private static final long MAX_FILE_SIZE = 20 * 1024 * 1024; // 20MB

    public List<TemplateResponse> listTemplates() {
        return templateRepo.findAll().stream()
            .map(mapper::toResponse)
            .collect(Collectors.toList());
    }

    @Transactional
    public TemplateResponse uploadTemplate(
        String maBieuMau,
        String tenBieuMau,
        String moTa,
        MultipartFile file,
        String uploadedBy
    ) {
        // Guard 1: Validate file type
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isEmpty()) {
            throw new BusinessException("INVALID_FILE", "Tên file không hợp lệ");
        }

        String fileExtension = getFileExtension(originalFilename);
        if (!ALLOWED_TYPES.contains(fileExtension.toLowerCase())) {
            throw new BusinessException("INVALID_FILE_FORMAT",
                "Định dạng tệp không được hỗ trợ. Chỉ chấp nhận .docx, .doc, .xlsx, .xls, .pdf.");
        }

        // Guard 2: Validate file size
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException("FILE_TOO_LARGE",
                "Kích thước file vượt quá 20MB");
        }

        // Check if template code exists -> versioning
        Integer nextVersion = 1;
        if (templateRepo.existsByMaBieuMau(maBieuMau)) {
            nextVersion = templateRepo.findMaxVersionByMaBieuMau(maBieuMau)
                .orElse(0) + 1;
            log.info("📦 Template {} exists, incrementing version to {}", maBieuMau, nextVersion);
        }

        // Save file to storage
        String savedFilePath = saveFile(file, maBieuMau, nextVersion, fileExtension);

        // Save metadata to DB
        var template = BieuMauTemplate.builder()
            .maBieuMau(maBieuMau)
            .tenBieuMau(tenBieuMau)
            .moTa(moTa)
            .fileUrl(savedFilePath)
            .loaiFile(fileExtension)
            .version(nextVersion)
            .uploadedBy(uploadedBy)
            .build();

        var saved = templateRepo.save(template);

        log.info("✅ Uploaded template: id={}, code={}, version={}",
            saved.getId(), saved.getMaBieuMau(), saved.getVersion());

        return mapper.toResponse(saved);
    }

    private String saveFile(MultipartFile file, String maBieuMau, Integer version, String extension) {
        try {
            // Create upload directory if not exists
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // Generate unique filename: {code}-v{version}-{uuid}.{ext}
            String uniqueFilename = String.format("%s-v%d-%s.%s",
                maBieuMau, version, UUID.randomUUID().toString().substring(0, 8), extension);

            Path filePath = uploadPath.resolve(uniqueFilename);
            Files.copy(file.getInputStream(), filePath);

            // Return relative path for DB storage
            return "/storage/templates/" + uniqueFilename;

        } catch (IOException e) {
            log.error("❌ Failed to save file: {}", e.getMessage());
            throw new BusinessException("FILE_UPLOAD_FAILED",
                "Không thể lưu file. Vui lòng thử lại.");
        }
    }

    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1) {
            return "";
        }
        return filename.substring(lastDotIndex + 1);
    }
}
