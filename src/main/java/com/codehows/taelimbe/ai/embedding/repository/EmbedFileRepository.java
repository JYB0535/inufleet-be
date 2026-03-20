package com.codehows.taelimbe.ai.embedding.repository;

import com.codehows.taelimbe.ai.embedding.entity.EmbedFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface EmbedFileRepository extends JpaRepository<EmbedFile, Long> {

    // [쿼리메서드] 원본 파일명 중복 존재 확인
    boolean existsByOriginalName(String originalName);

    // [JPQL] 임베딩 완료 파일의 embedKey 집합 조회 — 삭제 스케줄러에서 사용
    @Query("SELECT f.embedKey FROM EmbedFile f WHERE f.embedKey IS NOT NULL")
    Set<String> findAllEmbedKeys();
}
