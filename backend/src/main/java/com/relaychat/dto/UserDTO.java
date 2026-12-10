package com.relaychat.dto;

import com.relaychat.entity.User;

public record UserDTO(long id, String username, String displayName) {
    public static UserDTO from(User user) {
        return new UserDTO(user.getId(), user.getUsername(), user.getDisplayName());
    }
}
