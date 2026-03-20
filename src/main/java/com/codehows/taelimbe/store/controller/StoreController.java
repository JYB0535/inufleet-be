package com.codehows.taelimbe.store.controller;

import com.codehows.taelimbe.store.dto.IndustryResponse;
import com.codehows.taelimbe.store.dto.StoreResponse;
import com.codehows.taelimbe.store.dto.StoreUpdateRequest;
import com.codehows.taelimbe.user.dto.UserResponse;
import com.codehows.taelimbe.user.entity.User;
import com.codehows.taelimbe.store.sync.StoreSyncService;
import com.codehows.taelimbe.store.service.StoreService;
import com.codehows.taelimbe.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/stores")
public class StoreController {

    private final StoreService storeService;
    private final UserService userService;

    /**
     * 매장 목록을 페이징하여 조회합니다.
     *
     * @param page 페이지 번호 (1부터 시작, 기본값 1)
     * @param size 페이지당 항목 수 (기본값 15)
     * @return 페이징된 StoreResponse 목록
     */
    //TODO: 권한 정책 확립 후 매장 조회 -> 권한별로 제한되도록 변경
    @GetMapping
    public ResponseEntity<Page<StoreResponse>> getStores(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "15") int size) {
        return ResponseEntity.ok(storeService.findStoresPage(page - 1, size));
    }

    // 매장 직원 불러오기
    @GetMapping("/users")
    public ResponseEntity<Page<UserResponse>> getStoreUser(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) Long storeId
    ) {
        Page<User> userPage = userService.findUsersPage(page - 1, size, storeId);
        return ResponseEntity.ok(userPage.map(UserResponse::from));
    }

    @PutMapping("/{storeId}")
    public ResponseEntity<StoreResponse> updateStore(
                                                 @PathVariable Long storeId,
                                                 @RequestBody @Valid StoreUpdateRequest req
    ) {
        StoreResponse updatedDto = storeService.updateStore(storeId, req);
        return ResponseEntity.ok(updatedDto);
    }

}
