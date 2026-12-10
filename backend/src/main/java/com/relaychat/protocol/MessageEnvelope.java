package com.relaychat.protocol;

import com.relaychat.dto.MessageDTO;
import java.util.UUID;

public sealed interface MessageEnvelope {
    record Send(UUID clientId, long conversationId, String content, Long replyTo) implements MessageEnvelope {}
    record Typing(long conversationId, boolean active) implements MessageEnvelope {}
    record TypingChanged(long conversationId, long userId, boolean active) implements MessageEnvelope {}
    record Sync(long conversationId, long after) implements MessageEnvelope {}
    record Ping() implements MessageEnvelope {}
    record Message(MessageDTO message) implements MessageEnvelope {}
    record Ack(MessageDTO message) implements MessageEnvelope {}
    record Synced(long conversationId, long cursor, boolean more) implements MessageEnvelope {}
    record Conversation(long conversationId) implements MessageEnvelope {}
    record Pong() implements MessageEnvelope {}
    record Error(String code, UUID clientId, String detail) implements MessageEnvelope {}
}
