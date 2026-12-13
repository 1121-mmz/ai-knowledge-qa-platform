package com.dingxirun.kbqa.document;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;

@Component
public class FileStorageService {

    private static final Set<String> ALLOWED_SUFFIXES = Set.of("pdf", "txt", "md");

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.storage.upload-dir}") String uploadDir) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() throws IOException {
        Files.createDirectories(uploadRoot);
    }

    public StoredFile save(MultipartFile file, Long docId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择需要上传的文件");
        }
        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
        String suffix = suffixOf(original);
        if (!ALLOWED_SUFFIXES.contains(suffix)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只支持 pdf、txt、md 文件");
        }
        Path target = uploadRoot.resolve(docId + "." + suffix).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "非法文件名");
        }
        try {
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return new StoredFile(target, suffix, original, file.getSize());
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "保存上传文件失败");
        }
    }

    public void delete(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // The database state is authoritative; a stale file can be cleaned later.
        }
    }

    public Path resolve(Long docId, String suffix) {
        return uploadRoot.resolve(docId + "." + suffix).normalize();
    }

    private String suffixOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1).toLowerCase();
    }

    public record StoredFile(Path path, String suffix, String originalName, long size) {
    }
}
