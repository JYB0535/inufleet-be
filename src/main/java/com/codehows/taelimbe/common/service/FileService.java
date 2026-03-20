package com.codehows.taelimbe.common.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class FileService {
    private final Path uploadDir;

    public FileService(@Value("${embedding.upload.dir:./uploads}") String uploadDirPath) {
        this.uploadDir = Paths.get(uploadDirPath).toAbsolutePath().normalize();
    }

    /** 업로드 디렉토리 루트 (Path Traversal 검증에 사용) */
    public Path getUploadDir() { return uploadDir; }

    /** MultipartFile을 storedName으로 저장하고 저장된 Path 반환 */
    public Path save(MultipartFile file, String storedName) throws IOException {
        if (!Files.exists(uploadDir)) Files.createDirectories(uploadDir);
        Path filePath = uploadDir.resolve(storedName);
        try {
            file.transferTo(filePath);
        } catch (IOException e) {
            try { Files.deleteIfExists(filePath); } catch (IOException deleteEx) { e.addSuppressed(deleteEx); }
            throw e;
        }
        return filePath;
    }

    /** 파일 삭제. IOException 발생 시 RuntimeException으로 래핑 */
    public void delete(Path filePath) {
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            throw new RuntimeException("파일 삭제 실패: " + filePath, e);
        }
    }

    /** storedName → uploadDir 기준 절대 경로 (normalize 포함) */
    public Path resolvePath(String storedName) {
        return uploadDir.resolve(storedName).normalize();
    }
}
