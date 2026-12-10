package com.relaychat.websocket;

import com.relaychat.protocol.*;
import com.relaychat.protocol.MessageEnvelope.*;
import com.relaychat.service.*;
import java.util.List;
import org.slf4j.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler implements SubProtocolCapable {
    public static final List<String> PROTOCOLS = List.of("relay-json", "relay-compact");
    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);
    private final ProtocolRegistry protocols;
    private final ConnectionManager connections;
    private final MessageRoutingService routing;
    private final SynchronizationService sync;

    public ChatWebSocketHandler(ProtocolRegistry protocols, ConnectionManager connections,
                                MessageRoutingService routing, SynchronizationService sync) {
        this.protocols = protocols;
        this.connections = connections;
        this.routing = routing;
        this.sync = sync;
    }

    @Override
    public List<String> getSubProtocols() { return PROTOCOLS; }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        connections.connect(session, protocols.find(session.getAcceptedProtocol()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage frame) {
        if (!connections.touch(socket)) return;
        MessageEnvelope command;
        try {
            command = protocols.find(socket.getAcceptedProtocol()).decode(frame.getPayload());
        } catch (IllegalArgumentException ex) {
            connections.send(socket, new MessageEnvelope.Error("BAD_FRAME", null, ex.getMessage()));
            return;
        }
        long userId = Long.parseLong(socket.getPrincipal().getName());
        var clientId = command instanceof Send send ? send.clientId() : null;
        try {
            switch (command) {
                case Send send -> routing.send(socket, userId, send);
                case Typing typing -> routing.typing(userId, typing);
                case Sync request -> sync.replay(socket, userId, request);
                case Ping ping -> connections.send(socket, new Pong());
                default -> throw new IllegalArgumentException("Expected client command.");
            }
        } catch (ResponseStatusException ex) {
            String code = switch (ex.getStatusCode().value()) {
                case 403 -> "FORBIDDEN";
                case 409 -> "ID_CONFLICT";
                default -> "BAD_REQUEST";
            };
            connections.send(socket, new MessageEnvelope.Error(code, clientId, ex.getReason()));
        } catch (RuntimeException ex) {
            log.warn("WebSocket operation failed for account {}", userId, ex);
            connections.send(socket, new MessageEnvelope.Error("RETRY", clientId, "Temporary server error. Reconnecting."));
        }
    }

    @Override
    protected void handlePongMessage(WebSocketSession socket, PongMessage message) {
        connections.touch(socket);
    }

    @Override
    public void handleTransportError(WebSocketSession socket, Throwable failure) {
        connections.close(socket, CloseStatus.SERVER_ERROR);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession socket, CloseStatus status) {
        connections.close(socket, status);
    }
}
