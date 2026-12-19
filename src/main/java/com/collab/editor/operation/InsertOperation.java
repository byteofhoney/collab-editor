package com.collab.editor.operation;

public record InsertOperation(String docId, String clientId, int baseRevision,
                              int position, String text) implements EditOperation {

    public InsertOperation {
        if (text == null || text.isEmpty()) {
            throw new InvalidOperationException("Insert text must not be empty");
        }
        if (position < 0) {
            throw new InvalidOperationException("Position must not be negative");
        }
    }

    @Override
    public String apply(String current) {
        if (position > current.length()) {
            throw new InvalidOperationException("Position out of range");
        }
        return current.substring(0, position) + text + current.substring(position);
    }
}