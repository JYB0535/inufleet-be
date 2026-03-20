package com.codehows.taelimbe.robot.sync;

import com.codehows.taelimbe.puduapi.PuduRobotApiClient;
import com.codehows.taelimbe.puduapi.dto.PuduRobotListItem;
import com.codehows.taelimbe.robot.dto.RobotSyncData;
import com.codehows.taelimbe.robot.entity.Robot;
import com.codehows.taelimbe.robot.repository.RobotRepository;
import com.codehows.taelimbe.store.constant.DeleteStatus;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class RobotSyncService {

    @Value("${pudu.robot.page-size}")
    private int robotPageSize;

    private final PuduRobotApiClient puduRobotApiClient;
    private final RobotRepository robotRepository;
    private final StoreRepository storeRepository;
    private final RobotDetailFetcher fetcher;
    private final RobotConverter converter;
    private final Executor storeRobotExecutor;

    public RobotSyncService(
            PuduRobotApiClient puduRobotApiClient,
            RobotRepository robotRepository,
            StoreRepository storeRepository,
            RobotDetailFetcher fetcher,
            RobotConverter converter,
            @Qualifier("StoreRobotExecutor") Executor storeRobotExecutor) {
        this.puduRobotApiClient = puduRobotApiClient;
        this.robotRepository = robotRepository;
        this.storeRepository = storeRepository;
        this.fetcher = fetcher;
        this.converter = converter;
        this.storeRobotExecutor = storeRobotExecutor;
    }

    /**
     * 특정 매장의 로봇을 Pudu API에서 조회하여 DB에 저장/업데이트
     * @param storeId 매장 ID
     * @return 신규 저장된 로봇 개수
     */
    public int syncRobots(Long storeId) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found: " + storeId));
        log.info("로봇 동기화 시작 — storeId:{}, shopId:{}", storeId, store.getShopId());
        List<PuduRobotListItem> baseList = fetchRobotList(store.getShopId());
        List<RobotSyncData> results = collectResults(baseList, storeId);
        int newCount = persistRobots(results, store);
        log.info("로봇 동기화 완료 — storeId:{}, 총:{}대, 신규:{}대", storeId, baseList.size(), newCount);
        return newCount;
    }

    /**
     * DB에 저장된 모든 활성 매장의 로봇을 Pudu API에서 조회하여 동기화
     */
    public int syncAllStoresRobots() {
        List<Store> stores = storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE);
        log.info("전체 매장 로봇 동기화 시작 — 매장 수:{}", stores.size());

        List<CompletableFuture<Integer>> futures = stores.stream()
                .map(store -> CompletableFuture.supplyAsync(
                        () -> syncRobotsForStore(store),
                        storeRobotExecutor
                )).toList();

        waitForFutures(futures, 120, "전체 매장 로봇 동기화");

        int total = futures.stream().mapToInt(f -> {
            try {
                return f.isDone() && !f.isCancelled() ? f.join() : 0;
            } catch (Exception e) {
                return 0;
            }
        }).sum();

        log.info("전체 매장 로봇 동기화 완료 — 매장 수:{}, 총 신규:{}대", stores.size(), total);
        return total;
    }

    private int syncRobotsForStore(Store store) {
        try {
            List<PuduRobotListItem> baseList = fetchRobotList(store.getShopId());
            List<RobotSyncData> results = collectResults(baseList, store.getStoreId());
            return persistRobots(results, store);
        } catch (Exception e) {
            log.error("storeId={} 로봇 동기화 실패", store.getStoreId(), e);
            return 0;
        }
    }

    private List<PuduRobotListItem> fetchRobotList(Long shopId) {
        List<PuduRobotListItem> allRobots = new ArrayList<>();
        int offset = 0;
        final int limit = robotPageSize;

        while (true) {
            List<PuduRobotListItem> page = puduRobotApiClient.fetchRobotListPage(shopId, limit, offset);
            if (page.isEmpty()) break;
            allRobots.addAll(page);
            if (page.size() < limit) break;
            offset += limit;
        }
        return allRobots;
    }

    private int persistRobots(List<RobotSyncData> dtos, Store store) {
        List<String> sns = dtos.stream().map(RobotSyncData::getSn).toList();
        Map<String, Robot> existingMap = robotRepository.findBySnIn(sns).stream()
                .collect(Collectors.toMap(Robot::getSn, r -> r));

        List<Robot> toSave = new ArrayList<>();
        int newCount = 0;
        for (RobotSyncData dto : dtos) {
            boolean isNew = !existingMap.containsKey(dto.getSn());
            Robot robot = isNew
                    ? Robot.builder().sn(dto.getSn()).mac(dto.getMac()).store(store).build()
                    : existingMap.get(dto.getSn());
            converter.updateEntity(robot, dto, store);
            toSave.add(robot);
            if (isNew) newCount++;
        }
        robotRepository.saveAll(toSave);
        return newCount;
    }

    private List<RobotSyncData> collectResults(List<PuduRobotListItem> baseList, Long storeId) {
        List<CompletableFuture<Optional<RobotSyncData>>> futures = baseList.stream()
                .map(fetcher::fetchRobotAsync)
                .toList();

        waitForFutures(futures, 120, "storeId=" + storeId + " 로봇 상세 조회");

        List<RobotSyncData> results = new ArrayList<>();
        int failureCount = 0;
        for (CompletableFuture<Optional<RobotSyncData>> f : futures) {
            if (!f.isDone() || f.isCancelled()) continue;
            try {
                Optional<RobotSyncData> result = f.join();
                if (result.isPresent()) {
                    results.add(result.get());
                } else {
                    failureCount++;
                }
            } catch (Exception e) {
                failureCount++;
            }
        }

        if (failureCount > 0) {
            log.warn("storeId={} — {}개 실패 (전체 {}개)", storeId, failureCount, baseList.size());
        }
        return results;
    }

    private void waitForFutures(List<? extends CompletableFuture<?>> futures, long timeoutSec, String context) {
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(timeoutSec, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.warn("{} 타임아웃 ({}s)", context, timeoutSec);
            futures.forEach(f -> f.cancel(true));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("{} 인터럽트", context, e);
        } catch (ExecutionException e) {
            log.error("{} 실패", context, e);
        }
    }
}
