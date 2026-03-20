package com.codehows.taelimbe.puduapi;

import com.codehows.taelimbe.puduapi.dto.PuduRobotDetail;
import com.codehows.taelimbe.puduapi.dto.PuduRobotListItem;
import com.codehows.taelimbe.puduapi.dto.PuduRobotStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class PuduRobotApiClient {

    private static final String ROBOT_LIST_PATH   = "/data-open-platform-service/v1/api/robot";
    private static final String ROBOT_DETAIL_PATH = "/cleanbot-service/v1/api/open/robot/detail";
    private static final String ROBOT_STATUS_PATH = "/open-platform-service/v2/status/get_by_sn";

    private final PuduAPIClient puduAPIClient;
    private final ObjectMapper mapper;

    public List<PuduRobotListItem> fetchRobotListPage(Long shopId, int limit, int offset) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(ROBOT_LIST_PATH)
                    .queryParam("limit", limit)
                    .queryParam("offset", offset)
                    .queryParam("shop_id", shopId)
                    .toUriString();

            JsonNode arr = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data").path("list");

            if (!arr.isArray() || arr.isEmpty()) {
                return List.of();
            }

            List<PuduRobotListItem> result = new ArrayList<>(arr.size());
            for (JsonNode node : arr) {
                result.add(new PuduRobotListItem(
                        node.path("sn").asText(),
                        node.path("mac").asText(null),
                        node.path("product_code").asText(null)
                ));
            }
            return result;

        } catch (Exception e) {
            log.error("Pudu API 로봇 목록 조회 실패 — shopId:{}, offset:{}", shopId, offset, e);
            throw new PuduApiException(
                    "Pudu API 로봇 목록 조회 실패 — shopId:" + shopId + ", offset:" + offset, e);
        }
    }

    public Optional<PuduRobotDetail> fetchRobotDetail(String sn) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(ROBOT_DETAIL_PATH)
                    .queryParam("sn", sn)
                    .toUriString();

            JsonNode data = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data");

            return Optional.of(new PuduRobotDetail(
                    data.path("nickname").asText(null),
                    data.path("battery").asInt(),
                    data.path("online").asBoolean(),
                    data.path("cleanbot").path("clean").path("status").asInt()
            ));

        } catch (Exception e) {
            log.warn("로봇 상세 정보 조회 실패 — sn:{}", sn, e);
            return Optional.empty();
        }
    }

    public Optional<PuduRobotStatus> fetchRobotStatus(String sn) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(ROBOT_STATUS_PATH)
                    .queryParam("sn", sn)
                    .toUriString();

            JsonNode data = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data");

            return Optional.of(new PuduRobotStatus(
                    data.path("is_charging").asInt() == 1
            ));

        } catch (Exception e) {
            log.warn("로봇 상태 조회 실패 — sn:{}", sn, e);
            return Optional.empty();
        }
    }
}
