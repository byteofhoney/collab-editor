package com.collab.editor.event;

import com.collab.editor.operation.EditOperation;

/** Published after an edit has been applied and saved. */
public record DocumentEditedEvent(String docId, EditOperation operation,
                                  int revision, String senderClientId) {
}