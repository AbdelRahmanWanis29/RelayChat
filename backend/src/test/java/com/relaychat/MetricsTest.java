package com.relaychat;

import com.relaychat.metrics.MetricsService;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MetricsTest {
    @Test
    void measuresDurableAcceptsAndSocketCopiesSeparately() {
        var metrics = new MetricsService();
        metrics.accepted();
        metrics.delivered(70);
        metrics.delivered(130);
        var snapshot = metrics.snapshot(4);
        assertThat(snapshot.activeConnections()).isEqualTo(4);
        assertThat(snapshot.acceptedMessages()).isOne();
        assertThat(snapshot.totalDeliveries()).isEqualTo(2);
        assertThat(snapshot.deliveriesPerSecond()).isEqualTo(.2);
        assertThat(snapshot.bytesPerSecond()).isEqualTo(20);
    }
}
