package com.collab.editor.operation;

public record DeleteOperation(String docId, String clientId, int baseRevision,
                              int position, int length) implements EditOperation {

    public DeleteOperation {
        if (length < 1) {
            throw new InvalidOperationException("Delete length must be at least 1");
        }
        if (position < 0) {
            throw new InvalidOperationException("Position must not be negative");
        }
    }

    @Override
    public String apply(String current) {
        if (position + length > current.length()) {
            throw new InvalidOperationException("Delete range out of range");
        }
        return current.substring(0, position) + current.substring(position + length);
    }
}