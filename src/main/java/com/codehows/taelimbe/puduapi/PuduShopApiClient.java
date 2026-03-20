package com.codehows.taelimbe.puduapi;

import com.codehows.taelimbe.puduapi.PuduAPIClient;
import com.codehows.taelimbe.puduapi.dto.PuduShopItem;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class PuduShopApiClient {

    private static final String SHOP_PATH = "/data-open-platform-service/v1/api/shop";

    private final PuduAPIClient puduAPIClient;
    private final ObjectMapper mapper;

    public List<PuduShopItem> fetchShops(int limit, int offset) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(SHOP_PATH)
                    .queryParam("limit", limit)
                    .queryParam("offset", offset)
                    .toUriString();

            JsonNode list = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data").path("list");

            if (!list.isArray() || list.isEmpty()) {
                return List.of();
            }

            List<PuduShopItem> result = new ArrayList<>(list.size());
            for (JsonNode node : list) {
                result.add(new PuduShopItem(
                        node.path("shop_id").asLong(),
                        node.path("shop_name").asText()
                ));
            }
            return result;

        } catch (Exception e) {
            log.error("Pudu API 매장 목록 조회 실패 — limit:{}, offset:{}", limit, offset, e);
            throw new RuntimeException("Pudu API 매장 목록 조회 실패", e);
        }
    }
}
