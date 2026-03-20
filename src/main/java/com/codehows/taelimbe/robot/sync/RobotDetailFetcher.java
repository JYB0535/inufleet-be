package com.codehows.taelimbe.robot.sync;

import com.codehows.taelimbe.puduapi.PuduRobotApiClient;
import com.codehows.taelimbe.puduapi.dto.PuduRobotDetail;
import com.codehows.taelimbe.puduapi.dto.PuduRobotListItem;
import com.codehows.taelimbe.puduapi.dto.PuduRobotStatus;
import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.robot.dto.RobotSyncData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Component
@Slf4j
@RequiredArgsConstructor
public class RobotDetailFetcher {

    private final PuduRobotApiClient puduRobotApiClient;
    private final RobotConverter converter;

    @Async("RobotSyncExecutor")
    public CompletableFuture<Optional<RobotSyncData>> fetchRobotAsync(PuduRobotListItem item) {
        String sn = item.sn();
        try {
            ProductCode code = ProductCode.fromApiString(item.productCode());
            // cleanbot 타입이 아닌 경우 detail API 스킵 (CLEANBOT_ROBOT_NO_EXISTS 방지)
            boolean skipDetail = code != null && !code.isCleanbot();

            Optional<PuduRobotDetail> detailOpt = skipDetail
                    ? Optional.empty()
                    : puduRobotApiClient.fetchRobotDetail(sn);
            Optional<PuduRobotStatus> statusOpt = puduRobotApiClient.fetchRobotStatus(sn);

            RobotSyncData data = converter.toSyncData(item, detailOpt.orElse(null), statusOpt.orElse(null));
            return CompletableFuture.completedFuture(Optional.of(data));

        } catch (Exception e) {
            log.error("로봇 비동기 조회 실패 — sn:{}", sn, e);
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }
}
