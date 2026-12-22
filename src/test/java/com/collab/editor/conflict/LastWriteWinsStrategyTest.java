package com.collab.editor.conflict;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.List;
import org.junit.jupiter.api.Test;

class LastWriteWinsStrategyTest {

    private final LastWriteWinsStrategy strategy = new LastWriteWinsStrategy();

    @Test
    void returnsTheIncomingEditUnchanged() {
        EditOperation incoming = new InsertOperation("d", "b", 0, 2, "Y");
        assertSame(incoming, strategy.resolve(incoming, List.of()));
    }

    @Test
    void simultaneousEditsPutTextInTheWrongPlace() {
        EditOperation a = new InsertOperation("d", "a", 0, 1, "X");
        EditOperation b = new InsertOperation("d", "b", 0, 2, "Y");

        String afterA = a.apply("abc");
        String result = strategy.resolve(b, List.of(a)).apply(afterA);

        assertEquals("aXYbc", result); // B meant "abYc", so LWW is wrong here
    }
}