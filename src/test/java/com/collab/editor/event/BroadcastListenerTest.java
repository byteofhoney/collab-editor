package com.collab.editor.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collab.editor.operation.InsertOperation;
import com.collab.editor.websocket.ServerMessage;
import com.collab.editor.websocket.SessionManager;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.WebSocketSession;

@ExtendWith(MockitoExtension.class)
class BroadcastListenerTest {

    @Mock
    private SessionManager sessionManager;

    @Mock
    private WebSocketSession sender;

    @Mock
    private WebSocketSession other;

    @Test
    void sendsTheEditToEveryoneExceptTheSender() {
        when(sender.getAttributes()).thenReturn(Map.of(SessionManager.CLIENT_ID, "c1"));
        when(other.getAttributes()).thenReturn(Map.of(SessionManager.CLIENT_ID, "c2"));
        when(sessionManager.sessionsFor("main")).thenReturn(Set.of(sender, other));

        BroadcastListener listener = new BroadcastListener(sessionManager);
        listener.onDocumentEdited(new DocumentEditedEvent("main",
                new InsertOperation("main", "c1", 0, 1, "X"), 5, "c1"));

        ArgumentCaptor<ServerMessage> sent = ArgumentCaptor.forClass(ServerMessage.class);
        verify(sessionManager).send(eq(other), sent.capture());
        verify(sessionManager, never()).send(eq(sender), any(ServerMessage.class));

        ServerMessage message = sent.getValue();
        assertEquals("op", message.type());
        assertEquals("insert", message.kind());
        assertEquals(1, message.position());
        assertEquals("X", message.text());
        assertEquals(5, message.revision());
        assertEquals("c1", message.clientId());
    }
}