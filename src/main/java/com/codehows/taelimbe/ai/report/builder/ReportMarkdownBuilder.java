package com.codehows.taelimbe.ai.report.builder;

import com.codehows.taelimbe.ai.report.dto.ReportStatistics;
import com.codehows.taelimbe.ai.report.dto.ReportStatistics.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class ReportMarkdownBuilder {

    public static final String INSIGHT_PLACEHOLDER = "{{INSIGHT}}";
    public static final String ANALYSIS_PLACEHOLDER = "{{ANALYSIS}}";

    private final String template;

    public ReportMarkdownBuilder(
            @Value("classpath:templates/report-template.md") Resource templateResource
    ) throws IOException {
        this.template = templateResource.getContentAsString(StandardCharsets.UTF_8);
    }

    public String build(ReportStatistics stats, String generatedDate,
                        String startDate, String endDate, String scopeSuffix) {
        return template
                .replace("{{SCOPE}}", scopeSuffix)
                .replace("{{DATE}}", generatedDate)
                .replace("{{START}}", startDate)
                .replace("{{END}}", endDate)
                .replace("{{SUMMARY_ROWS}}", buildSummaryRows(stats))
                .replace("{{ROBOT_SECTION}}", buildRobotSection(stats.getRobotStats()))
                .replace("{{ZONE_SECTION}}", buildZoneSection(stats.getZoneStats()))
                .replace("{{STATUS_SECTION}}", buildStatusSection(stats.getStatusEntries()))
                .replace("{{REMARKS_SECTION}}", buildRemarksSection(stats.getRemarks()));
    }

    private String buildSummaryRows(ReportStatistics stats) {
        long hours = stats.getTotalCleanTimeSeconds() / 3600;
        long minutes = (stats.getTotalCleanTimeSeconds() % 3600) / 60;
        double waterLiter = stats.getTotalWaterMl() / 1000.0;
        return String.join("\n",
                String.format("| 총 작업 횟수 | %d회 |", stats.getTotalJobCount()),
                String.format("| 총 작업 시간 | %d시간 %d분 |", hours, minutes),
                String.format("| 총 청소 면적 | %.1f ㎡ |", stats.getTotalCleanArea()),
                String.format("| 평균 배터리 소모 | %.1f%% |", stats.getAvgBatteryPercent()),
                String.format("| 총 물 소비량 | %.1f ℓ |", waterLiter)
        );
    }

    private String buildRobotSection(List<RobotStats> robotStats) {
        if (robotStats == null || robotStats.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("## 2. 로봇별 작업 현황\n\n");
        sb.append("| 로봇 별명 | 작업 횟수 | 청소 면적(㎡) | 배터리 소모(%) | 물 소비량(L) | 성공률 |\n");
        sb.append("|---------|-----------|---------------|----------------|--------------|--------|\n");
        for (RobotStats r : robotStats) {
            sb.append(String.format("| %s | %d회 | %.1f㎡ | %.1f%% | %.1fL | %.1f%% |\n",
                    r.getNickname(), r.getCount(), r.getAreaSum(),
                    r.getAvgBattery(), r.getWaterSumLiter(), r.getSuccessRate()));
        }
        sb.append("\n");
        return sb.toString();
    }

    private String buildZoneSection(List<ZoneStats> zoneStats) {
        if (zoneStats == null || zoneStats.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("## 3. 층/구역별 작업 현황\n\n");
        sb.append("| 층/구역 | 작업 횟수 | 청소 면적(㎡) | 평균 작업 시간(분) |\n");
        sb.append("|---------|-----------|---------------|--------------------|");
        sb.append("\n");
        for (ZoneStats z : zoneStats) {
            sb.append(String.format("| %s | %d회 | %.1f㎡ | %.1f분 |\n",
                    z.getMapName(), z.getCount(), z.getAreaSum(), z.getAvgCleanTimeMinutes()));
        }
        sb.append("\n");
        return sb.toString();
    }

    private String buildStatusSection(List<StatusEntry> statusEntries) {
        if (statusEntries == null || statusEntries.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("## 4. 작업 상태 분석\n\n");
        for (StatusEntry s : statusEntries) {
            sb.append(String.format("- **%s** : %d회 (%.1f%%)\n", s.getLabel(), s.getCount(), s.getPercent()));
        }
        sb.append("\n");
        return sb.toString();
    }

    private String buildRemarksSection(List<RemarkEntry> remarks) {
        if (remarks == null || remarks.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("### 특이사항 요약\n\n");
        for (RemarkEntry r : remarks) {
            sb.append(String.format("- [%s] %s\n", r.getDate(), r.getRemark()));
        }
        sb.append("\n");
        return sb.toString();
    }
}
