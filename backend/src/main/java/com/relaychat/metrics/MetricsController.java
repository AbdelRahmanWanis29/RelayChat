package com.relaychat.metrics;

import com.relaychat.websocket.SessionRegistry;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {
    private final MetricsService metrics;
    private final SessionRegistry sessions;

    public MetricsController(MetricsService metrics, SessionRegistry sessions) {
        this.metrics = metrics;
        this.sessions = sessions;
    }

    @GetMapping
    MetricsService.Snapshot current() {
        return metrics.snapshot(sessions.count());
    }
}
