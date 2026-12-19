package com.collab.editor.operation;

/** Command pattern: every edit is an object that can apply itself to a text. */
public interface EditOperation {
    String docId();

    String clientId();

    int baseRevision();

    /** Applies this edit to the text and returns the new text. */
    String apply(String text);
}