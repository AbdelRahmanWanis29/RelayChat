package com.relaychat.dto;

import java.util.List;

public record GroupDTO(long id, String name, List<UserDTO> members) {
    public static GroupDTO from(ConversationDTO conversation) {
        return new GroupDTO(conversation.id(), conversation.name(), conversation.members());
    }
}
