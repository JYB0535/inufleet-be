package com.codehows.taelimbe.robot.service;

import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.robot.dto.RobotResponse;
import com.codehows.taelimbe.robot.entity.Robot;
import com.codehows.taelimbe.robot.repository.RobotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class RobotService {

    private final RobotRepository robotRepository;

    @Transactional(readOnly = true)
    public List<RobotResponse> getRobots(@Nullable Long storeId) {
        return storeId != null ? getRobotsByStore(storeId) : getAllRobotsWithCc1OrMt1();
    }

    // 매장별 CC1/MT1 로봇 조회
    @Transactional(readOnly = true)
    public List<RobotResponse> getRobotsByStore(Long storeId) {
        return robotRepository.findAllByStoreIdAndProductCodeIn(storeId, ProductCode.DASHBOARD_CODES)
                .stream()
                .map(RobotResponse::from)
                .toList();
    }

    // 전체 매장의 CC1/MT1 로봇 조회
    @Transactional(readOnly = true)
    public List<RobotResponse> getAllRobotsWithCc1OrMt1() {
        return robotRepository.findAllByProductCodeIn(ProductCode.DASHBOARD_CODES)
                .stream()
                .map(RobotResponse::from)
                .toList();
    }

}
