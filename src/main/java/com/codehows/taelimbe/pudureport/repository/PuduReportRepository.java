package com.codehows.taelimbe.pudureport.repository;

import com.codehows.taelimbe.pudureport.dto.stats.*;
import com.codehows.taelimbe.pudureport.entity.PuduReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PuduReportRepository extends JpaRepository<PuduReport, Long> {


    // ===== 기본 조회 (단건/배치) =====

    // [쿼리메서드] Pudu 플랫폼 report_id로 단건 조회 — 중복 동기화 방지용
    Optional<PuduReport> findByReportId(Long reportId);

    // [쿼리메서드] report_id 목록으로 배치 조회 — 배치 전처리 중복 체크용
    List<PuduReport> findByReportIdIn(Collection<Long> reportIds);

    // ===== 시간 범위 리스트 조회 (JOIN FETCH, 대시보드·동기화용) =====

    // [JPQL/JOIN] 전체 매장 시간 범위 조회 — Robot·Store JOIN FETCH (N+1 방지)
    @Query("SELECT pr FROM PuduReport pr JOIN FETCH pr.robot r JOIN FETCH r.store WHERE pr.startTime >= :start AND pr.startTime < :end")
    List<PuduReport> findByStartTimeBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/JOIN] 반정규화 storeId 기준 매장 시간 범위 조회 — Robot JOIN FETCH, Store 조인 불필요
    @Query("SELECT pr FROM PuduReport pr JOIN FETCH pr.robot WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end")
    List<PuduReport> findByDenormStoreIdAndStartTimeBetween(@Param("storeId") Long storeId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Sort sort);

    // ===== 시간 범위 페이징 조회 (보고서 목록 API용) =====

    // [JPQL/페이징] SN 필터 + 시간 범위 페이징 조회 — Robot·Store JOIN FETCH, COUNT 쿼리 분리 최적화
    @Query(value = "SELECT pr FROM PuduReport pr JOIN FETCH pr.robot r JOIN FETCH r.store WHERE pr.sn = :sn AND pr.startTime BETWEEN :start AND :end",
           countQuery = "SELECT COUNT(pr) FROM PuduReport pr WHERE pr.sn = :sn AND pr.startTime BETWEEN :start AND :end")
    Page<PuduReport> findBySnAndStartTimeBetween(@Param("sn") String sn, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

    // [JPQL/페이징] 전체 매장 시간 범위 페이징 조회 — Robot·Store JOIN FETCH, COUNT 쿼리 분리 최적화
    @Query(value = "SELECT pr FROM PuduReport pr JOIN FETCH pr.robot r JOIN FETCH r.store WHERE pr.startTime >= :start AND pr.startTime < :end",
           countQuery = "SELECT COUNT(pr) FROM PuduReport pr WHERE pr.startTime >= :start AND pr.startTime < :end")
    Page<PuduReport> findPageByStartTimeBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

    // [JPQL/페이징] 반정규화 storeId 기준 시간 범위 페이징 조회 — Robot JOIN FETCH, COUNT 쿼리 분리 최적화
    @Query(value = "SELECT pr FROM PuduReport pr JOIN FETCH pr.robot WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end",
           countQuery = "SELECT COUNT(pr) FROM PuduReport pr WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end")
    Page<PuduReport> findPageByStoreIdAndStartTimeBetween(@Param("storeId") Long storeId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

    // ===== COUNT 쿼리 (AI Tool용) =====

    // [쿼리메서드] 전체 매장 시간 범위 건수 집계 — AI Tool 호출용
    long countByStartTimeGreaterThanEqualAndStartTimeLessThan(
            LocalDateTime start, LocalDateTime end);

    // [JPQL/집계] 매장별 시간 범위 건수 집계 — 반정규화 storeId 사용, AI Tool 호출용
    @Query("""
        SELECT COUNT(pr) FROM PuduReport pr
        WHERE pr.storeId = :storeId
          AND pr.startTime >= :start AND pr.startTime < :end
    """)
    long countByStoreIdAndPeriod(
            @Param("storeId") Long storeId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    // ===== 집계 쿼리 (전매장) =====

    // [JPQL/집계] 전체 매장 기간 종합 통계 조회 — COUNT·SUM·AVG 집계
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.OverallSummaryDTO(
            COUNT(pr), COALESCE(SUM(pr.cleanTime),0), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.costBattery),0), COALESCE(SUM(pr.costWater),0))
        FROM PuduReport pr
        WHERE pr.startTime >= :start AND pr.startTime < :end
    """)
    OverallSummaryDTO findOverallSummary(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 전체 매장 기간 상태별 건수 집계 — GROUP BY status
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.StatusCountDTO(pr.status, COUNT(pr))
        FROM PuduReport pr
        WHERE pr.startTime >= :start AND pr.startTime < :end
        GROUP BY pr.status
    """)
    List<StatusCountDTO> findStatusCounts(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 전체 매장 기간 로봇별 통계 집계 — GROUP BY robot.nickname
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.RobotStatsDTO(
            r.nickname, COUNT(pr), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.costBattery),0), COALESCE(SUM(pr.costWater),0),
            SUM(CASE WHEN pr.status = 4 THEN 1 ELSE 0 END))
        FROM PuduReport pr JOIN pr.robot r
        WHERE pr.startTime >= :start AND pr.startTime < :end
        GROUP BY r.nickname
    """)
    List<RobotStatsDTO> findRobotStats(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 전체 매장 기간 구역별 통계 집계 — GROUP BY mapName
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.ZoneStatsDTO(
            pr.mapName, COUNT(pr), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.cleanTime),0))
        FROM PuduReport pr
        WHERE pr.startTime >= :start AND pr.startTime < :end
        GROUP BY pr.mapName
    """)
    List<ZoneStatsDTO> findZoneStats(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL] 전체 매장 기간 비고(remark) 목록 조회 — NULL·빈값 제외
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.RemarkDTO(pr.startTime, pr.remark)
        FROM PuduReport pr
        WHERE pr.startTime >= :start AND pr.startTime < :end
          AND pr.remark IS NOT NULL AND pr.remark <> '' AND pr.remark <> 'null'
    """)
    List<RemarkDTO> findRemarks(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // ===== 집계 쿼리 (매장별) — 반정규화된 storeId 사용으로 Robot → Store 조인 제거 =====

    // [JPQL/집계] 매장별 기간 종합 통계 조회 — COUNT·SUM·AVG 집계
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.OverallSummaryDTO(
            COUNT(pr), COALESCE(SUM(pr.cleanTime),0), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.costBattery),0), COALESCE(SUM(pr.costWater),0))
        FROM PuduReport pr
        WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end
    """)
    OverallSummaryDTO findOverallSummaryByStore(@Param("storeId") Long storeId,
                                       @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 매장별 기간 상태별 건수 집계 — GROUP BY status
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.StatusCountDTO(pr.status, COUNT(pr))
        FROM PuduReport pr
        WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end
        GROUP BY pr.status
    """)
    List<StatusCountDTO> findStatusCountsByStore(@Param("storeId") Long storeId,
                                           @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 매장별 기간 로봇별 통계 집계 — GROUP BY robot.nickname
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.RobotStatsDTO(
            r.nickname, COUNT(pr), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.costBattery),0), COALESCE(SUM(pr.costWater),0),
            SUM(CASE WHEN pr.status = 4 THEN 1 ELSE 0 END))
        FROM PuduReport pr JOIN pr.robot r
        WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end
        GROUP BY r.nickname
    """)
    List<RobotStatsDTO> findRobotStatsByStore(@Param("storeId") Long storeId,
                                         @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL/집계] 매장별 기간 구역별 통계 집계 — GROUP BY mapName
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.ZoneStatsDTO(
            pr.mapName, COUNT(pr), COALESCE(SUM(pr.cleanArea),0),
            COALESCE(AVG(pr.cleanTime),0))
        FROM PuduReport pr
        WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end
        GROUP BY pr.mapName
    """)
    List<ZoneStatsDTO> findZoneStatsByStore(@Param("storeId") Long storeId,
                                        @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // [JPQL] 매장별 기간 비고(remark) 목록 조회 — NULL·빈값 제외
    @Query("""
        SELECT new com.codehows.taelimbe.pudureport.dto.stats.RemarkDTO(pr.startTime, pr.remark)
        FROM PuduReport pr
        WHERE pr.storeId = :storeId AND pr.startTime >= :start AND pr.startTime < :end
          AND pr.remark IS NOT NULL AND pr.remark <> '' AND pr.remark <> 'null'
    """)
    List<RemarkDTO> findRemarksByStore(@Param("storeId") Long storeId,
                                      @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
