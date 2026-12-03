package com.rgms.modules.files.service;

import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.shared.security.CustomUserDetails;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.detai.entity.DeTai;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.shared.enums.TopicState;
import com.rgms.modules.files.entity.TaiLieu;
import com.rgms.modules.files.repo.TaiLieuRepository;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID; // UUID.randomUUID() — chỉ dùng để tạo tên file vật lý, không phải DB ID

@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    /** NFR §6 — whitelist đuôi file. */
    static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "xlsx", "jpg", "jpeg", "png");
    /**
     * Loại tài liệu cố định của hệ thống. Ngoài ra `loai` được phép là mã biểu mẫu trong kho
     * (bieu_mau_templates.ma_bieu_mau) — HoSoHopLeGuard khớp loai_file với mã biểu mẫu theo
     * Quy định hồ sơ (F-AD-03 BR-01).
     */
    private static final Set<String> ALLOWED_LOAI = Set.of(
            "THUYET_MINH",
            "BIEU_MAU",
            "KET_QUA_PB",
            "HOP_DONG"
    );
    private static final Set<TopicState> ALLOWED_UPLOAD_STATES = Set.of(
            TopicState.DRAFT,
            TopicState.CHO_BO_SUNG_HO_SO,
            TopicState.CHO_CHINH_SUA_THUYET_MINH
    );

    private final TaiLieuRepository taiLieuRepository;
    private final DeTaiRepository deTaiRepository;
    private final BieuMauTemplateRepository bieuMauTemplateRepository;
    private final TopicAccessPolicy topicAccessPolicy;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    /** Loại tài liệu báo cáo kết quả (F-GV-12) — chỉ nộp qua ResultReportService, không qua upload chung. */
    public static final String LOAI_BAO_CAO = "BAO_CAO";
    public static final String LOAI_MINH_CHUNG_NT = "MINH_CHUNG_NT";

    @Transactional
    public TaiLieu save(MultipartFile file, Long deTaiId, String loai, Long uploaderId) {
        validateUpload(file, loai);
        DeTai deTai = deTaiRepository.findById(deTaiId)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", deTaiId));
        validateUploadPermission(deTai, uploaderId);
        return store(file, deTaiId, loai, uploaderId);
    }

    /**
     * Lưu tệp báo cáo kết quả / minh chứng nghiệm thu (F-GV-12). Quyền (chủ nhiệm) và trạng thái
     * (Dang_Thuc_Hien) do ResultReportService kiểm trước khi gọi.
     */
    @Transactional
    public TaiLieu saveResultFile(MultipartFile file, Long deTaiId, String loai, Long uploaderId) {
        if (!LOAI_BAO_CAO.equals(loai) && !LOAI_MINH_CHUNG_NT.equals(loai)) {
            throw new BusinessException("Loại tài liệu không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
        FileTypeValidator.validate(file, ALLOWED_EXTENSIONS);
        return store(file, deTaiId, loai, uploaderId);
    }

    private TaiLieu store(MultipartFile file, Long deTaiId, String loai, Long uploaderId) {
        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String storedFilename = UUID.randomUUID() + "_" + originalFilename;
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path folderPath = uploadPath.resolve("de-tai").resolve(String.valueOf(deTaiId)).normalize();
        Path targetPath = folderPath.resolve(storedFilename).normalize();

        if (!targetPath.startsWith(folderPath)) {
            throw new BusinessException("Đường dẫn file không hợp lệ.", HttpStatus.BAD_REQUEST);
        }

        writeFile(file, folderPath, targetPath, "Lỗi khi lưu file.");
        deleteFileOnRollback(targetPath);

        int nextVersion = taiLieuRepository.findFirstByDeTaiIdAndLoaiFileOrderByPhienBanDesc(deTaiId, loai)
                .map(TaiLieu::getPhienBan)
                .map(current -> current + 1)
                .orElse(1);

        TaiLieu taiLieu = TaiLieu.builder()
                .deTaiId(deTaiId)
                .tenFile(originalFilename)
                .loaiFile(loai)
                .filePath(targetPath.toString())
                .phienBan(nextVersion)
                .uploadedBy(uploaderId)
                .build();

        return taiLieuRepository.save(taiLieu);
    }

    @Transactional(readOnly = true)
    public DownloadFile download(Long id, CustomUserDetails user) {
        TaiLieu taiLieu = taiLieuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tài liệu", "id", id));
        DeTai deTai = deTaiRepository.findById(taiLieu.getDeTaiId())
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", taiLieu.getDeTaiId()));
        topicAccessPolicy.requireView(deTai, user);
        Path filePath = Paths.get(taiLieu.getFilePath()).toAbsolutePath().normalize();

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("File", "path", taiLieu.getFilePath());
            }

            MediaType mediaType = MediaType.parseMediaType(
                    FileTypeValidator.mediaTypeOf(FileTypeValidator.extensionOf(taiLieu.getTenFile())));

            return new DownloadFile(taiLieu, resource, mediaType);
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("File", "path", taiLieu.getFilePath());
        }
    }

    public String saveContractScan(MultipartFile file, Long deTaiId) {
        validateContractScan(file);

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String storedFilename = UUID.randomUUID() + "_" + originalFilename;
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path folderPath = uploadPath.resolve("hop-dong").resolve(String.valueOf(deTaiId)).normalize();
        Path targetPath = folderPath.resolve(storedFilename).normalize();

        if (!targetPath.startsWith(folderPath)) {
            throw new BusinessException("Đường dẫn file không hợp lệ.", HttpStatus.BAD_REQUEST);
        }

        writeFile(file, folderPath, targetPath, "Lỗi khi lưu file scan hợp đồng.");
        deleteFileOnRollback(targetPath);
        return targetPath.toString();
    }

    private void validateUpload(MultipartFile file, String loai) {
        FileTypeValidator.validate(file, ALLOWED_EXTENSIONS);
        if (loai == null || (!ALLOWED_LOAI.contains(loai) && !bieuMauTemplateRepository.existsByMaBieuMau(loai))) {
            throw new BusinessException("Loại tài liệu không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateContractScan(MultipartFile file) {
        FileTypeValidator.validate(file, Set.of("pdf"));
    }

    private void writeFile(MultipartFile file, Path folderPath, Path targetPath, String errorMessage) {
        try {
            Files.createDirectories(folderPath);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException(errorMessage, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /** File ghi ra đĩa trước khi transaction commit → nếu rollback thì xoá để đĩa và DB không lệch nhau. */
    private void deleteFileOnRollback(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) deleteQuietly(path);
            }
        });
    }

    /** Chỉ xoá file vật lý sau khi xoá bản ghi DB đã commit. */
    private void deleteFileAfterCommit(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(path);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(path);
            }
        });
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Không thể xóa file vật lý: {}", path, e);
        }
    }

    private void validateUploadPermission(DeTai deTai, Long uploaderId) {
        if (deTai.getChuNhiem() == null || !deTai.getChuNhiem().getId().equals(uploaderId)) {
            throw new BusinessException("Bạn không có quyền upload file cho đề tài này.", HttpStatus.FORBIDDEN);
        }
        if (!ALLOWED_UPLOAD_STATES.contains(deTai.getStatus())) {
            throw new BusinessException(
                    "Không thể upload file ở trạng thái " + deTai.getStatus() + ".",
                    HttpStatus.CONFLICT);
        }
    }

    private String sanitizeFilename(String originalFilename) {
        String cleaned = StringUtils.cleanPath(originalFilename == null ? "file" : originalFilename);
        cleaned = cleaned.replace("\\", "_").replace("/", "_");
        if (!StringUtils.hasText(cleaned) || cleaned.contains("..")) {
            throw new BusinessException("Tên file không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
        return cleaned;
    }

    @Transactional
    public void xoaTaiLieu(Long taiLieuId, Long userId) {
        TaiLieu taiLieu = taiLieuRepository.findById(taiLieuId)
                .orElseThrow(() -> new ResourceNotFoundException("Tài liệu", "id", taiLieuId));
        DeTai deTai = deTaiRepository.findById(taiLieu.getDeTaiId())
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", taiLieu.getDeTaiId()));

        // Guard: chỉ chủ nhiệm mới được xóa
        if (deTai.getChuNhiem() == null || !deTai.getChuNhiem().getId().equals(userId)) {
            throw new BusinessException("Bạn không có quyền xóa tài liệu này.", HttpStatus.FORBIDDEN);
        }
        // Guard: chỉ xóa khi DRAFT
        if (deTai.getStatus() != TopicState.DRAFT) {
            throw new BusinessException(
                    "Không thể xóa tài liệu ở trạng thái " + deTai.getStatus() + ".",
                    HttpStatus.CONFLICT);
        }

        taiLieuRepository.delete(taiLieu);
        deleteFileAfterCommit(Paths.get(taiLieu.getFilePath()).toAbsolutePath().normalize());
    }

    @Getter
    @RequiredArgsConstructor
    public static class DownloadFile {
        private final TaiLieu taiLieu;
        private final Resource resource;
        private final MediaType mediaType;
    }
}
