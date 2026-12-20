package com.collab.editor.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collab.editor.operation.OperationFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class EditorWebSocketHandlerTest {

    @Mock
    private WebSocketSession session;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final SessionManager sessionManager = new SessionManager(mapper);
    private final EditorWebSocketHandler handler =
            new EditorWebSocketHandler(mapper, sessionManager, new OperationFactory(), "ot");

    @BeforeEach
    void setUp() {
        Map<String, Object> attributes = new HashMap<>();
        when(session.getAttributes()).thenReturn(attributes);
        handler.afterConnectionEstablished(session);
    }

    private String sentPayload() throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    @Test
    void joinIsAnsweredWithInit() throws Exception {
        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"join\",\"docId\":\"main\"}"));

        String payload = sentPayload();
        assertTrue(payload.contains("\"type\":\"init\""));
        assertTrue(payload.contains("\"docId\":\"main\""));
        assertTrue(payload.contains("\"revision\":0"));
        assertTrue(payload.contains("\"strategy\":\"ot\""));
        assertEquals(Set.of(session), sessionManager.sessionsFor("main"));
    }

    @Test
    void invalidJsonGivesError() throws Exception {
        handler.handleTextMessage(session, new TextMessage("not json"));
        assertTrue(sentPayload().contains("\"type\":\"error\""));
    }

    @Test
    void unknownTypeGivesError() throws Exception {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"banana\"}"));
        assertTrue(sentPayload().contains("\"type\":\"error\""));
    }

    @Test
    void invalidOperationGivesError() throws Exception {
        handler.handleTextMessage(session, new TextMessage(
                "{\"type\":\"op\",\"docId\":\"main\",\"kind\":\"insert\","
                        + "\"position\":-1,\"text\":\"X\",\"baseRevision\":0}"));
        assertTrue(sentPayload().contains("\"type\":\"error\""));
    }

    @Test
    void closingRemovesTheSession() throws Exception {
        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"join\",\"docId\":\"main\"}"));
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);
        assertTrue(sessionManager.sessionsFor("main").isEmpty());
    }
}