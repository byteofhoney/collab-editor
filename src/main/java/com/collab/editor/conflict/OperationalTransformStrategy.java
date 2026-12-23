package com.collab.editor.conflict;

import com.collab.editor.operation.EditOperation;
import java.util.List;

/**
 * Improved strategy: adjusts the incoming edit for every edit the server
 * applied after the revision the sender had seen.
 */
public class OperationalTransformStrategy implements ConflictResolutionStrategy {

    @Override
    public List<EditOperation> resolve(EditOperation incoming, List<EditOperation> applied) {
        return OperationTransformer.transform(List.of(incoming), applied).later();
    }
}