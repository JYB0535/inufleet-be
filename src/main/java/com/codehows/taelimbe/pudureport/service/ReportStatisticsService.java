package com.codehows.taelimbe.pudureport.service;

import com.codehows.taelimbe.ai.report.dto.ReportStatistics;
import com.codehows.taelimbe.ai.report.dto.ReportStatistics.*;
import com.codehows.taelimbe.pudureport.dto.stats.*;
import com.codehows.taelimbe.pudureport.dto.stats.PuduReportStatus;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ReportStatisticsService {

    private final PuduReportRepository puduReportRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * DB 집계 쿼리 기반 통계 계산
     */
    @Transactional(readOnly = true)
    public ReportStatistics computeStatistics(LocalDateTime start, LocalDateTime end, Long storeId) {
        // 전체 요약
        OverallSummaryDTO summary = storeId == null
                ? puduReportRepository.findOverallSummary(start, end)
                : puduReportRepository.findOverallSummaryByStore(storeId, start, end);

        int totalJobCount = (int) summary.getTotalJobCount();
        long totalCleanTimeSeconds = (long) summary.getTotalCleanTimeSeconds();
        double totalCleanArea = summary.getTotalCleanArea();
        double avgBattery = summary.getAvgBattery();
        long totalWaterMl = summary.getTotalWaterMl();

        double avgCleanTimeMinutes = totalJobCount > 0 ? (totalCleanTimeSeconds / 60.0) / totalJobCount : 0;
        double avgCleanAreaVal = totalJobCount > 0 ? totalCleanArea / totalJobCount : 0;
        double totalHours = totalCleanTimeSeconds / 3600.0;
        double areaPerHour = totalHours > 0 ? totalCleanArea / totalHours : 0;

        // 상태별 집계
        List<StatusCountDTO> statusRows = storeId == null
                ? puduReportRepository.findStatusCounts(start, end)
                : puduReportRepository.findStatusCountsByStore(storeId, start, end);

        List<StatusEntry> statusEntries = statusRows.stream()
                .map(row -> {
                    int status = row.getStatus() != null ? row.getStatus() : 0;
                    int count = (int) row.getCount();
                    String label = PuduReportStatus.labelOf(status);
                    return StatusEntry.builder()
                            .label(label)
                            .count(count)
                            .percent(totalJobCount > 0 ? (count * 100.0) / totalJobCount : 0)
                            .build();
                })
                .toList();

        // 같은 라벨 병합 (기타가 status 0,1에 매핑되므로)
        Map<String, StatusEntry> mergedStatus = new LinkedHashMap<>();
        for (StatusEntry entry : statusEntries) {
            mergedStatus.merge(entry.getLabel(), entry,
                    (a, b) -> StatusEntry.builder()
                            .label(a.getLabel())
                            .count(a.getCount() + b.getCount())
                            .percent(totalJobCount > 0 ? ((a.getCount() + b.getCount()) * 100.0) / totalJobCount : 0)
                            .build());
        }
        statusEntries = new ArrayList<>(mergedStatus.values());

        // 로봇별 집계
        List<RobotStatsDTO> robotRows = storeId == null
                ? puduReportRepository.findRobotStats(start, end)
                : puduReportRepository.findRobotStatsByStore(storeId, start, end);

        List<RobotStats> robotStats = robotRows.stream()
                .map(row -> {
                    String nickname = row.getNickname() != null ? row.getNickname() : "Unknown";
                    int count = (int) row.getCount();
                    double waterSumLiter = row.getWaterSum() / 1000.0;
                    double successRate = count > 0 ? (row.getSuccessCount() * 100.0) / count : 0;

                    return RobotStats.builder()
                            .nickname(nickname)
                            .count(count)
                            .areaSum(row.getAreaSum())
                            .avgBattery(row.getAvgBattery())
                            .waterSumLiter(waterSumLiter)
                            .successRate(successRate)
                            .build();
                })
                .toList();

        // 구역별 집계
        List<ZoneStatsDTO> zoneRows = storeId == null
                ? puduReportRepository.findZoneStats(start, end)
                : puduReportRepository.findZoneStatsByStore(storeId, start, end);

        List<ZoneStats> zoneStats = zoneRows.stream()
                .map(row -> {
                    String mapName = row.getMapName() != null ? row.getMapName() : "Unknown";
                    int count = (int) row.getCount();
                    double avgTime = row.getAvgCleanTime() / 60.0; // 초→분

                    return ZoneStats.builder()
                            .mapName(mapName)
                            .count(count)
                            .areaSum(row.getAreaSum())
                            .avgCleanTimeMinutes(avgTime)
                            .build();
                })
                .toList();

        // remarks
        List<RemarkDTO> remarkRows = storeId == null
                ? puduReportRepository.findRemarks(start, end)
                : puduReportRepository.findRemarksByStore(storeId, start, end);

        List<RemarkEntry> remarks = remarkRows.stream()
                .map(row -> RemarkEntry.builder()
                        .date(row.getStartTime() != null ? row.getStartTime().format(DATE_FMT) : "날짜 없음")
                        .remark(row.getRemark())
                        .build())
                .toList();

        return ReportStatistics.builder()
                .totalJobCount(totalJobCount)
                .totalCleanTimeSeconds(totalCleanTimeSeconds)
                .totalCleanArea(totalCleanArea)
                .avgBatteryPercent(avgBattery)
                .totalWaterMl(totalWaterMl)
                .robotStats(robotStats)
                .zoneStats(zoneStats)
                .statusEntries(statusEntries)
                .avgCleanTimeMinutes(avgCleanTimeMinutes)
                .avgCleanArea(avgCleanAreaVal)
                .areaPerHour(areaPerHour)
                .remarks(remarks)
                .build();
    }

}
