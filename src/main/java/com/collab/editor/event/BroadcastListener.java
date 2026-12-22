package com.collab.editor.event;

import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import com.collab.editor.websocket.ServerMessage;
import com.collab.editor.websocket.SessionManager;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

/** Observer pattern: reacts to every saved edit by notifying the other editors. */
@Component
public class BroadcastListener {

    private final SessionManager sessionManager;

    public BroadcastListener(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @EventListener
    public void onDocumentEdited(DocumentEditedEvent event) {
        ServerMessage message = toMessage(event);
        for (WebSocketSession session : sessionManager.sessionsFor(event.docId())) {
            Object clientId = session.getAttributes().get(SessionManager.CLIENT_ID);
            if (!event.senderClientId().equals(clientId)) {
                sessionManager.send(session, message);
            }
        }
    }

    private ServerMessage toMessage(DocumentEditedEvent event) {
        EditOperation operation = event.operation();
        if (operation instanceof InsertOperation insert) {
            return ServerMessage.op("insert", insert.position(), insert.text(), null,
                    event.revision(), event.senderClientId());
        }
        if (operation instanceof DeleteOperation delete) {
            return ServerMessage.op("delete", delete.position(), null, delete.length(),
                    event.revision(), event.senderClientId());
        }
        throw new IllegalStateException("Unknown operation type");
    }
}