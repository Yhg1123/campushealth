package com.campus.health.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 并发编程配置：业务线程池
 *
 * <p>用途：① 看板统计用 {@code CompletableFuture} 并行聚合多个 COUNT 查询；
 * ② 登录日志等非关键链路用 {@code @Async} 异步写入 Redis，缩短接口响应时间。</p>
 *
 * <p>拒绝策略使用 {@link ThreadPoolExecutor.CallerRunsPolicy}：队列满时回退到调用线程执行，
 * 保证任务不被丢弃（统计与日志都属于"宁可慢一点也不能丢"的场景）。</p>
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    @Value("${health.async.core-pool-size:4}")
    private int corePoolSize;

    @Value("${health.async.max-pool-size:16}")
    private int maxPoolSize;

    @Value("${health.async.queue-capacity:200}")
    private int queueCapacity;

    @Value("${health.async.keep-alive-seconds:60}")
    private int keepAliveSeconds;

    @Bean("healthExecutor")
    public Executor healthExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setThreadNamePrefix("health-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        log.info("业务线程池已初始化：core={}, max={}, queue={}", corePoolSize, maxPoolSize, queueCapacity);
        return executor;
    }

    /** 定时任务线程池（预留：体检提醒、缓存预热等） */
    @Bean("healthScheduler")
    public ThreadPoolTaskScheduler healthScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("health-scheduler-");
        scheduler.initialize();
        return scheduler;
    }
}
