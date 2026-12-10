package com.relaychat.protocol;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ProtocolValidation {
    public static final int MAX_FRAME = 32768;
    private static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;
    private static final Pattern UUID_FORMAT = Pattern.compile("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private ProtocolValidation() {}

    public static MessageEnvelope.Send send(String clientId, long conversationId, String content, Long replyTo) {
        if (!UUID_FORMAT.matcher(clientId).matches()) throw new IllegalArgumentException("Invalid client UUID.");
        number(conversationId, 1);
        if (content.isBlank() || content.length() > 4000 || !StandardCharsets.UTF_8.newEncoder().canEncode(content)) {
            throw new IllegalArgumentException("Write a message of 1–4000 UTF-16 units with at least one visible character.");
        }
        if (replyTo != null) number(replyTo, 1);
        return new MessageEnvelope.Send(UUID.fromString(clientId), conversationId, content, replyTo);
    }

    public static MessageEnvelope.Typing typing(long conversationId, boolean active) {
        return new MessageEnvelope.Typing(number(conversationId, 1), active);
    }

    public static MessageEnvelope.Sync sync(long conversationId, long after) {
        return new MessageEnvelope.Sync(number(conversationId, 1), number(after, 0));
    }

    public static void frame(String text) {
        if (text.length() > MAX_FRAME) throw new IllegalArgumentException("Frame is too large.");
    }

    private static long number(long value, long min) {
        if (value < min || value > MAX_SAFE_INTEGER) throw new IllegalArgumentException("Number out of range.");
        return value;
    }
}
