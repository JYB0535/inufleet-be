package com.codehows.taelimbe.robot.sync;

import com.codehows.taelimbe.puduapi.dto.PuduRobotDetail;
import com.codehows.taelimbe.puduapi.dto.PuduRobotListItem;
import com.codehows.taelimbe.puduapi.dto.PuduRobotStatus;
import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.robot.dto.RobotSyncData;
import com.codehows.taelimbe.robot.entity.Robot;
import com.codehows.taelimbe.store.entity.Store;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class RobotConverter {

    /** API 응답 3종 → RobotSyncData */
    public RobotSyncData toSyncData(PuduRobotListItem item,
                                    @Nullable PuduRobotDetail detail,
                                    @Nullable PuduRobotStatus status) {
        return new RobotSyncData(
                item.sn(),
                item.mac(),
                parseProductCode(item.productCode(), item.sn()),
                detail != null ? detail.nickname()   : null,
                detail != null ? detail.online()     : false,
                status != null && status.charging(),
                detail != null ? detail.battery()    : 0,
                detail != null ? detail.statusCode() : 0
        );
    }

    /** Robot 엔티티에 RobotSyncData 반영 */
    public void updateEntity(Robot robot, RobotSyncData data, Store store) {
        robot.updateRobotInfo(data.getNickname(), data.getOnline(), data.getBattery(),
                data.getStatus(), data.getProductCode(), data.getIsCharging());
        robot.changeStore(store);
    }

    private ProductCode parseProductCode(String code, String sn) {
        ProductCode result = ProductCode.fromApiString(code);
        if (result == null && code != null) {
            log.warn("알 수 없는 product_code: {} (sn:{})", code, sn);
        }
        return result;
    }
}
