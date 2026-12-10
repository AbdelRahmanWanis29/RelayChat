package com.relaychat.protocol;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class ProtocolRegistry {
    private final Map<String, MessageProtocol> codecs;

    public ProtocolRegistry(List<MessageProtocol> codecs) {
        this.codecs = codecs.stream().collect(Collectors.toUnmodifiableMap(MessageProtocol::name, Function.identity()));
    }

    public MessageProtocol find(String name) {
        var codec = codecs.get(name);
        if (codec == null) throw new IllegalArgumentException("Choose relay-json or relay-compact.");
        return codec;
    }
}
