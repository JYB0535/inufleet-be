package com.codehows.taelimbe.store.dto;

import com.codehows.taelimbe.store.entity.Store;
import lombok.*;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreResponse {

    private Long storeId;

    private Long shopId;
    private String shopName;

    private Long industryId;
    private String industryName;

    // Entity -> DTO 변환을 위한 팩토리 메서드
    public static StoreResponse from(Store store) {
        return StoreResponse.builder()
                .storeId(store.getStoreId())
                .shopId(store.getShopId())
                .shopName(store.getShopName())
                .industryId(store.getIndustry() != null ? store.getIndustry().getIndustryId() : null)
                .industryName(store.getIndustry() != null ? store.getIndustry().getIndustryName() : null)
                .build();
    }
}
