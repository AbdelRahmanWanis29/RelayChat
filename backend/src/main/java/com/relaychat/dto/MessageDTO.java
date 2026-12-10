package com.relaychat.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relaychat.entity.Message;
import java.util.UUID;

public record MessageDTO(long id, long conversationId, long senderId, UUID clientId,
                         long sequence, long sentAt, String content, @JsonInclude(JsonInclude.Include.NON_NULL) Long replyTo) {
    public static MessageDTO from(Message message) {
        return new MessageDTO(message.getId(), message.getConversation().getId(), message.getSender().getId(),
            message.getClientMessageId(), message.getSequence(), message.getSentAt(), message.getContent(), message.getReplyTo());
    }
}
