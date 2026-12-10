package com.relaychat.websocket;

import com.relaychat.metrics.MetricsService;
import com.relaychat.protocol.*;
import com.relaychat.websocket.SessionRegistry.*;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;

@Component
public class ConnectionManager {
    private final SessionRegistry sessions;
    private final MetricsService metrics;
    private final ExecutorService writers = Executors.newVirtualThreadPerTaskExecutor();

    public ConnectionManager(SessionRegistry sessions, MetricsService metrics) {
        this.sessions = sessions;
        this.metrics = metrics;
    }

    void connect(WebSocketSession socket, MessageProtocol protocol) {
        Peer peer = sessions.add(socket, protocol);
        writers.execute(() -> write(peer));
    }

    boolean touch(WebSocketSession socket) {
        Peer peer = sessions.get(socket);
        if (peer == null) return false;
        if (!peer.authenticated()) {
            close(socket, CloseStatus.POLICY_VIOLATION);
            return false;
        }
        peer.lastSeen = System.nanoTime();
        return true;
    }

    void close(WebSocketSession socket, CloseStatus status) {
        Peer peer = sessions.get(socket);
        if (peer != null && sessions.remove(peer)) {
            writers.execute(() -> closeSocket(socket, status));
        }
    }

    public void send(WebSocketSession socket, MessageEnvelope event) {
        Peer peer = sessions.get(socket);
        if (peer != null) send(peer, event, false);
    }

    public void broadcast(Collection<Long> userIds, MessageEnvelope event, boolean liveMessage) {
        for (Peer peer : sessions.all()) {
            if (userIds.contains(peer.userId)) send(peer, event, liveMessage);
        }
    }

    @Scheduled(fixedDelay = 2000)
    void heartbeat() {
        long now = System.nanoTime();
        for (Peer peer : sessions.all()) {
            if (!peer.authenticated()) close(peer.socket, CloseStatus.POLICY_VIOLATION);
            else if (now - peer.lastSeen > Duration.ofSeconds(7).toNanos()) close(peer.socket, CloseStatus.SESSION_NOT_RELIABLE);
            else enqueue(peer, new Outgoing(new PingMessage(), false));
        }
    }

    private void send(Peer peer, MessageEnvelope event, boolean liveMessage) {
        if (!peer.authenticated()) {
            close(peer.socket, CloseStatus.POLICY_VIOLATION);
            return;
        }
        enqueue(peer, new Outgoing(new TextMessage(peer.protocol.encode(event)), liveMessage));
    }

    private void enqueue(Peer peer, Outgoing outgoing) {
        if (!peer.outbound.offer(outgoing)) close(peer.socket, CloseStatus.SESSION_NOT_RELIABLE);
    }

    private void write(Peer peer) {
        try {
            while (sessions.current(peer)) {
                Outgoing item = peer.outbound.poll(1, TimeUnit.SECONDS);
                if (item == null) continue;
                if (!sessions.current(peer) || !peer.authenticated()) break;
                peer.socket.sendMessage(item.frame());
                if (item.liveMessage()) metrics.delivered(item.frame().getPayloadLength());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | IllegalStateException ex) {
            close(peer.socket, CloseStatus.SERVER_ERROR);
        } finally {
            if (sessions.remove(peer)) closeSocket(peer.socket, CloseStatus.NORMAL);
        }
    }

    private void closeSocket(WebSocketSession socket, CloseStatus status) {
        try {
            if (socket.isOpen()) socket.close(status);
        } catch (IOException | IllegalStateException ignored) {}
    }

    @PreDestroy
    void stop() {
        writers.shutdownNow();
    }
}
