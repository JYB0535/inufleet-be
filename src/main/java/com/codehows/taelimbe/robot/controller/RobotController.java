package com.codehows.taelimbe.robot.controller;

import com.codehows.taelimbe.robot.dto.RobotSyncRequest;
import com.codehows.taelimbe.robot.dto.RobotResponse;
import com.codehows.taelimbe.robot.service.RobotService;
import com.codehows.taelimbe.robot.sync.RobotSyncService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/robots")
public class RobotController {

    private final RobotService robotService;

    // 매장별 로봇 목록 조회 (storeId 없으면 전체 관리자 조회)
    @GetMapping
    public ResponseEntity<List<RobotResponse>> getAllRobots(
            @RequestParam(required = false) Long storeId) {
        return ResponseEntity.ok(robotService.getRobots(storeId));
    }
}
