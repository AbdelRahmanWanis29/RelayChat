package com.relaychat.websocket;

import com.relaychat.config.WebSocketConfig;
import com.relaychat.protocol.MessageProtocol;
import jakarta.servlet.http.HttpSession;
import java.util.Collection;
import java.util.concurrent.*;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;

@Component
public class SessionRegistry {
    record Outgoing(WebSocketMessage<?> frame, boolean liveMessage) {}

    static class Peer {
        final WebSocketSession socket;
        final long userId;
        final MessageProtocol protocol;
        final BlockingQueue<Outgoing> outbound = new ArrayBlockingQueue<>(256);
        volatile long lastSeen = System.nanoTime();

        Peer(WebSocketSession socket, MessageProtocol protocol) {
            this.socket = socket;
            this.userId = Long.parseLong(socket.getPrincipal().getName());
            this.protocol = protocol;
        }

        boolean authenticated() {
            Object session = socket.getAttributes().get(WebSocketConfig.HTTP_SESSION);
            if (!(session instanceof HttpSession httpSession)) return false;
            try {
                httpSession.getCreationTime();
                return true;
            } catch (IllegalStateException invalidated) {
                return false;
            }
        }
    }

    private final ConcurrentMap<String, Peer> peers = new ConcurrentHashMap<>();

    Peer add(WebSocketSession socket, MessageProtocol protocol) {
        var peer = new Peer(socket, protocol);
        peers.put(socket.getId(), peer);
        return peer;
    }

    Peer get(WebSocketSession socket) { return peers.get(socket.getId()); }
    boolean current(Peer peer) { return peers.get(peer.socket.getId()) == peer; }
    boolean remove(Peer peer) { return peers.remove(peer.socket.getId(), peer); }
    Collection<Peer> all() { return peers.values(); }
    public int count() { return peers.size(); }

    public boolean isOnline(long userId) {
        return peers.values().stream().anyMatch(peer ->
            peer.userId == userId && peer.socket.isOpen() && peer.authenticated());
    }
}
