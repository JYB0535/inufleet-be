package com.codehows.taelimbe.pudureport.sync;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class PuduSyncStatusHolder {

    private static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private final AtomicBoolean  running    = new AtomicBoolean(false);
    private final AtomicInteger  total      = new AtomicInteger(0);
    private final AtomicInteger  completed  = new AtomicInteger(0);
    private final AtomicInteger  savedCount = new AtomicInteger(0);
    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    /** 락 획득 결과와 이미터를 함께 반환 */
    public record StartResult(SseEmitter emitter, boolean started) {}

    /**
     * 글로벌 락 획득 + 이미터 등록.
     * 이미 실행 중이면 즉시 error 이벤트를 전송 후 이미터를 닫는다.
     */
    public StartResult createEmitterAndTryStart(String clientId, int totalStores) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitter.onCompletion(() -> emitters.remove(clientId));
        emitter.onTimeout(()    -> emitters.remove(clientId));
        emitter.onError(e       -> emitters.remove(clientId));

        // 이미 실행 중이면 error 이벤트 전송 후 즉시 종료
        if (!running.compareAndSet(false, true)) {
            try {
                emitter.send(SseEmitter.event().name("error")
                        .data(Map.of("running", true,
                                     "message", "이미 동기화가 진행 중입니다.")));
                emitter.complete();
            } catch (IOException ignored) {}
            return new StartResult(emitter, false);
        }

        // 락 획득 성공
        total.set(totalStores);
        completed.set(0);
        savedCount.set(0);
        emitters.put(clientId, emitter);

        // 연결 직후 초기 상태 전송
        try {
            emitter.send(SseEmitter.event().name("progress").data(buildPayload()));
        } catch (IOException e) {
            emitters.remove(clientId);
        }
        return new StartResult(emitter, true);
    }

    public boolean isRunning() { return running.get(); }

    /** 새로고침 복원용 — 현재 상태만 1회 조회 */
    public Map<String, Object> currentStatus() {
        return buildPayload();
    }

    public void onStoreCompleted(int saved) {
        completed.incrementAndGet();
        savedCount.addAndGet(saved);
        broadcast("progress", buildPayload());
    }

    public void onFinished() {
        // running을 false로 먼저 설정해야 complete 이벤트 payload에 running=false가 반영됨
        running.set(false);
        broadcast("complete", buildPayload());
    }

    public void onFailed(String message) {
        running.set(false);
        broadcast("error", Map.of("running", false, "message", message));
    }

    @Scheduled(fixedDelay = 15_000)
    public void sendHeartbeat() {
        if (!running.get() || emitters.isEmpty()) return;
        broadcast("heartbeat", "");
    }

    private void broadcast(String eventName, Object data) {
        Iterator<Map.Entry<String, SseEmitter>> it = emitters.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, SseEmitter> entry = it.next();
            try {
                entry.getValue().send(SseEmitter.event().name(eventName).data(data));
                if ("complete".equals(eventName) || "error".equals(eventName)) {
                    entry.getValue().complete();
                }
            } catch (Exception e) {
                it.remove();
            }
        }
        if ("complete".equals(eventName) || "error".equals(eventName)) {
            emitters.clear();
        }
    }

    private Map<String, Object> buildPayload() {
        int c = completed.get(), t = total.get();
        return Map.of(
            "running",    running.get(),
            "completed",  c,
            "total",      t,
            "percent",    t == 0 ? 0 : (int)(c * 100.0 / t),
            "savedCount", savedCount.get()
        );
    }
}
