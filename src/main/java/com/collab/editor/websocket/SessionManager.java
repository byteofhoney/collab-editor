package com.collab.editor.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

/**
 * Singleton pattern: Spring creates exactly one instance of this class
 * (the default bean scope), shared by everything that injects it.
 * Keeps track of which sessions are connected to which document.
 */
@Component
public class SessionManager {

    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    public static final String CLIENT_ID = "clientId";
    public static final String DOC_ID = "docId";

    private final ObjectMapper objectMapper;
    private final Map<String, Set<WebSocketSession>> sessionsByDoc = new ConcurrentHashMap<>();

    public SessionManager(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void add(String docId, WebSocketSession session) {
        sessionsByDoc.computeIfAbsent(docId, id -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void remove(WebSocketSession session) {
        sessionsByDoc.values().forEach(sessions -> sessions.remove(session));
    }

    public Set<WebSocketSession> sessionsFor(String docId) {
        return Set.copyOf(sessionsByDoc.getOrDefault(docId, Set.of()));
    }

    /** Sends one message. Only one thread may write to a session at a time. */
    public void send(WebSocketSession session, ServerMessage message) {
        try {
            String json = objectMapper.writeValueAsString(message);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException | IllegalStateException e) {
            log.warn("Could not send message to a session: {}", e.getMessage());
        }
    }
}