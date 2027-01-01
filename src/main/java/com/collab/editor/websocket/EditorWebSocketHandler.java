package com.collab.editor.websocket;

import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InvalidOperationException;
import com.collab.editor.operation.OperationFactory;
import com.collab.editor.service.DocumentFacade;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

/** Communication layer: receives JSON messages from browsers and answers them. */
@Component
public class EditorWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final SessionManager sessionManager;
    private final OperationFactory operationFactory;
    private final DocumentFacade documentFacade;
    private final String strategy;

    public EditorWebSocketHandler(ObjectMapper objectMapper,
                                  SessionManager sessionManager,
                                  OperationFactory operationFactory,
                                  DocumentFacade documentFacade,
                                  @Value("${editor.conflict-strategy:lww}") String strategy) {
        this.objectMapper = objectMapper;
        this.sessionManager = sessionManager;
        this.operationFactory = operationFactory;
        this.documentFacade = documentFacade;
        this.strategy = strategy;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.getAttributes().put(SessionManager.CLIENT_ID, UUID.randomUUID().toString());
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage textMessage) {
        ClientMessage message;
        try {
            message = objectMapper.readValue(textMessage.getPayload(), ClientMessage.class);
        } catch (RuntimeException e) {
            sessionManager.send(session, ServerMessage.error("Invalid JSON"));
            return;
        }
        if (message == null || message.type() == null) {
            sessionManager.send(session, ServerMessage.error("Missing message type"));
            return;
        }

        switch (message.type()) {
            case "join" -> handleJoin(session, message);
            case "op" -> handleOp(session, message);
            default -> sessionManager.send(session,
                    ServerMessage.error("Unknown message type: " + message.type()));
        }
    }

    private void handleJoin(WebSocketSession session, ClientMessage message) {
        if (message.docId() == null || message.docId().isBlank()) {
            sessionManager.send(session, ServerMessage.error("Missing docId"));
            return;
        }
        String docId = message.docId();
        String clientId = (String) session.getAttributes().get(SessionManager.CLIENT_ID);

        // The facade runs this while it holds its lock. No edit can be applied between
        // reading the document and sending init, so no edit is lost or arrives before init.
        documentFacade.join(docId, document -> {
            sessionManager.remove(session);
            sessionManager.add(docId, session);
            session.getAttributes().put(SessionManager.DOC_ID, docId);
            sessionManager.send(session, ServerMessage.init(document.getId(), clientId,
                    document.getContent(), document.getRevision(), strategy));
        });
    }

    private void handleOp(WebSocketSession session, ClientMessage message) {
        String clientId = (String) session.getAttributes().get(SessionManager.CLIENT_ID);
        try {
            EditOperation operation = operationFactory.create(message, clientId);
            Object joinedDoc = session.getAttributes().get(SessionManager.DOC_ID);
            if (!operation.docId().equals(joinedDoc)) {
                sessionManager.send(session,
                        ServerMessage.error("Join the document before editing"));
                return;
            }
            // The ack is sent inside the facade's lock, before any later edit can reach this browser.
            documentFacade.applyEdit(operation,
                    revision -> sessionManager.send(session, ServerMessage.ack(revision)));
        } catch (InvalidOperationException e) {
            sessionManager.send(session, ServerMessage.error(e.getMessage()));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.remove(session);
    }
}