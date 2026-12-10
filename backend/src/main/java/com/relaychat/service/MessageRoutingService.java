package com.relaychat.service;

import com.relaychat.metrics.MetricsService;
import com.relaychat.protocol.MessageEnvelope.*;
import com.relaychat.websocket.ConnectionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.WebSocketSession;

@Service
public class MessageRoutingService {
    private final MessagePersistenceService messages;
    private final ConnectionManager connections;
    private final MetricsService metrics;
    private final ConversationService conversations;

    public MessageRoutingService(MessagePersistenceService messages, ConnectionManager connections, MetricsService metrics,
                                 ConversationService conversations) {
        this.messages = messages;
        this.connections = connections;
        this.metrics = metrics;
        this.conversations = conversations;
    }

    public void send(WebSocketSession socket, long userId, Send command) {
        var saved = messages.saveIfAbsent(userId, command.conversationId(), command.clientId(), command.content(), command.replyTo());
        if (saved.inserted()) {
            metrics.accepted();
            connections.broadcast(saved.deliveryUsers(), new Message(saved.message()), true);
        }
        connections.send(socket, new Ack(saved.message()));
    }

    public void typing(long userId, Typing command) {
        long id = command.conversationId();
        conversations.requireMember(userId, id);
        var others = conversations.memberIds(id).stream().filter(member -> member != userId).toList();
        connections.broadcast(others, new TypingChanged(id, userId, command.active()), false);
    }

    @TransactionalEventListener
    public void conversationCreated(ConversationService.Created event) {
        connections.broadcast(event.members(), new Conversation(event.conversationId()), false);
    }
}
