package com.collab.editor.conflict;

import com.collab.editor.operation.EditOperation;
import java.util.List;

/** Strategy pattern: decides how an incoming edit is adjusted before it is applied. */
public interface ConflictResolutionStrategy {

    /**
     * @param incoming the edit that just arrived
     * @param applied  edits the server applied after the revision the sender had seen, oldest first
     * @return the edits to apply to the current text, in order. Can be empty (the edit became
     *         pointless) or contain several edits (a delete that had to be split).
     */
    List<EditOperation> resolve(EditOperation incoming, List<EditOperation> applied);
}