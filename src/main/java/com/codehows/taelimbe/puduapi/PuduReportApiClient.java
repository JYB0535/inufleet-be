package com.codehows.taelimbe.puduapi;

import com.codehows.taelimbe.puduapi.PuduAPIClient;
import com.codehows.taelimbe.puduapi.dto.PuduReportDetail;
import com.codehows.taelimbe.puduapi.dto.PuduReportListItem;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class PuduReportApiClient {

    private static final String REPORT_LIST_PATH   = "/data-board/v1/log/clean_task/query_list";
    private static final String REPORT_DETAIL_PATH = "/data-board/v1/log/clean_task/query";
    private static final ZoneId SYSTEM_ZONE = ZoneId.systemDefault();

    private final PuduAPIClient puduAPIClient;
    private final ObjectMapper mapper;

    public List<PuduReportListItem> fetchReportListPage(
            Long shopId, LocalDateTime startTime, LocalDateTime endTime,
            int tzOffset, int offset, int limit) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(REPORT_LIST_PATH)
                    .queryParam("start_time", toEpoch(startTime))
                    .queryParam("end_time", toEpoch(endTime))
                    .queryParam("shop_id", shopId)
                    .queryParam("offset", offset)
                    .queryParam("limit", limit)
                    .queryParam("timezone_offset", tzOffset)
                    .toUriString();

            JsonNode listNode = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data").path("list");

            if (!listNode.isArray() || listNode.isEmpty()) {
                return List.of();
            }

            List<PuduReportListItem> result = new ArrayList<>(listNode.size());
            for (JsonNode node : listNode) {
                Long reportId = safeLong(node.path("report_id").asText());
                if (reportId == null) continue;
                result.add(new PuduReportListItem(
                        node.path("sn").asText(),
                        reportId
                ));
            }
            return result;

        } catch (Exception e) {
            log.error("Pudu API 보고서 목록 조회 실패 - shopId={}, offset={}", shopId, offset, e);
            return List.of();
        }
    }

    public Optional<PuduReportDetail> fetchReportDetail(
            String sn, Long reportId,
            LocalDateTime startTime, LocalDateTime endTime,
            int tzOffset, Long shopId) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(puduAPIClient.getBaseUrl())
                    .path(REPORT_DETAIL_PATH)
                    .queryParam("sn", sn)
                    .queryParam("report_id", reportId)
                    .queryParam("start_time", toEpoch(startTime))
                    .queryParam("end_time", toEpoch(endTime))
                    .queryParam("timezone_offset", tzOffset)
                    .queryParam("shop_id", shopId)
                    .toUriString();

            JsonNode data = mapper.readTree(
                    puduAPIClient.callPuduAPI(url).getBody()
            ).path("data");

            Map<String, String> floor = parseFloor(data);

            return Optional.of(new PuduReportDetail(
                    data.path("status").asInt(),
                    epochToLocalDateTime(data.path("start_time").asLong()),
                    epochToLocalDateTime(data.path("end_time").asLong()),
                    data.path("clean_time").asDouble() > 0 ? data.path("clean_time").floatValue() : null,
                    data.path("task_area").asDouble() > 0 ? data.path("task_area").floatValue() : null,
                    data.path("clean_area").asDouble() > 0 ? data.path("clean_area").floatValue() : null,
                    data.path("mode").asInt(),
                    data.path("cost_battery").asLong(),
                    data.path("cost_water").asLong(),
                    floor.get("mapName"),
                    floor.get("mapUrl")
            ));

        } catch (Exception e) {
            log.error("Pudu API 보고서 상세 조회 실패 - sn={}, reportId={}", sn, reportId, e);
            return Optional.empty();
        }
    }

    private Map<String, String> parseFloor(JsonNode data) {
        Map<String, String> floor = new HashMap<>();
        try {
            JsonNode floorList = data.path("floor_list");

            if (floorList.isArray() && !floorList.isEmpty()) {
                JsonNode f = floorList.get(0);
                floor.put("mapName", f.path("map_name").asText());
                floor.put("mapUrl", extractMapUrl(f));
            } else if (floorList.isTextual()) {
                String floorStr = floorList.asText();
                JsonNode parsed = mapper.readTree(floorStr);
                if (parsed.isArray() && !parsed.isEmpty()) {
                    JsonNode f = parsed.get(0);
                    floor.put("mapName", f.path("map_name").asText());
                    floor.put("mapUrl", extractMapUrl(f));
                }
            }
        } catch (Exception e) {
            log.warn("Floor list parsing failed: {}", e.getMessage());
        }
        return floor.isEmpty() ? Map.of("mapName", "", "mapUrl", "") : floor;
    }

    private static String extractMapUrl(JsonNode floorEntry) {
        String url = floorEntry.path("task_result_url").asText();
        return (url == null || url.isEmpty())
                ? floorEntry.path("task_local_url").asText() : url;
    }

    private static LocalDateTime epochToLocalDateTime(long epoch) {
        if (epoch <= 0) return null;
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epoch), SYSTEM_ZONE);
    }

    private static Long toEpoch(LocalDateTime t) {
        return t.atZone(SYSTEM_ZONE).toEpochSecond();
    }

    private static Long safeLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            log.warn("reportId 파싱 실패, 값='{}'", s);
            return null;
        }
    }
}
