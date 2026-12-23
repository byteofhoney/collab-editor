package com.collab.editor.conflict;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.List;
import org.junit.jupiter.api.Test;

class OperationalTransformStrategyTest {

    private final OperationalTransformStrategy strategy = new OperationalTransformStrategy();

    private static String applyAll(String text, List<EditOperation> ops) {
        for (EditOperation op : ops) {
            text = op.apply(text);
        }
        return text;
    }

    @Test
    void sameExampleAsLwwButCorrect() {
        EditOperation a = new InsertOperation("d", "a", 0, 1, "X");
        EditOperation b = new InsertOperation("d", "b", 0, 2, "Y");

        String afterA = a.apply("abc");
        String result = applyAll(afterA, strategy.resolve(b, List.of(a)));

        assertEquals("aXbYc", result); // LWW gives "aXYbc"
    }

    @Test
    void noAppliedEditsLeavesTheEditUnchanged() {
        EditOperation b = new InsertOperation("d", "b", 0, 2, "Y");
        assertEquals(List.of(b), strategy.resolve(b, List.of()));
    }

    @Test
    void insertInsideTextThatWasDeleted() {
        EditOperation a = new DeleteOperation("d", "a", 0, 1, 3);
        EditOperation b = new InsertOperation("d", "b", 0, 2, "X");

        String result = applyAll(a.apply("abcdef"), strategy.resolve(b, List.of(a)));

        assertEquals("aXef", result);
    }

    @Test
    void editIsAdjustedForSeveralAppliedEdits() {
        EditOperation first = new InsertOperation("d", "a", 0, 0, "12");
        EditOperation second = new InsertOperation("d", "a", 1, 0, "3");
        EditOperation incoming = new InsertOperation("d", "b", 0, 2, "Y");

        String text = second.apply(first.apply("abc")); // "312abc"
        String result = applyAll(text, strategy.resolve(incoming, List.of(first, second)));

        assertEquals("312abYc", result);
    }
}