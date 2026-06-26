package com.codereview.lc4j.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Configuration
public class ThreadPoolConfig {

    @Value("${review.thread-pool.core-size:2}")
    private int coreSize;
    @Value("${review.thread-pool.max-size:4}")
    private int maxSize;
    @Value("${review.thread-pool.queue-capacity:100}")
    private int queueCapacity;
    @Value("${review.thread-pool.keep-alive-seconds:60}")
    private int keepAliveSeconds;
    @Value("${review.thread-pool.await-termination-seconds:30}")
    private int awaitTerminationSeconds;

    @Bean("reviewExecutor")
    public Executor reviewExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setThreadNamePrefix("review-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(awaitTerminationSeconds);
        executor.initialize();
        log.info("审查线程池初始化: core={}, max={}, queue={}", coreSize, maxSize, queueCapacity);
        return executor;
    }
}
