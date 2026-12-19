package com.collab.editor.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class OperationTest {

    @Test
    void insertInMiddle() {
        assertEquals("aXbc", new InsertOperation("d", "c1", 0, 1, "X").apply("abc"));
    }

    @Test
    void insertAtEnd() {
        assertEquals("abcX", new InsertOperation("d", "c1", 0, 3, "X").apply("abc"));
    }

    @Test
    void insertOutOfRangeIsRejected() {
        assertThrows(InvalidOperationException.class,
                () -> new InsertOperation("d", "c1", 0, 4, "X").apply("abc"));
    }

    @Test
    void insertWithEmptyTextIsRejected() {
        assertThrows(InvalidOperationException.class,
                () -> new InsertOperation("d", "c1", 0, 1, ""));
    }

    @Test
    void deleteInMiddle() {
        assertEquals("ac", new DeleteOperation("d", "c1", 0, 1, 1).apply("abc"));
    }

    @Test
    void deleteTooLongIsRejected() {
        assertThrows(InvalidOperationException.class,
                () -> new DeleteOperation("d", "c1", 0, 2, 2).apply("abc"));
    }

    @Test
    void deleteWithZeroLengthIsRejected() {
        assertThrows(InvalidOperationException.class,
                () -> new DeleteOperation("d", "c1", 0, 1, 0));
    }
}