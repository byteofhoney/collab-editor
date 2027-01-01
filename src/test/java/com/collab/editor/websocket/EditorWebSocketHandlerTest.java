package com.collab.editor.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collab.editor.model.TextDocument;
import com.collab.editor.operation.OperationFactory;
import com.collab.editor.service.DocumentFacade;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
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

    @Mock
    private DocumentFacade facade;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final SessionManager sessionManager = new SessionManager(mapper);
    private EditorWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        handler = new EditorWebSocketHandler(mapper, sessionManager,
                new OperationFactory(), facade, "lww");
        Map<String, Object> attributes = new HashMap<>();
        when(session.getAttributes()).thenReturn(attributes);
        handler.afterConnectionEstablished(session);
    }

    /** The real facade calls the callback while it holds its lock. The mock just calls it. */
    private void facadeJoinsWith(TextDocument document) {
        doAnswer(invocation -> {
            Consumer<TextDocument> onJoined = invocation.getArgument(1);
            onJoined.accept(document);
            return null;
        }).when(facade).join(eq(document.getId()), any());
    }

    private void facadeAppliesWithRevision(int revision) {
        when(facade.applyEdit(any(), any())).thenAnswer(invocation -> {
            IntConsumer onApplied = invocation.getArgument(1);
            onApplied.accept(revision);
            return revision;
        });
    }

    private String sentPayload() throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    @Test
    void joinIsAnsweredWithInit() throws Exception {
        facadeJoinsWith(TextDocument.empty("main"));

        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"join\",\"docId\":\"main\"}"));

        String payload = sentPayload();
        assertTrue(payload.contains("\"type\":\"init\""));
        assertTrue(payload.contains("\"docId\":\"main\""));
        assertTrue(payload.contains("\"revision\":0"));
        assertTrue(payload.contains("\"strategy\":\"lww\""));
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
    void closingRemovesTheSession() {
        facadeJoinsWith(TextDocument.empty("main"));
        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"join\",\"docId\":\"main\"}"));

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        assertTrue(sessionManager.sessionsFor("main").isEmpty());
    }

    @Test
    void opAfterJoinIsAcknowledged() throws Exception {
        facadeJoinsWith(TextDocument.empty("main"));
        facadeAppliesWithRevision(1);

        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"join\",\"docId\":\"main\"}"));
        handler.handleTextMessage(session, new TextMessage(
                "{\"type\":\"op\",\"docId\":\"main\",\"kind\":\"insert\","
                        + "\"position\":0,\"text\":\"X\",\"baseRevision\":0}"));

        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, times(2)).sendMessage(captor.capture());
        List<TextMessage> sent = captor.getAllValues();
        assertTrue(sent.get(1).getPayload().contains("\"type\":\"ack\""));
        assertTrue(sent.get(1).getPayload().contains("\"revision\":1"));
    }

    @Test
    void opWithoutJoinGivesError() throws Exception {
        handler.handleTextMessage(session, new TextMessage(
                "{\"type\":\"op\",\"docId\":\"main\",\"kind\":\"insert\","
                        + "\"position\":0,\"text\":\"X\",\"baseRevision\":0}"));
        assertTrue(sentPayload().contains("\"type\":\"error\""));
    }
}