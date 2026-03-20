package com.codehows.taelimbe.ai.embedding.controller;

import com.codehows.taelimbe.ai.embedding.dto.EmbedFileResponse;
import com.codehows.taelimbe.ai.embedding.entity.EmbedFile;
import com.codehows.taelimbe.ai.embedding.service.EmbedFileService;
import com.codehows.taelimbe.ai.embedding.service.EmbeddingService;
import com.codehows.taelimbe.common.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/embeddings/files")
public class EmbedFileController {

    private final EmbedFileService embedFileService;
    private final EmbeddingService embeddingService;
    private final FileService fileService;

    @GetMapping
    public Page<EmbedFileResponse> getFiles(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return embedFileService.getFiles(pageable);
    }

    @PostMapping
    public EmbedFileResponse upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("embedKey") String embedKey
    ) throws IOException {
        return embedFileService.uploadAndEmbed(file, embedKey);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFile(@PathVariable Long id) {
        embedFileService.deleteFile(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long id) {
        EmbedFile file = embedFileService.getFileById(id);

        Path path = fileService.resolvePath(file.getStoredName());

        // Path Traversal 방어: 정규화된 경로가 업로드 디렉토리 내부인지 검증
        if (!path.startsWith(fileService.getUploadDir())) {
            return ResponseEntity.badRequest().build();
        }

        if (!Files.exists(path)) {
            return ResponseEntity.notFound().build();
        }

        try {
            Resource resource = new UrlResource(path.toUri());
            String contentType = Files.probeContentType(path);
            if (contentType == null) contentType = "application/octet-stream";

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + UriUtils.encode(file.getOriginalName(), "UTF-8") + "\"")
                    .body(resource);

        } catch (MalformedURLException e) {
            return ResponseEntity.internalServerError().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
