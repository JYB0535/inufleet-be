package com.codehows.taelimbe.pudureport.sync;

import com.codehows.taelimbe.puduapi.PuduReportApiClient;
import com.codehows.taelimbe.puduapi.dto.PuduReportListItem;
import com.codehows.taelimbe.pudureport.dto.StoreTimeRangeSyncRequest;
import com.codehows.taelimbe.pudureport.dto.TimeRangeSyncRequest;
import com.codehows.taelimbe.pudureport.entity.PuduReport;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@Slf4j
public class PuduReportSyncService {

    private final PuduReportBatchProcessor processor;
    private final PuduReportApiClient puduReportApiClient;
    private final PuduReportRepository puduReportRepository;
    private final StoreRepository storeRepository;
    private final PuduSyncStatusHolder statusHolder;
    private final Executor executor;

    public PuduReportSyncService(
            PuduReportBatchProcessor processor,
            PuduReportApiClient puduReportApiClient,
            PuduReportRepository puduReportRepository,
            StoreRepository storeRepository,
            PuduSyncStatusHolder statusHolder,
            @Qualifier("PuduReportSyncExecutor") Executor executor) {
        this.processor = processor;
        this.puduReportApiClient = puduReportApiClient;
        this.puduReportRepository = puduReportRepository;
        this.storeRepository = storeRepository;
        this.statusHolder = statusHolder;
        this.executor = executor;
    }

    @Value("${pudu.report.batch-size}")
    private int batchSize;

    @Value("${pudu.report.page-size}")
    private int pageSize;

    // 전체 매장 특정 기간 보고서 동기화
    public int syncAllStoresByTimeRange(TimeRangeSyncRequest req) {
        return storeRepository.findAll().stream()
                .mapToInt(s -> syncStoreByTimeRange(
                        StoreTimeRangeSyncRequest.builder()
                                .storeId(s.getStoreId())
                                .startTime(req.getStartTime())
                                .endTime(req.getEndTime())
                                .timezoneOffset(req.getTimezoneOffset())
                                .offset(0)
                                .build()
                )).sum();
    }

    // 단일 매장 특정 기간 보고서 동기화
    public int syncStoreByTimeRange(StoreTimeRangeSyncRequest req) {
        Store store = storeRepository.findById(req.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("Store not found"));

        Long shopId = store.getShopId();
        Long storeId = req.getStoreId();

        int offset = req.getOffset(), saved = 0, skipped = 0;
        List<PuduReport> buffer = new ArrayList<>();

        while (true) {
            log.info("Store {} 목록 조회 요청 - offset={}", shopId, offset);
            List<PuduReportListItem> list = puduReportApiClient.fetchReportListPage(
                    shopId, req.getStartTime(), req.getEndTime(),
                    req.getTimezoneOffset(), offset, pageSize);
            log.info("Store {} 목록 조회 완료 - offset={}, count={}", shopId, offset, list.size());

            if (list.isEmpty()) break;

            // 페이지 단위 배치 전처리 (reportId 중복 체크 + Robot SN 일괄 조회)
            PuduReportBatchProcessor.BatchContext batch = processor.prepareBatch(list);

            // detail fetch를 스토어 스레드에서 직렬 실행 — 동일 executor 공유로 인한 스레드 기아 방지
            log.info("Store {} 상세 조회 시작 - {}건", shopId, list.size());
            for (PuduReportListItem item : list) {
                PuduReport r = processor.convert(
                        item,
                        req.getStartTime(), req.getEndTime(),
                        req.getTimezoneOffset(), shopId, batch, storeId);
                if (r != null) buffer.add(r);
                else skipped++;
            }

            log.info("Store {} 동기화 - offset={}, buffer={}, saved={}", shopId, offset, buffer.size(), saved);

            if (buffer.size() >= batchSize) {
                puduReportRepository.saveAll(buffer);
                saved += buffer.size();
                buffer.clear();
            }

            offset += pageSize;
        }

        if (!buffer.isEmpty()) {
            puduReportRepository.saveAll(buffer);
            saved += buffer.size();
        }

        log.info("Store {} 동기화 완료 - saved={}, skipped={}", shopId, saved, skipped);
        return saved;
    }

    // 단일 매장 전체 이력 동기화 (비동기 — executor에서 실행됨)
    private CompletableFuture<Integer> syncSingleStoreFullHistoricalAsync(Long storeId) {
        return CompletableFuture.supplyAsync(() -> {
            LocalDateTime start = LocalDate.now().minusDays(180).atStartOfDay();
            LocalDateTime end   = LocalDate.now().atTime(LocalTime.MAX);
            int saved = syncStoreByTimeRange(
                    StoreTimeRangeSyncRequest.builder()
                            .storeId(storeId).startTime(start).endTime(end)
                            .timezoneOffset(0).offset(0).build()
            );
            statusHolder.onStoreCompleted(saved);
            return saved;
        }, executor);
    }

    // 전체 매장 전체 이력 동기화 (컨트롤러가 락 획득 후 호출, 비동기로 실행됨)
    public void runFullHistoricalSync(List<Long> storeIds) {
        log.info("전체 매장 6개월 동기화 시작 - 매장 수: {}", storeIds.size());
        List<CompletableFuture<Integer>> futures = storeIds.stream()
                .map(this::syncSingleStoreFullHistoricalAsync)
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .whenComplete((v, e) -> {
                    if (e != null) {
                        log.error("전체 매장 6개월 동기화 실패", e);
                        statusHolder.onFailed(e.getMessage());
                    } else {
                        int total = futures.stream().mapToInt(f -> f.getNow(0)).sum();
                        log.info("전체 매장 6개월 동기화 완료, 저장 수 = {}", total);
                        statusHolder.onFinished();
                    }
                });
    }

    // 전체 매장 ID 목록 조회
    public List<Long> getAllStoreIds() {
        return storeRepository.findAll().stream().map(Store::getStoreId).toList();
    }
}
