package com.codehows.taelimbe.robot.dto;

import com.codehows.taelimbe.robot.constant.ProductCode;
import lombok.Value;

@Value
public class  RobotSyncData {
    String sn;
    String mac;
    ProductCode productCode;
    String nickname;
    Boolean online;
    Boolean isCharging;
    Integer battery;
    Integer status;
}
