package com.rgms.modules.files.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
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

    private static final long MAX_SIZE = 20 * 1024 * 1024L;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "image/jpeg",
            "image/png"
    );
    private static final Set<String> ALLOWED_LOAI = Set.of(
            "THUYET_MINH",
            "BIEU_MAU",
            "KET_QUA_PB",
            "HOP_DONG"
    );
    private static final Set<String> RESULT_REPORT_LOAI = Set.of("BAO_CAO", "MINH_CHUNG_NT");
    private static final Set<TopicState> ALLOWED_UPLOAD_STATES = Set.of(
            TopicState.DRAFT,
            TopicState.CHO_BO_SUNG_HO_SO,
            TopicState.CHO_CHINH_SUA_THUYET_MINH
    );
    private static final String PDF_TYPE = "application/pdf";

    private final TaiLieuRepository taiLieuRepository;
    private final DeTaiRepository deTaiRepository;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Transactional
    public TaiLieu save(MultipartFile file, Long deTaiId, String loai, Long uploaderId) {
        validateUpload(file, loai);
        DeTai deTai = deTaiRepository.findById(deTaiId)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", deTaiId));
        validateUploadPermission(deTai, uploaderId);

        return store(file, deTaiId, loai, uploaderId);
    }

    @Transactional
    public TaiLieu saveResultReportFile(MultipartFile file, Long deTaiId, String loai, Long uploaderId) {
        validateFileBasics(file);
        if (!RESULT_REPORT_LOAI.contains(loai)) {
            throw new BusinessException("Loại tài liệu báo cáo không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
        DeTai deTai = deTaiRepository.findById(deTaiId)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", deTaiId));
        if (deTai.getStatus() != TopicState.DANG_THUC_HIEN) {
            throw new BusinessException("Chỉ được nộp báo cáo khi đề tài đang thực hiện.", HttpStatus.FORBIDDEN);
        }
        if (deTai.getChuNhiem() == null || !deTai.getChuNhiem().getId().equals(uploaderId)) {
            throw new BusinessException("Chỉ chủ nhiệm đề tài mới được nộp báo cáo.", HttpStatus.FORBIDDEN);
        }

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

        try {
            Files.createDirectories(folderPath);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException("Lỗi khi lưu file.", HttpStatus.INTERNAL_SERVER_ERROR);
        }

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
    public DownloadFile download(Long id) {
        TaiLieu taiLieu = taiLieuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tài liệu", "id", id));
        Path filePath = Paths.get(taiLieu.getFilePath()).toAbsolutePath().normalize();

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("File", "path", taiLieu.getFilePath());
            }

            String probedType = Files.probeContentType(filePath);
            MediaType mediaType = StringUtils.hasText(probedType)
                    ? MediaType.parseMediaType(probedType)
                    : MediaType.APPLICATION_OCTET_STREAM;

            return new DownloadFile(taiLieu, resource, mediaType);
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("File", "path", taiLieu.getFilePath());
        } catch (IOException e) {
            throw new BusinessException("Lỗi khi đọc file.", HttpStatus.INTERNAL_SERVER_ERROR);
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

        try {
            Files.createDirectories(folderPath);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            return targetPath.toString();
        } catch (IOException e) {
            throw new BusinessException("Lỗi khi lưu file scan hợp đồng.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private void validateUpload(MultipartFile file, String loai) {
        validateFileBasics(file);
        if (!ALLOWED_LOAI.contains(loai)) {
            throw new BusinessException("Loại tài liệu không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateFileBasics(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Vui lòng chọn file tải lên.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("File vượt quá giới hạn 20MB.", HttpStatus.BAD_REQUEST);
        }
        if (!ALLOWED_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Định dạng file không được hỗ trợ.", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateContractScan(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Vui lòng chọn file scan hợp đồng.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("File scan hợp đồng vượt quá giới hạn 20MB.", HttpStatus.BAD_REQUEST);
        }
        if (!PDF_TYPE.equals(file.getContentType())) {
            throw new BusinessException("File scan hợp đồng phải là PDF.", HttpStatus.BAD_REQUEST);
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

        // Xóa file vật lý (best-effort)
        try {
            Path filePath = Paths.get(taiLieu.getFilePath()).toAbsolutePath().normalize();
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            log.warn("Không thể xóa file vật lý: {}", taiLieu.getFilePath(), e);
        }

        taiLieuRepository.delete(taiLieu);
    }

    @Getter
    @RequiredArgsConstructor
    public static class DownloadFile {
        private final TaiLieu taiLieu;
        private final Resource resource;
        private final MediaType mediaType;
    }
}
