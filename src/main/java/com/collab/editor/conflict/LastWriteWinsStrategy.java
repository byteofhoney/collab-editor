package com.collab.editor.conflict;

import com.collab.editor.operation.EditOperation;
import java.util.List;

/** Baseline: applies every edit exactly as it arrives. Simple, but can corrupt text. */
public class LastWriteWinsStrategy implements ConflictResolutionStrategy {

    @Override
    public List<EditOperation> resolve(EditOperation incoming, List<EditOperation> applied) {
        return List.of(incoming);
    }
}