package com.relaychat.service;

import com.relaychat.protocol.MessageEnvelope.*;
import com.relaychat.websocket.ConnectionManager;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.WebSocketSession;

@Service
public class SynchronizationService {
    private final MessagePersistenceService messages;
    private final ConnectionManager connections;

    public SynchronizationService(MessagePersistenceService messages, ConnectionManager connections) {
        this.messages = messages;
        this.connections = connections;
    }

    public void replay(WebSocketSession socket, long userId, Sync request) {
        var page = messages.after(userId, request.conversationId(), request.after());
        for (var message : page.messages()) connections.send(socket, new Message(message));
        connections.send(socket, new Synced(request.conversationId(), page.cursor(), page.more()));
    }
}
