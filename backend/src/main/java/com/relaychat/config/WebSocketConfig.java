package com.relaychat.config;

import com.relaychat.protocol.ProtocolValidation;
import com.relaychat.websocket.ChatWebSocketHandler;
import java.util.Arrays;
import java.util.Map;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.http.server.*;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    public static final String HTTP_SESSION = "relayHttpSession";
    private final ChatWebSocketHandler handler;

    public WebSocketConfig(ChatWebSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws").addInterceptors(new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                           WebSocketHandler handler, Map<String, Object> attributes) {
                if (!(request instanceof ServletServerHttpRequest servlet) || request.getPrincipal() == null) {
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return false;
                }
                var protocols = request.getHeaders().getOrEmpty("Sec-WebSocket-Protocol");
                boolean supported = protocols.stream().flatMap(line -> Arrays.stream(line.split(",")))
                    .map(String::strip).anyMatch(ChatWebSocketHandler.PROTOCOLS::contains);
                if (!supported) {
                    response.setStatusCode(HttpStatus.BAD_REQUEST);
                    return false;
                }
                attributes.put(HTTP_SESSION, servlet.getServletRequest().getSession(false));
                return true;
            }

            @Override
            public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler handler, Exception exception) {}
        });
    }

    @Bean
    ServletServerContainerFactoryBean socketBuffer() {
        var container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(ProtocolValidation.MAX_FRAME);
        container.setAsyncSendTimeout(4000L);
        return container;
    }
}
