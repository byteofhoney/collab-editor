package com.collab.editor.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.collab.editor.websocket.ClientMessage;
import org.junit.jupiter.api.Test;

class OperationFactoryTest {

    private final OperationFactory factory = new OperationFactory();

    @Test
    void createsInsert() {
        ClientMessage m = new ClientMessage("op", "main", "insert", 1, "X", null, 0);
        EditOperation op = factory.create(m, "c1");
        assertInstanceOf(InsertOperation.class, op);
        assertEquals("aXbc", op.apply("abc"));
    }

    @Test
    void createsDelete() {
        ClientMessage m = new ClientMessage("op", "main", "delete", 1, null, 1, 0);
        EditOperation op = factory.create(m, "c1");
        assertInstanceOf(DeleteOperation.class, op);
        assertEquals("ac", op.apply("abc"));
    }

    @Test
    void unknownKindIsRejected() {
        ClientMessage m = new ClientMessage("op", "main", "replace", 1, "X", null, 0);
        assertThrows(InvalidOperationException.class, () -> factory.create(m, "c1"));
    }

    @Test
    void missingPositionIsRejected() {
        ClientMessage m = new ClientMessage("op", "main", "insert", null, "X", null, 0);
        assertThrows(InvalidOperationException.class, () -> factory.create(m, "c1"));
    }
}