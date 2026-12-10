package com.relaychat.service;

import com.relaychat.dto.*;
import com.relaychat.entity.Conversation;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupService {
    private final ConversationService conversations;

    public GroupService(ConversationService conversations) {
        this.conversations = conversations;
    }

    public GroupDTO create(long creator, CreateGroupRequest request) {
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isBlank() || name.length() > 48 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a group name of 1–48 characters.");
        }
        if (request.memberIds() == null || request.memberIds().size() > 23
                || request.memberIds().stream().anyMatch(id -> id == null || id < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose up to 23 people.");
        }
        var members = new LinkedHashSet<Long>();
        members.add(creator);
        members.addAll(request.memberIds());
        if (members.size() < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose at least two other people.");
        }
        return GroupDTO.from(conversations.create(new Conversation(Conversation.Kind.GROUP, name, null), List.copyOf(members)));
    }
}
