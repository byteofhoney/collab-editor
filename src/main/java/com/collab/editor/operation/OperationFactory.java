package com.collab.editor.operation;

import com.collab.editor.websocket.ClientMessage;
import org.springframework.stereotype.Component;

/** Factory pattern: builds the right EditOperation from a client message. */
@Component
public class OperationFactory {

    public EditOperation create(ClientMessage message, String clientId) {
        if (message == null || message.kind() == null) {
            throw new InvalidOperationException("Missing edit kind");
        }
        if (message.docId() == null || message.docId().isBlank()) {
            throw new InvalidOperationException("Missing docId");
        }
        if (message.position() == null || message.baseRevision() == null) {
            throw new InvalidOperationException("Missing position or baseRevision");
        }

        return switch (message.kind()) {
            case "insert" -> new InsertOperation(message.docId(), clientId,
                    message.baseRevision(), message.position(), message.text());
            case "delete" -> {
                if (message.length() == null) {
                    throw new InvalidOperationException("Missing length");
                }
                yield new DeleteOperation(message.docId(), clientId,
                        message.baseRevision(), message.position(), message.length());
            }
            default -> throw new InvalidOperationException("Unknown edit kind: " + message.kind());
        };
    }
}