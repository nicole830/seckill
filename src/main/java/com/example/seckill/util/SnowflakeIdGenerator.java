package com.example.seckill.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 雪花算法 ID 生成器：64 位、全局唯一、整体趋势递增。
 *
 * <p>位布局（从高位到低位）：
 * <pre>
 * 0 | 41 位时间戳(ms) | 5 位机房号 | 5 位机器号 | 12 位序列号
 * </pre>
 * 单节点每毫秒最多 4096 个 ID，41 位时间戳从自定义纪元起可用约 69 年。
 *
 * <p>相比数据库 AUTO_INCREMENT：不依赖单库自增锁，多实例/分库分表也能保证唯一；
 * 相比 UUID：64 位定长、趋势递增，作为聚簇主键时页分裂少，二级索引也更小。
 */
@Component
public class SnowflakeIdGenerator {

    /** 自定义纪元：2024-01-01 00:00:00 (UTC+8)，纪元越晚可用的年限越长 */
    private static final long EPOCH = 1704038400000L;

    private static final long WORKER_BITS = 5L;
    private static final long DATACENTER_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long MAX_WORKER_ID = ~(-1L << WORKER_BITS);          // 31
    private static final long MAX_DATACENTER_ID = ~(-1L << DATACENTER_BITS);  // 31
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);        // 4095

    private static final long WORKER_SHIFT = SEQUENCE_BITS;                        // 12
    private static final long DATACENTER_SHIFT = SEQUENCE_BITS + WORKER_BITS;      // 17
    private static final long TIMESTAMP_SHIFT = DATACENTER_SHIFT + DATACENTER_BITS; // 22

    /** 可容忍的时钟回拨毫秒数，超过就直接失败，避免生成重复 ID */
    private static final long MAX_BACKWARD_MS = 5L;

    private final long workerId;
    private final long datacenterId;

    private long sequence = 0L;
    private long lastTimestamp = -1L;

    public SnowflakeIdGenerator(@Value("${snowflake.worker-id:0}") long workerId,
                                @Value("${snowflake.datacenter-id:0}") long datacenterId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("snowflake.worker-id 必须在 0~" + MAX_WORKER_ID + " 之间");
        }
        if (datacenterId < 0 || datacenterId > MAX_DATACENTER_ID) {
            throw new IllegalArgumentException("snowflake.datacenter-id 必须在 0~" + MAX_DATACENTER_ID + " 之间");
        }
        this.workerId = workerId;
        this.datacenterId = datacenterId;
    }

    /**
     * 生成下一个 ID。synchronized 保证同一实例内多线程不会拿到重复序列号。
     */
    public synchronized long nextId() {
        long timestamp = System.currentTimeMillis();

        if (timestamp < lastTimestamp) {
            long offset = lastTimestamp - timestamp;
            if (offset > MAX_BACKWARD_MS) {
                throw new IllegalStateException("系统时钟回拨 " + offset + "ms，拒绝生成 ID");
            }
            // 小幅回拨：等到追平上一毫秒再继续，宁可慢几毫秒也不发重复 ID
            sleep(offset);
            timestamp = System.currentTimeMillis();
            if (timestamp < lastTimestamp) {
                throw new IllegalStateException("系统时钟回拨，等待后仍未追平，拒绝生成 ID");
            }
        }

        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                // 本毫秒 4096 个序列号用尽，自旋到下一毫秒
                timestamp = waitNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0L;
        }

        lastTimestamp = timestamp;

        return ((timestamp - EPOCH) << TIMESTAMP_SHIFT)
                | (datacenterId << DATACENTER_SHIFT)
                | (workerId << WORKER_SHIFT)
                | sequence;
    }

    /**
     * 便捷方法：订单号这类对外展示的标识直接用十进制字符串，避免前端 JS 精度丢失。
     */
    public String nextIdStr() {
        return Long.toString(nextId());
    }

    private long waitNextMillis(long lastTimestamp) {
        long timestamp = System.currentTimeMillis();
        while (timestamp <= lastTimestamp) {
            timestamp = System.currentTimeMillis();
        }
        return timestamp;
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待时钟追平被中断", e);
        }
    }
}
