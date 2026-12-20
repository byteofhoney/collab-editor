package com.collab.editor.config;

import com.collab.editor.websocket.EditorWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final EditorWebSocketHandler handler;

    public WebSocketConfig(EditorWebSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Any origin is allowed because it only runs on a local network
        registry.addHandler(handler, "/ws/editor").setAllowedOrigins("*");
    }
}