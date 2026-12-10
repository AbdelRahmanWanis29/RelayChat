package com.relaychat.service;

import com.relaychat.dto.MessageDTO;
import com.relaychat.entity.Message;
import com.relaychat.repository.*;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MessagePersistenceService {
    public static final int PAGE_SIZE = 100;
    public record Saved(MessageDTO message, boolean inserted, List<Long> deliveryUsers) {}
    public record Page(List<MessageDTO> messages, long cursor, boolean more) {}

    private final ConversationService access;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final UserRepository users;

    public MessagePersistenceService(ConversationService access, ConversationRepository conversations,
                                     MessageRepository messages, UserRepository users) {
        this.access = access;
        this.conversations = conversations;
        this.messages = messages;
        this.users = users;
    }

    @Transactional
    public Saved saveIfAbsent(long userId, long conversationId, UUID clientId, String content, Long replyTo) {
        access.requireMember(userId, conversationId);
        var conversation = conversations.lockById(conversationId).orElseThrow();
        var existing = messages.findByConversationIdAndSenderIdAndClientMessageId(conversationId, userId, clientId);
        if (existing.isPresent()) {
            Message message = existing.get();
            if (!message.getContent().equals(content) || !Objects.equals(message.getReplyTo(), replyTo)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That message ID was already used.");
            }
            return new Saved(MessageDTO.from(message), false, List.of());
        }
        if (replyTo != null && !messages.existsByConversationIdAndSequence(conversationId, replyTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The original message is unavailable in this conversation.");
        }
        Message message = new Message(conversation, users.getReferenceById(userId), clientId, conversation.nextSequence(), content, replyTo);
        return new Saved(MessageDTO.from(messages.save(message)), true, access.memberIds(conversationId));
    }

    @Transactional(readOnly = true)
    public Page after(long userId, long conversationId, long cursor) {
        access.requireMember(userId, conversationId);
        if (cursor < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid history cursor.");
        var results = messages.findByConversationIdAndSequenceGreaterThanOrderBySequence(conversationId, cursor,
            PageRequest.of(0, PAGE_SIZE + 1));
        var page = results.stream().limit(PAGE_SIZE).map(MessageDTO::from).toList();
        return new Page(page, page.isEmpty() ? cursor : page.getLast().sequence(), results.size() > PAGE_SIZE);
    }
}
