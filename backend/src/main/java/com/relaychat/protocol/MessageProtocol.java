package com.relaychat.protocol;

public interface MessageProtocol {
    String name();
    MessageEnvelope decode(String payload);
    String encode(MessageEnvelope event);
}
