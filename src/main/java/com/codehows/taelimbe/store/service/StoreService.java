package com.codehows.taelimbe.store.service;

import com.codehows.taelimbe.store.constant.DeleteStatus;
import com.codehows.taelimbe.store.dto.IndustryResponse;
import com.codehows.taelimbe.store.dto.StoreResponse;
import com.codehows.taelimbe.store.dto.StoreUpdateRequest;
import com.codehows.taelimbe.store.entity.Industry;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.IndustryRepository;
import com.codehows.taelimbe.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreService {

    private final StoreRepository storeRepository;
    private final IndustryRepository industryRepository;

    @Transactional
    public StoreResponse updateStore(Long storeId, StoreUpdateRequest req) {
        // 1. 기존 Store 엔티티 조회 및 존재 여부 확인
        Store target = storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("업데이트 대상 매장(StoreId: " + storeId + ")을 찾을 수 없습니다."));

        // 2. DTO 정보를 Entity에 반영
        if (req.getShopName() != null && !req.getShopName().isEmpty()) {
            target.updateShopName(req.getShopName());
        }

        if (req.getShopId() != null) {
            target.updateShopId(req.getShopId());
        }

        // 3. Industry (업종) 업데이트 처리
        if (req.getIndustryId() != null) {
            Industry industry = industryRepository.findById(req.getIndustryId())
                    .orElseThrow(() -> new IllegalArgumentException("업종(IndustryId: " + req.getIndustryId() + ")을 찾을 수 없습니다."));
            target.changeIndustry(industry);
        } else {
            target.changeIndustry(null);
        }

        // 4. 업데이트된 엔티티를 DTO로 변환하여 반환
        return StoreResponse.from(target);
    }

    @Transactional(readOnly = true)
    public Page<StoreResponse> findStoresPage(int page, int size) {
        Page<Store> storePage = storeRepository.findAllWithIndustry(DeleteStatus.ACTIVE, PageRequest.of(page, size, Sort.by("storeId").ascending()));
        return storePage.map(StoreResponse::from);
    }

    @Transactional(readOnly = true)
    public List<IndustryResponse> findAllIndustries() {
        return industryRepository.findAll().stream()
                .map(IndustryResponse::from)
                .toList();
    }
}
