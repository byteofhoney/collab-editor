package com.collab.editor.conflict;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.List;
import org.junit.jupiter.api.Test;

class LastWriteWinsStrategyTest {

    private final LastWriteWinsStrategy strategy = new LastWriteWinsStrategy();

    @Test
    void returnsTheIncomingEditUnchanged() {
        EditOperation incoming = new InsertOperation("d", "b", 0, 2, "Y");
        assertEquals(List.of(incoming), strategy.resolve(incoming, List.of()));
    }

    @Test
    void simultaneousEditsPutTextInTheWrongPlace() {
        EditOperation a = new InsertOperation("d", "a", 0, 1, "X");
        EditOperation b = new InsertOperation("d", "b", 0, 2, "Y");

        String afterA = a.apply("abc");
        List<EditOperation> resolved = strategy.resolve(b, List.of(a));

        assertEquals("aXYbc", resolved.get(0).apply(afterA)); // B meant "abYc", so LWW is wrong here
    }
}