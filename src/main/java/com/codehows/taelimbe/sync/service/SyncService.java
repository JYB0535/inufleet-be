package com.codehows.taelimbe.sync.service;

import com.codehows.taelimbe.pudureport.dto.StoreTimeRangeSyncRequest;
import com.codehows.taelimbe.pudureport.dto.TimeRangeSyncRequest;
import com.codehows.taelimbe.pudureport.sync.PuduReportSyncService;
import com.codehows.taelimbe.robot.sync.RobotSyncService;
import com.codehows.taelimbe.store.sync.StoreSyncService;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
@RequiredArgsConstructor
public class SyncService {

    private final StoreSyncService storeSyncService;
    private final RobotSyncService robotSyncService;
    private final PuduReportSyncService puduReportSyncService;
    private final SyncRecordService syncRecordService;

    @Value("${sync.time-window-hours}")
    private int timeWindowHours;

    @Value("${sync.quick-time-window-minutes:10}")
    private int quickTimeWindowMinutes;

    /** 버튼 클릭 시 동기화 — UserPrincipal에서 역할/매장 정보 직접 사용 */
    public String executeSync(UserPrincipal principal) {
        LocalDateTime syncStart = LocalDateTime.now();
        TimeRangeSyncRequest syncReq = buildTimeRangeRequest(syncStart);

        if (principal.isAdmin()) {
            return executeAdminSync(syncStart, syncReq);
        }
        if (principal.storeId() == null) {
            throw new IllegalStateException("매장이 배정되지 않은 사용자입니다.");
        }
        return executeStoreSync(principal.storeId(), syncStart, syncReq);
    }

    /** 스케줄러 전용 전체 동기화 */
    public void executeScheduledSync() {
        LocalDateTime syncStart = LocalDateTime.now();
        TimeRangeSyncRequest syncReq = buildTimeRangeRequest(syncStart);

        // 1) 매장 전체
        storeSyncService.syncAllStores();

        // 2) 로봇 전체
        robotSyncService.syncAllStoresRobots();

        // 3) 보고서 전체
        puduReportSyncService.syncAllStoresByTimeRange(syncReq);

        // 4) SyncRecord 벌크 업데이트
        syncRecordService.bulkUpdateAllSyncTimes(syncStart);
    }

    /** 5분 주기 경량 싱크 — 로봇 상태 + 최근 리포트만 (SyncRecord 갱신 없음) */
    public void executeQuickSync() {
        LocalDateTime syncEnd = LocalDateTime.now();
        LocalDateTime syncStart = syncEnd.minusMinutes(quickTimeWindowMinutes);

        TimeRangeSyncRequest quickReq = TimeRangeSyncRequest.builder()
                .startTime(syncStart)
                .endTime(syncEnd)
                .timezoneOffset(0)
                .build();

        robotSyncService.syncAllStoresRobots();
        puduReportSyncService.syncAllStoresByTimeRange(quickReq);
    }

    /** 관리자 전체 동기화 */
    private String executeAdminSync(LocalDateTime syncStart, TimeRangeSyncRequest syncReq) {
        log.info("관리자 전체 동기화 시작");

        int storeCnt = storeSyncService.syncAllStores();
        int robotCnt = robotSyncService.syncAllStoresRobots();
        int reportCnt = puduReportSyncService.syncAllStoresByTimeRange(syncReq);

        // 벌크 UPDATE로 전체 SyncRecord 갱신
        syncRecordService.bulkUpdateAllSyncTimes(syncStart);

        log.info("관리자 전체 동기화 완료 — Store:{}, Robot:{}, Report:{}", storeCnt, robotCnt, reportCnt);
        return "Store:" + storeCnt + "개 / Robot:" + robotCnt + "개 / Report:" + reportCnt + "개 추가 되었습니다!";
    }

    /** 단일 매장 동기화 */
    private String executeStoreSync(Long storeId, LocalDateTime syncStart, TimeRangeSyncRequest syncReq) {
        log.info("매장 동기화 시작 — storeId:{}", storeId);

        int robotCnt = robotSyncService.syncRobots(storeId);

        StoreTimeRangeSyncRequest reportReq = StoreTimeRangeSyncRequest.builder()
                .storeId(storeId)
                .startTime(syncReq.getStartTime())
                .endTime(syncReq.getEndTime())
                .timezoneOffset(syncReq.getTimezoneOffset())
                .build();

        int reportCnt = puduReportSyncService.syncStoreByTimeRange(reportReq);

        syncRecordService.updateStoreSyncTime(storeId, syncStart);

        log.info("매장 동기화 완료 — storeId:{}, Robot:{}, Report:{}", storeId, robotCnt, reportCnt);
        return "Robot:" + robotCnt + "개 / Report:" + reportCnt + "개 추가 되었습니다!";
    }

    private TimeRangeSyncRequest buildTimeRangeRequest(LocalDateTime baseTime) {
        LocalDateTime start = baseTime.minusHours(timeWindowHours);

        return TimeRangeSyncRequest.builder()
                .startTime(start)
                .endTime(baseTime)
                .timezoneOffset(0)
                .build();
    }
}
