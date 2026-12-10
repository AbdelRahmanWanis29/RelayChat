package com.relaychat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.relaychat.dto.MessageDTO;
import com.relaychat.protocol.MessageEnvelope;
import com.relaychat.protocol.compact.CompactMessageProtocol;
import com.relaychat.protocol.json.JsonMessageProtocol;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ProtocolTest {
    private static final UUID ID = UUID.fromString("70248d4e-7e80-4ced-9dbe-b89600d288fc");
    private static final String TEXT = "مرحبا | \"quotes\" {braces} \\n\nline\t😀 ";
    private final ObjectMapper mapper = new ObjectMapper();
    private final JsonMessageProtocol json = new JsonMessageProtocol(mapper);
    private final CompactMessageProtocol compact = new CompactMessageProtocol();

    @Test
    void distinctGrammarsDecodeToTheSameCommand() throws Exception {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(TEXT.getBytes(StandardCharsets.UTF_8));
        String object = "{\"type\":\"SEND\",\"conversationId\":7,\"clientId\":\"" + ID + "\",\"content\":"
            + mapper.writeValueAsString(TEXT) + "}";
        assertThat(json.decode(object)).isEqualTo(new MessageEnvelope.Send(ID, 7, TEXT, null));
        assertThat(compact.decode("S|" + ID + "|7|" + encoded)).isEqualTo(json.decode(object));
        var message = new MessageEnvelope.Message(new MessageDTO(1, 7, 2, ID, 1, 10, TEXT, null));
        assertThat(mapper.readTree(json.encode(message)).path("message").path("content").asText()).isEqualTo(TEXT);
        assertThat(compact.encode(message)).endsWith("|" + encoded);
        assertThat(json.decode(object.substring(0, object.length() - 1) + ",\"replyTo\":4}"))
            .isEqualTo(compact.decode("S|" + ID + "|7|" + encoded + "|4"));
    }

    @Test
    void malformedFramesAreRejectedBeforeRouting() {
        assertThatIllegalArgumentException().isThrownBy(() -> json.decode("{\"type\":\"PING\",\"type\":\"PING\"}"));
        assertThatIllegalArgumentException().isThrownBy(() -> json.decode("{\"type\":\"PING\"} []"));
        assertThatIllegalArgumentException().isThrownBy(() -> compact.decode("P|"));
        assertThatIllegalArgumentException().isThrownBy(() -> compact.decode("S|" + ID + "|7|_w"));
        assertThatIllegalArgumentException().isThrownBy(() -> compact.decode("Y|8|-1"));
        assertThatIllegalArgumentException().isThrownBy(() -> compact.decode("T|7|2"));
        assertThatIllegalArgumentException().isThrownBy(() -> json.decode("{\"type\":\"TYPING\",\"conversationId\":7,\"active\":1}"));
    }
}
