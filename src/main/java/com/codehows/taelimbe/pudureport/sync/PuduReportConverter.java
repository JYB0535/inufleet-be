package com.codehows.taelimbe.pudureport.sync;

import com.codehows.taelimbe.puduapi.dto.PuduReportDetail;
import com.codehows.taelimbe.puduapi.dto.PuduReportListItem;
import com.codehows.taelimbe.pudureport.entity.PuduReport;
import com.codehows.taelimbe.robot.entity.Robot;
import org.springframework.stereotype.Component;

@Component
public class PuduReportConverter {

    /** API 응답 → PuduReport 엔티티 */
    public PuduReport toEntity(PuduReportListItem item, PuduReportDetail data, Robot robot, Long storeId) {
        return PuduReport.builder()
                .reportId(item.reportId())
                .status(data.status())
                .startTime(data.startTime())
                .endTime(data.endTime())
                .cleanTime(data.cleanTime())
                .taskArea(data.taskArea())
                .cleanArea(data.cleanArea())
                .mode(data.mode())
                .costBattery(data.costBattery())
                .costWater(data.costWater())
                .mapName(data.mapName())
                .mapUrl(data.mapUrl())
                .robot(robot)
                .storeId(storeId)
                .sn(robot.getSn())
                .build();
    }
}
