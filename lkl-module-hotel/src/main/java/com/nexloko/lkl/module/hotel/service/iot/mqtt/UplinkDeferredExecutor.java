package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import javax.annotation.PreDestroy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** 将 Mongo 日志、状态影子、属性历史移出 C4/01 B0/B1 的 ACK 关键事务。 */
@Slf4j
@Component
public class UplinkDeferredExecutor {
    private final AtomicInteger sequence = new AtomicInteger();
    private final ThreadPoolExecutor executor;

    public UplinkDeferredExecutor(
            @Value("${lkl.self-iot.remote-unlock.projection-workers:4}") int workers,
            @Value("${lkl.self-iot.remote-unlock.projection-queue-capacity:1024}") int queueCapacity) {
        int threadCount = Math.max(1, Math.min(16, workers));
        int capacity = Math.max(16, Math.min(10000, queueCapacity));
        executor = new ThreadPoolExecutor(threadCount, threadCount, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity),
                r -> {
                    Thread t = new Thread(r, "lkl-uplink-projection-" + sequence.incrementAndGet());
                    t.setDaemon(true);
                    return t;
                },
                // 状态投影不能无声丢失，队列满时执行任务的线程承担背压。
                new ThreadPoolExecutor.CallerRunsPolicy());
    }

    public void execute(Runnable task) {
        executor.execute(() -> {
            try { task.run(); }
            catch (RuntimeException ex) { log.error("[MQTT后置投影][执行失败，原始事件已落库，可据事件表补偿]", ex); }
        });
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }
}
