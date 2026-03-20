package com.codehows.taelimbe.store.sync;

import com.codehows.taelimbe.puduapi.dto.PuduShopItem;
import com.codehows.taelimbe.store.entity.Store;
import org.springframework.stereotype.Component;

@Component
public class StoreConverter {

    /** 신규 매장 생성 */
    public Store toNewEntity(PuduShopItem item) {
        return Store.builder()
                .shopId(item.shopId())
                .shopName(item.shopName())
                .build();
    }

    /** 기존 매장 필드 업데이트 */
    public void updateEntity(Store store, PuduShopItem item) {
        store.updateShopName(item.shopName());
    }
}
