package com.rgms.modules.admin.service;

import com.rgms.modules.files.service.FileTypeValidator;
import java.util.Set;
import java.util.regex.Pattern;
import com.rgms.exception.BusinessException;
import com.rgms.modules.admin.dto.TemplateResponse;
import com.rgms.modules.admin.entity.BieuMauTemplate;
import com.rgms.modules.admin.mapper.TemplateMapper;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.auditlog.service.AuditLogWriter;
import com.rgms.shared.util.TxFiles;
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
    private final AuditLogWriter audit;

    /** Thư mục gốc upload dùng chung (E5: bỏ key riêng file.upload.templates-dir). */
    @Value("${app.upload.dir:./uploads}")
    private String uploadRoot;

    /** GĐ 0.1 GUARD-1 ∩ NFR §6 (whitelist toàn hệ thống không có .doc/.xls). */
    private static final Set<String> ALLOWED_TYPES = Set.of("docx", "xlsx", "pdf");
    /** Mã biểu mẫu dùng làm loai_file và một phần tên file lưu trữ → chỉ cho ký tự an toàn. */
    private static final Pattern MA_BIEU_MAU = Pattern.compile("^[A-Z0-9_]{2,50}$");

    public List<TemplateResponse> listTemplates() {
        return templateRepo.findAll().stream()
            .map(mapper::toResponse)
            .collect(Collectors.toList());
    }

    /** Kho biểu mẫu cho người dùng (UC-002): mỗi mã biểu mẫu chỉ lấy phiên bản mới nhất. */
    public List<TemplateResponse> listLatestTemplates() {
        return templateRepo.findAll().stream()
            .collect(Collectors.toMap(BieuMauTemplate::getMaBieuMau, t -> t,
                (a, b) -> a.getVersion() >= b.getVersion() ? a : b))
            .values().stream()
            .sorted(java.util.Comparator.comparing(BieuMauTemplate::getMaBieuMau))
            .map(mapper::toResponse)
            .collect(Collectors.toList());
    }

    /** Tải tệp biểu mẫu. Tệp lưu dưới {app.upload.dir}/templates, DB giữ đường dẫn ảo /storage/templates/{tên}. */
    public TemplateFile download(Long id) {
        BieuMauTemplate t = templateRepo.findById(id)
            .orElseThrow(() -> new BusinessException("TEMPLATE_NOT_FOUND", "Không tìm thấy biểu mẫu #" + id + ".",
                org.springframework.http.HttpStatus.NOT_FOUND));
        String url = t.getFileUrl() == null ? "" : t.getFileUrl();
        String name = url.substring(url.lastIndexOf('/') + 1);
        Path dir = templatesDir();
        Path file = dir.resolve(name).normalize();
        if (name.isBlank() || !file.startsWith(dir) || !Files.isRegularFile(file)) {
            throw new BusinessException("TEMPLATE_FILE_MISSING",
                "Tệp của biểu mẫu " + t.getMaBieuMau() + " chưa được tải lên hệ thống.",
                org.springframework.http.HttpStatus.NOT_FOUND);
        }
        String downloadName = t.getMaBieuMau() + "-v" + t.getVersion() + "." + t.getLoaiFile();
        return new TemplateFile(new org.springframework.core.io.FileSystemResource(file), downloadName,
            FileTypeValidator.mediaTypeOf(t.getLoaiFile()));
    }

    public record TemplateFile(org.springframework.core.io.Resource resource, String fileName, String mediaType) {}

    private Path templatesDir() {
        return Paths.get(uploadRoot).toAbsolutePath().normalize().resolve("templates");
    }

    @Transactional
    public TemplateResponse uploadTemplate(
        String maBieuMau,
        String tenBieuMau,
        String moTa,
        MultipartFile file,
        String uploadedBy
    ) {
        // Guard 1: mã biểu mẫu an toàn (dùng trong tên file và làm loai_file của tài liệu)
        if (maBieuMau == null || !MA_BIEU_MAU.matcher(maBieuMau.trim()).matches()) {
            throw new BusinessException("INVALID_TEMPLATE_CODE",
                "Mã biểu mẫu chỉ gồm chữ in hoa, số, dấu gạch dưới (2–50 ký tự).");
        }
        maBieuMau = maBieuMau.trim();

        // Guard 2: định dạng (đuôi + nội dung thật) và dung lượng
        String fileExtension = FileTypeValidator.validate(file, ALLOWED_TYPES);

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
        audit.writeSystem("UPLOAD_TEMPLATE", AuditLogWriter.INFO, AuditLogWriter.meta(
            "bieuMauId", saved.getId(), "maBieuMau", saved.getMaBieuMau(), "version", saved.getVersion()));

        log.info("✅ Uploaded template: id={}, code={}, version={}",
            saved.getId(), saved.getMaBieuMau(), saved.getVersion());

        return mapper.toResponse(saved);
    }

    private String saveFile(MultipartFile file, String maBieuMau, Integer version, String extension) {
        try {
            // Create upload directory if not exists
            Path uploadPath = templatesDir();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // Generate unique filename: {code}-v{version}-{uuid}.{ext}
            String uniqueFilename = String.format("%s-v%d-%s.%s",
                maBieuMau, version, UUID.randomUUID().toString().substring(0, 8), extension);

            Path filePath = uploadPath.resolve(uniqueFilename);
            Files.copy(file.getInputStream(), filePath);
            TxFiles.deleteOnRollback(filePath);

            // Return relative path for DB storage
            return "/storage/templates/" + uniqueFilename;

        } catch (IOException e) {
            log.error("❌ Failed to save file: {}", e.getMessage());
            throw new BusinessException("FILE_UPLOAD_FAILED",
                "Không thể lưu file. Vui lòng thử lại.");
        }
    }

}
