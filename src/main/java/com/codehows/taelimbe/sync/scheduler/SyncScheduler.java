package com.codehows.taelimbe.sync.scheduler;

import com.codehows.taelimbe.sync.service.SyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class SyncScheduler {

    private final SyncService syncService;

    @Scheduled(cron = "0 0 0/3 * * *", zone = "Asia/Seoul")
    public void executeSyncJob() {
        log.info("스케줄 동기화 작업 시작");
        try {
            syncService.executeScheduledSync();
            log.info("스케줄 동기화 작업 완료");
        } catch (Exception e) {
            log.error("스케줄 동기화 작업 실패", e);
        }
    }

    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Seoul")
    public void executeQuickSyncJob() {
        log.info("빠른 동기화 작업 시작");
        try {
            syncService.executeQuickSync();
            log.info("빠른 동기화 작업 완료");
        } catch (Exception e) {
            log.error("빠른 동기화 작업 실패", e);
        }
    }
}
