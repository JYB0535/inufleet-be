package com.codehows.taelimbe.common.config;

import com.codehows.taelimbe.ai.common.context.ToolArgsContextHolder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 통합 비동기 실행자 설정.
 * 기존 RobotAsyncConfig, StoreRobotAsyncConfig, AiAsyncConfig, PuduReportAsyncConfig를 통합.
 */
@Configuration
@EnableAsync
public class AsyncExecutorConfig {

    private ThreadPoolTaskExecutor createExecutor(String prefix, int core, int max, int queue) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(queue);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setThreadNamePrefix(prefix);
        executor.initialize();
        return executor;
    }

    // AI 보고서 전용 (장시간 LLM 스트리밍, 소수 동시, ToolArgsContext 전파 필요)
    @Bean("aiReportExecutor")
    public TaskExecutor aiReportExecutor() {
        ThreadPoolTaskExecutor executor = createExecutor("ai-report-", 3, 5, 20);
        executor.setTaskDecorator(toolArgsContextDecorator());
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    // 파일 임베딩 전용 (중간 시간, SecurityContext 필요, ToolArgsContext 불필요)
    @Bean("embeddingExecutor")
    public TaskExecutor embeddingExecutor() {
        ThreadPoolTaskExecutor executor = createExecutor("embedding-", 5, 10, 30);
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    @Bean(name = "RobotSyncExecutor")
    public Executor robotSyncExecutor() {
        return createExecutor("robot-sync-", 15, 30, 200);
    }

    @Bean(name = "StoreRobotExecutor")
    public Executor storeRobotExecutor() {
        return createExecutor("store-robot-", 10, 20, 200);
    }

    @Bean(name = "PuduReportSyncExecutor")
    public Executor puduReportSyncExecutor() {
        return createExecutor("pudu-report-", 10, 20, 500);
    }

    /**
     * ToolArgsContextHolder의 CURRENT_ID를 자식 스레드에 전파하는 TaskDecorator.
     */
    private TaskDecorator toolArgsContextDecorator() {
        return runnable -> {
            String contextId = ToolArgsContextHolder.getCurrentId();
            return () -> {
                if (contextId != null) {
                    ToolArgsContextHolder.bind(contextId);
                }
                try {
                    runnable.run();
                } finally {
                    // 자식 스레드의 CURRENT_ID ThreadLocal 정리 (STORE는 유지)
                    ToolArgsContextHolder.removeCurrentId();
                }
            };
        };
    }
}
