package com.codehows.taelimbe.robot.dto;

import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.robot.entity.Robot;
import lombok.*;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RobotResponse {

    private Long robotId;
    private String sn;
    private String mac;
    private String nickname;
    private Boolean online;
    private Integer battery;
    private Integer status;
    private ProductCode productCode;
    private Long storeId;
    private Boolean isCharging;

    public static RobotResponse from(Robot robot) {
        return RobotResponse.builder()
                .robotId(robot.getRobotId())
                .sn(robot.getSn())
                .mac(robot.getMac())
                .nickname(robot.getNickname())
                .online(robot.getOnline())
                .battery(robot.getBattery())
                .status(robot.getStatus())
                .productCode(robot.getProductCode())
                .storeId(robot.getStore().getStoreId())
                .isCharging(robot.getIsCharging())
                .build();
    }
}
