package com.relaychat.protocol.compact;

import com.relaychat.dto.MessageDTO;
import com.relaychat.protocol.*;
import com.relaychat.protocol.MessageEnvelope.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.Base64;
import org.springframework.stereotype.Component;

@Component
public class CompactMessageProtocol implements MessageProtocol {
    @Override
    public String name() { return "relay-compact"; }

    @Override
    public MessageEnvelope decode(String payload) {
        ProtocolValidation.frame(payload);
        String[] parts = payload.split("\\|", 6);
        return switch (parts[0]) {
            case "S" -> {
                if (parts.length != 4 && parts.length != 5) throw new IllegalArgumentException("Wrong number of compact fields.");
                yield ProtocolValidation.send(parts[1], integer(parts[2]), unpack(parts[3]),
                    parts.length == 5 ? integer(parts[4]) : null);
            }
            case "T" -> {
                fields(parts, 3);
                boolean active = switch (parts[2]) {
                    case "0" -> false;
                    case "1" -> true;
                    default -> throw new IllegalArgumentException("Expected typing state 0 or 1.");
                };
                yield ProtocolValidation.typing(integer(parts[1]), active);
            }
            case "Y" -> {
                fields(parts, 3);
                yield ProtocolValidation.sync(integer(parts[1]), integer(parts[2]));
            }
            case "P" -> {
                fields(parts, 1);
                yield new Ping();
            }
            default -> throw new IllegalArgumentException("Unknown compact command.");
        };
    }

    @Override
    public String encode(MessageEnvelope event) {
        return switch (event) {
            case Message message -> stored("M", message.message());
            case Ack ack -> stored("A", ack.message());
            case Synced synced -> "Z|" + synced.conversationId() + "|" + synced.cursor() + "|" + (synced.more() ? "1" : "0");
            case Conversation conversation -> "C|" + conversation.conversationId();
            case TypingChanged typing -> "T|" + typing.conversationId() + "|" + typing.userId() + "|" + (typing.active() ? "1" : "0");
            case Pong pong -> "O";
            case MessageEnvelope.Error error -> "E|" + error.code() + "|"
                + (error.clientId() == null ? "" : error.clientId()) + "|" + pack(error.detail());
            default -> throw new IllegalArgumentException("Expected a server event.");
        };
    }

    private String stored(String command, MessageDTO message) {
        return command + "|" + message.id() + "|" + message.conversationId() + "|" + message.senderId() + "|"
            + message.clientId() + "|" + message.sequence() + "|" + message.sentAt() + "|" + pack(message.content())
            + (message.replyTo() == null ? "" : "|" + message.replyTo());
    }

    private String pack(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private String unpack(String text) {
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(text);
            if (!Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).equals(text)) {
                throw new IllegalArgumentException("Noncanonical Base64URL.");
            }
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException | IllegalArgumentException ex) {
            throw new IllegalArgumentException("Expected unpadded Base64URL containing UTF-8.");
        }
    }

    private long integer(String text) {
        if (!text.matches("0|[1-9][0-9]{0,15}")) throw new IllegalArgumentException("Invalid decimal field.");
        return Long.parseLong(text);
    }

    private void fields(String[] parts, int count) {
        if (parts.length != count) throw new IllegalArgumentException("Wrong number of compact fields.");
    }
}
