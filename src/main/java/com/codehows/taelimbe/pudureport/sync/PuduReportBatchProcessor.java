package com.codehows.taelimbe.pudureport.sync;

import com.codehows.taelimbe.puduapi.PuduReportApiClient;
import com.codehows.taelimbe.puduapi.dto.PuduReportDetail;
import com.codehows.taelimbe.puduapi.dto.PuduReportListItem;
import com.codehows.taelimbe.pudureport.entity.PuduReport;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import com.codehows.taelimbe.robot.entity.Robot;
import com.codehows.taelimbe.robot.repository.RobotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@Slf4j
@RequiredArgsConstructor
public class PuduReportBatchProcessor {

    private final PuduReportApiClient puduReportApiClient;
    private final PuduReportRepository puduReportRepository;
    private final RobotRepository robotRepository;
    private final PuduReportConverter converter;

    public record BatchContext(Set<Long> existingReportIds, Map<String, Robot> robotBySn) {}

    /**
     * 페이지 단위 배치 전처리: reportId 중복 체크 + Robot SN 일괄 조회
     * @return existingReportIds (이미 저장된 reportId Set), robotBySn (SN → Robot Map)
     */
    public BatchContext prepareBatch(List<PuduReportListItem> page) {
        List<Long> reportIds = page.stream()
                .map(PuduReportListItem::reportId)
                .filter(Objects::nonNull)
                .toList();

        Set<Long> existingReportIds = reportIds.isEmpty()
                ? Set.of()
                : puduReportRepository.findByReportIdIn(reportIds).stream()
                        .map(PuduReport::getReportId)
                        .collect(Collectors.toSet());

        Set<String> sns = page.stream()
                .map(PuduReportListItem::sn)
                .filter(s -> s != null && !s.isEmpty())
                .collect(Collectors.toSet());

        Map<String, Robot> robotBySn = sns.isEmpty()
                ? Map.of()
                : robotRepository.findBySnIn(sns).stream()
                        .collect(Collectors.toMap(Robot::getSn, Function.identity()));

        return new BatchContext(existingReportIds, robotBySn);
    }

    // 스토어 스레드에서 직렬 실행 — 별도 executor 제출 없이 호출 스레드에서 바로 실행
    public PuduReport convert(
            PuduReportListItem item,
            LocalDateTime start, LocalDateTime end,
            int tz, Long shopId,
            BatchContext batch, Long storeId) {
        return doConvert(item, start, end, tz, shopId, batch, storeId);
    }

    private PuduReport doConvert(
            PuduReportListItem item,
            LocalDateTime start, LocalDateTime end,
            int tz, Long shopId,
            BatchContext batch, Long storeId) {
        try {
            Long reportId = item.reportId();
            if (reportId == null || batch.existingReportIds().contains(reportId))
                return null;

            Robot robot = batch.robotBySn().get(item.sn());
            if (robot == null) return null;

            Optional<PuduReportDetail> detailOpt = puduReportApiClient.fetchReportDetail(
                    item.sn(), reportId, start, end, tz, shopId);
            if (detailOpt.isEmpty()) return null;

            return converter.toEntity(item, detailOpt.get(), robot, storeId);

        } catch (Exception e) {
            log.error("Pudu report convert error - sn={}, reportId={}: {}", item.sn(), item.reportId(), e.getMessage(), e);
            return null;
        }
    }
}
