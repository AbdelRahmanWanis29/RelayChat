package com.relaychat.service;

import com.relaychat.dto.*;
import com.relaychat.entity.*;
import com.relaychat.repository.*;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConversationService {
    public record Created(long conversationId, List<Long> members) {}

    private final ConversationRepository conversations;
    private final ConversationMemberRepository memberships;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public ConversationService(ConversationRepository conversations, ConversationMemberRepository memberships,
                               UserRepository users, ApplicationEventPublisher events) {
        this.conversations = conversations;
        this.memberships = memberships;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ConversationDTO> list(long userId) {
        return memberships.conversationIds(userId).stream().map(id -> get(userId, id)).toList();
    }

    @Transactional(readOnly = true)
    public ConversationDTO get(long userId, long conversationId) {
        requireMember(userId, conversationId);
        return describe(conversations.findById(conversationId).orElseThrow());
    }

    @Transactional
    public ConversationDTO direct(long userId, long peerId) {
        if (userId == peerId || peerId < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose another user.");
        }
        long first = Math.min(userId, peerId);
        users.lockById(first).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        String key = first + ":" + Math.max(userId, peerId);
        return conversations.findByDirectKey(key).map(this::describe).orElseGet(() ->
            create(new Conversation(Conversation.Kind.DIRECT, null, key), List.of(userId, peerId)));
    }

    @Transactional
    public ConversationDTO create(Conversation conversation, List<Long> ids) {
        List<User> people = users.findAllById(ids);
        if (people.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "A selected user could not be found.");
        }
        conversations.save(conversation);
        memberships.saveAll(people.stream().map(user -> new ConversationMember(conversation, user)).toList());
        events.publishEvent(new Created(conversation.getId(), List.copyOf(ids)));
        return describe(conversation);
    }

    public void requireMember(long userId, long conversationId) {
        if (!memberships.existsByConversationIdAndUserId(conversationId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This conversation is private.");
        }
    }

    public List<Long> memberIds(long conversationId) {
        return memberships.participants(conversationId).stream().map(member -> member.getUser().getId()).toList();
    }

    private ConversationDTO describe(Conversation conversation) {
        List<UserDTO> people = memberships.participants(conversation.getId()).stream()
            .map(member -> UserDTO.from(member.getUser())).toList();
        return new ConversationDTO(conversation.getId(), conversation.getKind(), conversation.getName(), people);
    }
}
