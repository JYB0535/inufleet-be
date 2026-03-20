package com.codehows.taelimbe.sync.controller;

import com.codehows.taelimbe.sync.dto.SyncRecordDTO;
import com.codehows.taelimbe.sync.service.SyncRecordService;
import com.codehows.taelimbe.sync.service.SyncService;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/sync")
public class SyncController {

    private final SyncService syncService;
    private final SyncRecordService syncRecordService;

    // 동기화 실행 (버튼 클릭)
    @PostMapping
    public ResponseEntity<String> sync(Authentication authentication) {
        var principal = (UserPrincipal) authentication.getPrincipal();
        return ResponseEntity.ok(syncService.executeSync(principal));
    }

    // 마지막 동기화 시간 조회 (수동 동기화, 스케줄러)
    @GetMapping("/last")
    public ResponseEntity<SyncRecordDTO> getLastSyncTime(Authentication authentication) {
        var principal = (UserPrincipal) authentication.getPrincipal();
        return ResponseEntity.ok(syncRecordService.findLastSyncTime(principal.storeId()));
    }
}
