package com.codehows.taelimbe.ai.report.repository;

import com.codehows.taelimbe.ai.report.entity.AiReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiReportRepository extends JpaRepository<AiReport, Long> {

    /* =========== Entity 기반 조회 (AiReportService에서 사용) =========== */

    // [JPQL/JOIN] 본인 작성 보고서 조회 — User JOIN FETCH (N+1 방지), 최신순
    @Query("SELECT a FROM AiReport a JOIN FETCH a.user WHERE a.user.id = :userId ORDER BY a.createdAt DESC")
    List<AiReport> findAllByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    // [쿼리메서드] 대화 ID로 AI 보고서 단건 조회
    Optional<AiReport> findByConversationId(String conversationId);

    /* =========== Raw Report 조회 =========== */

    // [JPQL] rawReport 필드 프로젝션 조회 — 대용량 필드 선택적 로딩
    @Query("SELECT a.rawReport as rawReport FROM AiReport a WHERE a.aiReportId = :reportId")
    Optional<RawReportProjection> findRawReportById(@Param("reportId") Long reportId);
}
