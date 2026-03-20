package com.codehows.taelimbe.qna.repository;

import com.codehows.taelimbe.ai.embedding.constant.QnaStatus;
import com.codehows.taelimbe.qna.entity.Qna;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface QnaRepository extends JpaRepository<Qna, Long> {

    // [쿼리메서드] ID로 활성 Q&A 단건 조회 (소프트 삭제 제외)
    Optional<Qna> findByIdAndDeletedAtIsNull(Long id);

    // [쿼리메서드] 전체 활성 Q&A 최신순 페이징 조회
    Page<Qna> findByDeletedAtIsNullOrderByCreatedAtDesc(Pageable pageable);

    // [쿼리메서드] 처리/미처리 상태별 활성 Q&A 최신순 페이징 조회
    Page<Qna> findByResolvedAndDeletedAtIsNullOrderByCreatedAtDesc(
            boolean resolved,
            Pageable pageable
    );

    // [쿼리메서드] 관리자용 처리 완료 + status 필터 Q&A 페이징 조회
    Page<Qna> findByResolvedAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
            boolean resolved, QnaStatus status, Pageable pageable);

    // [쿼리메서드] 특정 사용자 전체 활성 Q&A 최신순 페이징 조회
    Page<Qna> findByUser_IdAndDeletedAtIsNullOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    // [쿼리메서드] 특정 사용자 처리/미처리 상태별 활성 Q&A 최신순 페이징 조회
    Page<Qna> findByUser_IdAndResolvedAndDeletedAtIsNullOrderByCreatedAtDesc(
            Long userId,
            boolean resolved,
            Pageable pageable
    );

    // [쿼리메서드] 사용자용 처리 완료 + status 필터 Q&A 페이징 조회
    Page<Qna> findByUser_IdAndResolvedAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
            Long userId, boolean resolved, QnaStatus status, Pageable pageable);

    // [JPQL] 관리자용 처리 완료 + 챗봇 미적용 Q&A 페이징 조회 — status IS NULL OR status <> 'APPLIED'
    @Query("SELECT q FROM Qna q WHERE q.resolved = true AND q.deletedAt IS NULL " +
           "AND (q.status IS NULL OR q.status <> 'APPLIED') ORDER BY q.createdAt DESC")
    Page<Qna> findResolvedNotApplied(Pageable pageable);

    // [JPQL] 사용자용 처리 완료 + 챗봇 미적용 Q&A 페이징 조회 — status IS NULL OR status <> 'APPLIED'
    @Query("SELECT q FROM Qna q WHERE q.user.id = :userId AND q.resolved = true " +
           "AND q.deletedAt IS NULL AND (q.status IS NULL OR q.status <> 'APPLIED') " +
           "ORDER BY q.createdAt DESC")
    Page<Qna> findResolvedNotAppliedByUser(@Param("userId") Long userId, Pageable pageable);

    // [쿼리메서드] 소프트 삭제된 Q&A 최신 삭제순 페이징 조회
    Page<Qna> findByDeletedAtIsNotNullOrderByDeletedAtDesc(Pageable pageable);
}
