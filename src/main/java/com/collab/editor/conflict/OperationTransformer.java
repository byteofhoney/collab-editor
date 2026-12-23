package com.collab.editor.conflict;

import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.ArrayList;
import java.util.List;

/**
 * The transform rules of Operational Transformation (same as docs/protocol.md).
 * Two edits were made at the same moment on the same text. One of them was
 * applied first ("earlier"). The other ("later") must be adjusted for it.
 */
public final class OperationTransformer {

    /**
     * @param later   the later edits, adjusted to run after the earlier ones
     * @param earlier the earlier edits, adjusted to run after the later ones
     *                (a browser needs this to apply what the server did first)
     * Applying earlier then later gives the same text as later then earlier.
     */
    public record Transformed(List<EditOperation> later, List<EditOperation> earlier) {
    }

    private OperationTransformer() {
    }

    public static Transformed transform(List<EditOperation> later, List<EditOperation> earlier) {
        if (later.isEmpty() || earlier.isEmpty()) {
            return new Transformed(later, earlier);
        }
        if (later.size() == 1 && earlier.size() == 1) {
            return new Transformed(
                    transformOne(later.get(0), earlier.get(0), true),
                    transformOne(earlier.get(0), later.get(0), false));
        }
        if (later.size() > 1) {
            Transformed first = transform(List.of(later.get(0)), earlier);
            Transformed rest = transform(tail(later), first.earlier());
            return new Transformed(join(first.later(), rest.later()), rest.earlier());
        }
        Transformed first = transform(later, List.of(earlier.get(0)));
        Transformed rest = transform(first.later(), tail(earlier));
        return new Transformed(rest.later(), join(first.earlier(), rest.earlier()));
    }

    /**
     * Adjusts one edit for one edit that was applied before it.
     * appliedFirstOnTie: when both insert at the same position, the applied one stays on the left.
     */
    static List<EditOperation> transformOne(EditOperation op, EditOperation applied,
                                            boolean appliedFirstOnTie) {
        if (op instanceof InsertOperation insert) {
            if (applied instanceof InsertOperation appliedInsert) {
                return insertAfterInsert(insert, appliedInsert, appliedFirstOnTie);
            }
            return insertAfterDelete(insert, (DeleteOperation) applied);
        }
        DeleteOperation delete = (DeleteOperation) op;
        if (applied instanceof InsertOperation earlierInsert) {
            return deleteAfterInsert(delete, earlierInsert);
        }
        return deleteAfterDelete(delete, (DeleteOperation) applied);
    }

    private static List<EditOperation> insertAfterInsert(InsertOperation op,
            InsertOperation applied, boolean appliedFirstOnTie) {
        int position = op.position();
        boolean moveRight = applied.position() < position
                || (applied.position() == position && appliedFirstOnTie);
        if (moveRight) {
            position += applied.text().length();
        }
        return List.of(insertAt(op, position));
    }

    private static List<EditOperation> insertAfterDelete(InsertOperation op,
            DeleteOperation applied) {
        int position = op.position();
        if (applied.position() < position) {
            position -= Math.min(applied.length(), position - applied.position());
        }
        return List.of(insertAt(op, position));
    }

    private static List<EditOperation> deleteAfterInsert(DeleteOperation op,
            InsertOperation applied) {
        int position = op.position();
        int added = applied.text().length();
        if (applied.position() <= position) {
            return List.of(deleteAt(op, position + added, op.length()));
        }
        if (applied.position() < position + op.length()) {
            // Someone typed inside the range: delete the part before it, then the part after it.
            int before = applied.position() - position;
            return List.of(
                    deleteAt(op, position, before),
                    deleteAt(op, position + added, op.length() - before));
        }
        return List.of(op);
    }

    private static List<EditOperation> deleteAfterDelete(DeleteOperation op,
            DeleteOperation applied) {
        int start = op.position();
        int end = start + op.length();
        int appliedStart = applied.position();
        int appliedEnd = appliedStart + applied.length();

        int overlap = Math.max(0, Math.min(end, appliedEnd) - Math.max(start, appliedStart));
        int remaining = op.length() - overlap;
        if (remaining == 0) {
            return List.of(); // everything was already deleted
        }
        int position = start;
        if (appliedStart < start) {
            position -= Math.min(applied.length(), start - appliedStart);
        }
        return List.of(deleteAt(op, position, remaining));
    }

    private static InsertOperation insertAt(InsertOperation op, int position) {
        return new InsertOperation(op.docId(), op.clientId(), op.baseRevision(),
                position, op.text());
    }

    private static DeleteOperation deleteAt(DeleteOperation op, int position, int length) {
        return new DeleteOperation(op.docId(), op.clientId(), op.baseRevision(),
                position, length);
    }

    private static List<EditOperation> tail(List<EditOperation> ops) {
        return ops.subList(1, ops.size());
    }

    private static List<EditOperation> join(List<EditOperation> first,
                                            List<EditOperation> second) {
        List<EditOperation> result = new ArrayList<>(first);
        result.addAll(second);
        return result;
    }
}