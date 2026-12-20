package com.collab.editor.websocket;

import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InvalidOperationException;
import com.collab.editor.operation.OperationFactory;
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

    private static final String CLIENT_ID = "clientId";
    private static final String DOC_ID = "docId";

    private final ObjectMapper objectMapper;
    private final SessionManager sessionManager;
    private final OperationFactory operationFactory;
    private final String strategy;

    public EditorWebSocketHandler(ObjectMapper objectMapper,
                                  SessionManager sessionManager,
                                  OperationFactory operationFactory,
                                  @Value("${editor.conflict-strategy:ot}") String strategy) {
        this.objectMapper = objectMapper;
        this.sessionManager = sessionManager;
        this.operationFactory = operationFactory;
        this.strategy = strategy;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.getAttributes().put(CLIENT_ID, UUID.randomUUID().toString());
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
        sessionManager.remove(session);
        sessionManager.add(message.docId(), session);
        session.getAttributes().put(DOC_ID, message.docId());

        // load the real document through DocumentFacade.join(docId).
        String clientId = (String) session.getAttributes().get(CLIENT_ID);
        sessionManager.send(session, ServerMessage.init(message.docId(), clientId, "", 0, strategy));
    }

    private void handleOp(WebSocketSession session, ClientMessage message) {
        String clientId = (String) session.getAttributes().get(CLIENT_ID);
        try {
            EditOperation operation = operationFactory.create(message, clientId);
            // pass the operation to DocumentFacade.applyEdit and send the ack.
        } catch (InvalidOperationException e) {
            sessionManager.send(session, ServerMessage.error(e.getMessage()));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.remove(session);
    }
}