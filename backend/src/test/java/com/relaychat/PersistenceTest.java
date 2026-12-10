package com.relaychat;

import com.relaychat.dto.CreateGroupRequest;
import com.relaychat.repository.UserRepository;
import com.relaychat.service.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.url=jdbc:h2:mem:functional;DB_CLOSE_DELAY=-1")
class PersistenceTest {
    @Autowired AuthService auth;
    @Autowired ConversationService conversations;
    @Autowired MessagePersistenceService messages;
    @Autowired GroupService groups;
    @Autowired UserRepository users;

    @Test
    void passwordsAreHashedAndDuplicateSendsKeepOneRow() {
        long alice = auth.register("alice", "Alice", "test-password-1").id();
        long bob = auth.register("bob", "Bob", "test-password-2").id();
        assertThat(users.findById(alice).orElseThrow().getPasswordHash()).startsWith("$2").doesNotContain("test-password-1");
        assertThatThrownBy(() -> auth.login("alice", "wrong-password")).isInstanceOf(ResponseStatusException.class);
        long thread = conversations.direct(alice, bob).id();
        assertThat(conversations.direct(bob, alice).id()).isEqualTo(thread);
        var id = UUID.randomUUID();
        var first = messages.saveIfAbsent(alice, thread, id, "persist", null);
        var retry = messages.saveIfAbsent(alice, thread, id, "persist", null);
        assertThat(first.inserted()).isTrue();
        assertThat(retry.inserted()).isFalse();
        assertThat(retry.message()).isEqualTo(first.message());
        assertThat(messages.after(bob, thread, 0).messages()).containsExactly(first.message());
        var replyId = UUID.randomUUID();
        var reply = messages.saveIfAbsent(bob, thread, replyId, "reply", first.message().sequence());
        assertThat(messages.after(alice, thread, 1).messages()).containsExactly(reply.message());
        assertThat(reply.message().replyTo()).isEqualTo(first.message().sequence());
        assertThat(messages.saveIfAbsent(bob, thread, replyId, "reply", 1L).message()).isEqualTo(reply.message());
        assertThatThrownBy(() -> messages.saveIfAbsent(bob, thread, replyId, "reply", null))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        assertThatThrownBy(() -> messages.saveIfAbsent(alice, thread, UUID.randomUUID(), "invalid reply", 50L))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
    }

    @Test
    void groupsShareOneStoredMessageAcrossAuthorizedMembers() {
        long a = auth.register("gina", "Gina", "test-password-1").id();
        long b = auth.register("bruno", "Bruno", "test-password-2").id();
        long c = auth.register("cyra", "Cyra", "test-password-3").id();
        long outsider = auth.register("tariq", "Tariq", "test-password-4").id();
        long direct = conversations.direct(a, b).id();
        long group = groups.create(a, new CreateGroupRequest("Studio", List.of(b, c, b))).id();
        var saved = messages.saveIfAbsent(a, group, UUID.randomUUID(), "group message", null).message();
        assertThat(messages.after(b, group, 0).messages()).containsExactly(saved);
        assertThat(messages.after(c, group, 0).messages()).containsExactly(saved);
        assertThat(messages.after(b, direct, 0).messages()).isEmpty();
        assertThatThrownBy(() -> messages.after(outsider, group, 0)).isInstanceOf(ResponseStatusException.class);
    }
}
