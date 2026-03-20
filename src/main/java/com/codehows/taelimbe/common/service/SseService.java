package com.codehows.taelimbe.common.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class SseService {

    private static final long CHAT_TIMEOUT_MS = 5 * 60 * 1000L;    // 5분
    private static final long REPORT_TIMEOUT_MS = 10 * 60 * 1000L;  // 10분

    // conversationId → emitter
    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    @Value("${sse.heartbeat.interval:30000}")
    private long heartbeatInterval;

    // SSE 연결 생성 (중복 생성 방지)
    public SseEmitter createEmitter(String conversationId) {
        long timeout = conversationId.startsWith("report-") ? REPORT_TIMEOUT_MS : CHAT_TIMEOUT_MS;
        SseEmitter emitter = new SseEmitter(timeout);

        emitters.put(conversationId, emitter);

        log.info("SSE emitter created. conversationId={}, emitter={}",
                conversationId, System.identityHashCode(emitter));

        emitter.onCompletion(() -> {
            emitters.remove(conversationId);
            log.info("SSE completed. conversationId={}", conversationId);
        });

        emitter.onTimeout(() -> {
            emitters.remove(conversationId);
            log.warn("SSE timeout. conversationId={}", conversationId);
        });

        emitter.onError(e -> {
            emitters.remove(conversationId);
            log.warn("SSE error. conversationId={}", conversationId, e);
        });

        return emitter;
    }

    public void sendFinalAndComplete(String conversationId, Object data) {
        SseEmitter emitter = emitters.get(conversationId);
        if (emitter == null) {
            log.warn("SSE emitter not found. conversationId={}", conversationId);
            return;
        }

        try {
            log.info("Sending FINAL SSE event. conversationId={}", conversationId);

            emitter.send(
                    SseEmitter.event()
                            .name("message")
                            .data(data)
            );

            // 명시적 "complete" 이벤트 전송 후 즉시 완료
            emitter.send(
                    SseEmitter.event()
                            .name("complete")
                            .data("done")
            );

            emitter.complete();
        } catch (Exception e) {
            log.error("SSE final send failed. conversationId={}", conversationId, e);
        }
    }

    // named event 전송
    public void sendEvent(String conversationId, String event, Object data) {
        SseEmitter emitter = emitters.get(conversationId);

        if (emitter == null) {
            log.debug("SSE emitter not found. conversationId={}, event={}", conversationId, event);
            return;
        }

        try {
            log.info("Sending SSE event: {} -> {}", conversationId, event);
            emitter.send(
                    SseEmitter.event()
                            .name(event)
                            .data(data)
            );
        } catch (IOException e) {
            emitters.remove(conversationId);
            log.warn("SSE send failed (IO). conversationId={}, event={}", conversationId, event, e);
        } catch (IllegalStateException e) {
            emitters.remove(conversationId);
            log.warn("SSE send failed (state). conversationId={}, event={}", conversationId, event, e);
        } catch (Exception e) {
            emitters.remove(conversationId);
            log.error("SSE send failed. conversationId={}, event={}", conversationId, event, e);
        }
    }

    // SSE 정상 종료
    public void complete(String conversationId) {
        SseEmitter emitter = emitters.remove(conversationId);
        if (emitter != null) {
            try {
                emitter.complete();
            } catch (Exception ignored) {}
        }
    }

    // SSE 에러 종료
    public void completeWithError(String conversationId, Throwable error) {
        SseEmitter emitter = emitters.remove(conversationId);
        if (emitter != null) {
            try {
                emitter.completeWithError(error);
            } catch (Exception ignored) {}
        }
    }

    // 한 번 보내고 종료
    public void sendOnceAndComplete(
            String conversationId,
            String event,
            Object data
    ) {
        sendEvent(conversationId, event, data);
        complete(conversationId);
    }

    @Scheduled(fixedDelayString = "${sse.heartbeat.interval:30000}")
    public void sendHeartbeat() {
        if (emitters.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<String, SseEmitter>> iterator = emitters.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<String, SseEmitter> entry = iterator.next();

            try {
                entry.getValue().send(
                        SseEmitter.event()
                                .name("heartbeat")
                                .data("keep-alive")
                );
            } catch (Exception e) {
                iterator.remove();
                log.info("Heartbeat failed, emitter removed. conversationId={}", entry.getKey());
            }
        }
    }
}
