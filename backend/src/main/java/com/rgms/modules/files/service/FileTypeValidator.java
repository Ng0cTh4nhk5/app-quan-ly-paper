package com.rgms.modules.files.service;

import com.rgms.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Kiểm tra file tải lên theo NFR §6: whitelist đuôi PDF, DOCX, XLSX, JPG, PNG + kiểm nội dung thật
 * (magic bytes). Không tin Content-Type do trình duyệt gửi lên.
 */
public final class FileTypeValidator {

    public static final long MAX_SIZE = 20L * 1024 * 1024;

    private static final byte[] PDF = {'%', 'P', 'D', 'F'};
    private static final byte[] ZIP = {'P', 'K', 3, 4};               // docx / xlsx (OOXML)
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private static final Map<String, byte[]> SIGNATURE = Map.of(
            "pdf", PDF, "docx", ZIP, "xlsx", ZIP, "jpg", JPG, "jpeg", JPG, "png", PNG);

    private static final Map<String, String> MEDIA_TYPE = Map.of(
            "pdf", MediaType.APPLICATION_PDF_VALUE,
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "jpg", MediaType.IMAGE_JPEG_VALUE,
            "jpeg", MediaType.IMAGE_JPEG_VALUE,
            "png", MediaType.IMAGE_PNG_VALUE);

    private FileTypeValidator() {
    }

    /**
     * @param allowedExtensions đuôi được phép (chữ thường, không dấu chấm), tập con của pdf/docx/xlsx/jpg/jpeg/png
     * @return đuôi file đã chuẩn hoá chữ thường
     */
    public static String validate(MultipartFile file, Set<String> allowedExtensions) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Vui lòng chọn file tải lên.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("File vượt quá giới hạn 20MB.", HttpStatus.BAD_REQUEST);
        }
        String ext = extensionOf(file.getOriginalFilename());
        if (ext == null || !allowedExtensions.contains(ext) || !SIGNATURE.containsKey(ext)) {
            throw new BusinessException("Định dạng file không được hỗ trợ. Chỉ chấp nhận: "
                    + String.join(", ", allowedExtensions.stream().sorted().toList()) + ".",
                    HttpStatus.BAD_REQUEST);
        }
        if (!startsWith(file, SIGNATURE.get(ext))) {
            throw new BusinessException("Nội dung file không khớp với định dạng ." + ext + ".",
                    HttpStatus.BAD_REQUEST);
        }
        return ext;
    }

    public static String mediaTypeOf(String ext) {
        return MEDIA_TYPE.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM_VALUE);
    }

    public static String extensionOf(String filename) {
        if (filename == null) return null;
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return null;
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(MultipartFile file, byte[] signature) {
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(signature.length);
            return Arrays.equals(head, signature);
        } catch (IOException e) {
            throw new BusinessException("Không đọc được file tải lên.", HttpStatus.BAD_REQUEST);
        }
    }
}
