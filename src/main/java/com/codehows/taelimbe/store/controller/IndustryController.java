package com.codehows.taelimbe.store.controller;

import com.codehows.taelimbe.store.dto.IndustryResponse;
import com.codehows.taelimbe.store.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/industries")
public class IndustryController {

    private final StoreService storeService;

    // 업종 불러오기
    @GetMapping
    public ResponseEntity<List<IndustryResponse>> getIndustries() {
        return ResponseEntity.ok(storeService.findAllIndustries());
    }
}
