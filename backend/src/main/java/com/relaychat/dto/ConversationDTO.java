package com.relaychat.dto;

import com.relaychat.entity.Conversation;
import java.util.List;

public record ConversationDTO(long id, Conversation.Kind kind, String name, List<UserDTO> members) {}
