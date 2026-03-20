package com.codehows.taelimbe.store.sync;

import com.codehows.taelimbe.puduapi.PuduShopApiClient;
import com.codehows.taelimbe.puduapi.dto.PuduShopItem;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreSyncService {

    @Value("${pudu.store.page-size}")
    private int storePageSize;

    private final StoreRepository storeRepository;
    private final PuduShopApiClient puduShopApiClient;
    private final StoreConverter converter;

    /**
     * Pudu API에서 Store 목록을 HMAC 인증으로 동기화하여 DB에 저장
     *
     * @return 저장된 Store 개수
     */
    @Transactional
    public int syncAllStores() {
        int newCount = 0;
        int offset = 0;
        int limit = storePageSize;

        Map<Long, Store> existingMap = storeRepository.findAll().stream()
                .collect(Collectors.toMap(Store::getShopId, s -> s));

        while (true) {
            List<PuduShopItem> shops = puduShopApiClient.fetchShops(limit, offset);

            if (shops.isEmpty()) {
                break;
            }

            List<Store> toSave = new ArrayList<>();
            for (PuduShopItem item : shops) {
                Store store = existingMap.get(item.shopId());
                if (store == null) {
                    store = converter.toNewEntity(item);
                    newCount++;
                } else {
                    converter.updateEntity(store, item);
                }
                toSave.add(store);
            }
            storeRepository.saveAll(toSave);

            offset += limit;
        }

        return newCount;
    }
}
