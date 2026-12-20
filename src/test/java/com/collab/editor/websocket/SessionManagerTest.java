package com.collab.editor.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class SessionManagerTest {

    private final SessionManager manager = new SessionManager(JsonMapper.builder().build());

    @Test
    void findsSessionsPerDocument() {
        WebSocketSession a = mock(WebSocketSession.class);
        WebSocketSession b = mock(WebSocketSession.class);
        manager.add("doc1", a);
        manager.add("doc2", b);
        assertEquals(Set.of(a), manager.sessionsFor("doc1"));
        assertEquals(Set.of(b), manager.sessionsFor("doc2"));
    }

    @Test
    void removeTakesSessionOutOfAllDocuments() {
        WebSocketSession a = mock(WebSocketSession.class);
        manager.add("doc1", a);
        manager.remove(a);
        assertTrue(manager.sessionsFor("doc1").isEmpty());
    }

    @Test
    void unknownDocumentHasNoSessions() {
        assertTrue(manager.sessionsFor("nothing").isEmpty());
    }
}