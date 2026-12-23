package com.collab.editor.conflict;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.List;
import org.junit.jupiter.api.Test;

/** One test per transform rule. "earlier" was applied first by the server. */
class OperationTransformerTest {

    private static InsertOperation insert(int position, String text) {
        return new InsertOperation("d", "c", 0, position, text);
    }

    private static DeleteOperation delete(int position, int length) {
        return new DeleteOperation("d", "c", 0, position, length);
    }

    private static List<EditOperation> later(EditOperation later, EditOperation earlier) {
        return OperationTransformer.transform(List.of(later), List.of(earlier)).later();
    }

    @Test
    void insertMovesRightWhenEarlierInsertIsBeforeIt() {
        assertEquals(List.of(insert(3, "Y")), later(insert(2, "Y"), insert(1, "X")));
    }

    @Test
    void insertStaysWhenEarlierInsertIsAfterIt() {
        assertEquals(List.of(insert(1, "Y")), later(insert(1, "Y"), insert(2, "X")));
    }

    @Test
    void earlierInsertStaysOnTheLeftAtTheSamePosition() {
        assertEquals(List.of(insert(2, "Y")), later(insert(1, "Y"), insert(1, "X")));
    }

    @Test
    void insertMovesLeftAfterEarlierDeleteBeforeIt() {
        assertEquals(List.of(insert(2, "Y")), later(insert(4, "Y"), delete(1, 2)));
    }

    @Test
    void insertInsideDeletedRangeMovesToTheStartOfTheDelete() {
        assertEquals(List.of(insert(1, "Y")), later(insert(2, "Y"), delete(1, 3)));
    }

    @Test
    void deleteMovesRightAfterEarlierInsertBeforeIt() {
        assertEquals(List.of(delete(5, 2)), later(delete(3, 2), insert(1, "XY")));
    }

    @Test
    void deleteStaysWhenEarlierInsertIsAfterIt() {
        assertEquals(List.of(delete(1, 2)), later(delete(1, 2), insert(5, "X")));
    }

    @Test
    void deleteIsSplitAroundEarlierInsertInsideItsRange() {
        assertEquals(List.of(delete(1, 2), delete(3, 2)),
                later(delete(1, 4), insert(3, "XY")));
    }

    @Test
    void deleteAfterEarlierDeleteMovesLeft() {
        assertEquals(List.of(delete(3, 1)), later(delete(5, 1), delete(1, 2)));
    }

    @Test
    void partlyOverlappingDeletesRemoveOnlyWhatIsLeft() {
        assertEquals(List.of(delete(1, 1)), later(delete(3, 2), delete(1, 3)));
    }

    @Test
    void deleteThatWasAlreadyDeletedBecomesEmpty() {
        assertEquals(List.of(), later(delete(1, 1), delete(0, 3)));
    }

    @Test
    void splitDeleteGivesTheRightTextOnBothSides() {
        // "abcdef": A inserts XY at 3 (earlier), B deletes "bcde" (later).
        EditOperation a = insert(3, "XY");
        EditOperation b = delete(1, 4);
        OperationTransformer.Transformed result =
                OperationTransformer.transform(List.of(b), List.of(a));

        String text = a.apply("abcdef");
        for (EditOperation op : result.later()) {
            text = op.apply(text);
        }
        assertEquals("aXYf", text);
    }
}