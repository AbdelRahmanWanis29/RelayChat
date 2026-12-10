package com.relaychat.metrics;

import java.util.concurrent.atomic.LongAdder;
import org.springframework.stereotype.Service;

@Service
public class MetricsService {
    private static final int WINDOW = 10;
    private final long[] times = new long[WINDOW];
    private final long[] deliveries = new long[WINDOW];
    private final long[] bytes = new long[WINDOW];
    private final LongAdder accepted = new LongAdder();
    private final LongAdder totalDeliveries = new LongAdder();

    public record Snapshot(int activeConnections, double deliveriesPerSecond, double bytesPerSecond,
                           long acceptedMessages, long totalDeliveries) {}

    public void accepted() { accepted.increment(); }

    public synchronized void delivered(int size) {
        long second = System.currentTimeMillis() / 1000;
        int slot = (int) (second % WINDOW);
        if (times[slot] != second) {
            times[slot] = second;
            deliveries[slot] = 0;
            bytes[slot] = 0;
        }
        deliveries[slot]++;
        bytes[slot] += size;
        totalDeliveries.increment();
    }

    public synchronized Snapshot snapshot(int activeConnections) {
        long second = System.currentTimeMillis() / 1000;
        long count = 0;
        long volume = 0;
        for (int slot = 0; slot < WINDOW; slot++) {
            if (second - times[slot] < WINDOW) {
                count += deliveries[slot];
                volume += bytes[slot];
            }
        }
        return new Snapshot(activeConnections, count / (double) WINDOW, volume / (double) WINDOW,
            accepted.sum(), totalDeliveries.sum());
    }
}
