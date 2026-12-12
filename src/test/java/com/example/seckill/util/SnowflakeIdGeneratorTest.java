package com.example.seckill.util;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnowflakeIdGeneratorTest {

    @Test
    void singleThreadIdsAreUniqueAndIncreasing() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1, 1);

        long previous = generator.nextId();
        assertTrue(previous > 0, "雪花 ID 必须是正数（符号位固定为 0）");

        for (int i = 0; i < 20_000; i++) {
            long current = generator.nextId();
            assertTrue(current > previous, "同实例生成的 ID 必须严格递增");
            previous = current;
        }
    }

    @Test
    void concurrentIdsDoNotCollide() throws InterruptedException {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(3, 7);
        int threads = 8;
        int perThread = 5_000;

        Set<Long> ids = ConcurrentHashMap.newKeySet(threads * perThread);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int t = 0; t < threads; t++) {
            pool.execute(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        ids.add(generator.nextId());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(30, TimeUnit.SECONDS), "并发生成 ID 超时");
        pool.shutdownNow();

        assertEquals(threads * perThread, ids.size(), "并发下不允许出现重复 ID");
    }

    @Test
    void workerIdOutOfRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdGenerator(32, 0));
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdGenerator(0, 32));
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdGenerator(-1, 0));
    }
}
