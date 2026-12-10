package com.relaychat.protocol.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import com.relaychat.protocol.*;
import com.relaychat.protocol.MessageEnvelope.*;
import org.springframework.stereotype.Component;

@Component
public class JsonMessageProtocol implements MessageProtocol {
    private final ObjectMapper mapper;
    private final ObjectReader reader;

    public JsonMessageProtocol(ObjectMapper mapper) {
        this.mapper = mapper;
        this.reader = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
            DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
    }

    @Override
    public String name() { return "relay-json"; }

    @Override
    public MessageEnvelope decode(String payload) {
        ProtocolValidation.frame(payload);
        try {
            JsonNode node = reader.readTree(payload);
            return switch (string(node, "type")) {
                case "SEND" -> {
                    fields(node, node.has("replyTo") ? 5 : 4);
                    yield ProtocolValidation.send(string(node, "clientId"), integer(node, "conversationId"),
                        string(node, "content"), node.has("replyTo") ? integer(node, "replyTo") : null);
                }
                case "TYPING" -> {
                    fields(node, 3);
                    if (!node.path("active").isBoolean()) throw new IllegalArgumentException("Expected boolean field active.");
                    yield ProtocolValidation.typing(integer(node, "conversationId"), node.path("active").booleanValue());
                }
                case "SYNC" -> {
                    fields(node, 3);
                    yield ProtocolValidation.sync(integer(node, "conversationId"), integer(node, "after"));
                }
                case "PING" -> {
                    fields(node, 1);
                    yield new Ping();
                }
                default -> throw new IllegalArgumentException("Unknown JSON command.");
            };
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Malformed JSON.");
        }
    }

    @Override
    public String encode(MessageEnvelope event) {
        var node = mapper.createObjectNode();
        switch (event) {
            case Message message -> node.put("type", "MESSAGE").set("message", mapper.valueToTree(message.message()));
            case Ack ack -> node.put("type", "ACK").set("message", mapper.valueToTree(ack.message()));
            case Synced synced -> node.put("type", "SYNCED").put("conversationId", synced.conversationId())
                .put("cursor", synced.cursor()).put("more", synced.more());
            case Conversation conversation -> node.put("type", "CONVERSATION").put("conversationId", conversation.conversationId());
            case TypingChanged typing -> node.put("type", "TYPING").put("conversationId", typing.conversationId())
                .put("userId", typing.userId()).put("active", typing.active());
            case Pong pong -> node.put("type", "PONG");
            case MessageEnvelope.Error error -> node.put("type", "ERROR").put("code", error.code())
                .put("clientId", error.clientId() == null ? null : error.clientId().toString()).put("detail", error.detail());
            default -> throw new IllegalArgumentException("Expected a server event.");
        }
        return node.toString();
    }

    private String string(JsonNode node, String key) {
        if (!node.path(key).isTextual()) throw new IllegalArgumentException("Expected string field " + key + ".");
        return node.path(key).asText();
    }

    private long integer(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isIntegralNumber() || !value.canConvertToLong()) {
            throw new IllegalArgumentException("Expected integer field " + key + ".");
        }
        return value.longValue();
    }

    private void fields(JsonNode node, int count) {
        if (node.size() != count) throw new IllegalArgumentException("Unexpected JSON fields.");
    }
}
