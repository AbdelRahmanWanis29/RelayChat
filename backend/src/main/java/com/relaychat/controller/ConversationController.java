package com.relaychat.controller;

import com.relaychat.dto.ConversationDTO;
import com.relaychat.service.*;
import com.relaychat.websocket.SessionRegistry;
import java.security.Principal;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {
    public record DirectRequest(long userId) {}

    private final ConversationService conversations;
    private final MessagePersistenceService messages;
    private final SessionRegistry sessions;

    public ConversationController(ConversationService conversations, MessagePersistenceService messages,
                                  SessionRegistry sessions) {
        this.conversations = conversations;
        this.messages = messages;
        this.sessions = sessions;
    }

    @GetMapping
    List<ConversationDTO> list(Principal principal) {
        return conversations.list(Long.parseLong(principal.getName()));
    }

    @GetMapping("/{id}")
    ConversationDTO get(Principal principal, @PathVariable long id) {
        return conversations.get(Long.parseLong(principal.getName()), id);
    }

    @GetMapping("/{id}/presence")
    ResponseEntity<List<Long>> presence(Principal principal, @PathVariable long id) {
        conversations.requireMember(Long.parseLong(principal.getName()), id);
        var online = conversations.memberIds(id).stream().filter(sessions::isOnline).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(online);
    }

    @PostMapping("/direct")
    ConversationDTO direct(Principal principal, @RequestBody DirectRequest request) {
        return conversations.direct(Long.parseLong(principal.getName()), request.userId());
    }

    @GetMapping("/{id}/messages")
    MessagePersistenceService.Page messages(Principal principal, @PathVariable long id,
                                             @RequestParam(defaultValue = "0") long after) {
        return messages.after(Long.parseLong(principal.getName()), id, after);
    }
}
