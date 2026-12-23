package com.collab.editor.conflict;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Correctness check for the report: for thousands of random pairs of simultaneous
 * edits, "earlier then adjusted later" and "later then adjusted earlier"
 * must produce exactly the same text.
 */
class ConvergenceTest {

    @Test
    void bothOrdersGiveTheSameText() {
        Random random = new Random(42);
        for (int i = 0; i < 20000; i++) {
            String base = randomText(random);
            List<EditOperation> later = randomSequence(random, base, i % 2 == 0 ? 1 : 3);
            List<EditOperation> earlier = randomSequence(random, base, i % 3 == 0 ? 3 : 1);

            OperationTransformer.Transformed result =
                    OperationTransformer.transform(later, earlier);

            String earlierFirst = applyAll(applyAll(base, earlier), result.later());
            String laterFirst = applyAll(applyAll(base, later), result.earlier());

            final String baseText = base;
            assertEquals(laterFirst, earlierFirst,
                    () -> "base=" + baseText + " later=" + later + " earlier=" + earlier);
        }
    }

    private static String randomText(Random random) {
        StringBuilder text = new StringBuilder();
        int length = random.nextInt(8);
        for (int i = 0; i < length; i++) {
            text.append((char) ('a' + random.nextInt(6)));
        }
        return text.toString();
    }

    private static EditOperation randomOp(Random random, String text) {
        if (text.isEmpty() || random.nextBoolean()) {
            StringBuilder inserted = new StringBuilder();
            int length = 1 + random.nextInt(3);
            for (int i = 0; i < length; i++) {
                inserted.append((char) ('A' + random.nextInt(6)));
            }
            return new InsertOperation("d", "c", 0, random.nextInt(text.length() + 1),
                    inserted.toString());
        }
        int position = random.nextInt(text.length());
        return new DeleteOperation("d", "c", 0, position,
                1 + random.nextInt(text.length() - position));
    }

    private static List<EditOperation> randomSequence(Random random, String text, int max) {
        List<EditOperation> ops = new ArrayList<>();
        int count = 1 + random.nextInt(max);
        for (int i = 0; i < count; i++) {
            EditOperation op = randomOp(random, text);
            ops.add(op);
            text = op.apply(text);
        }
        return ops;
    }

    private static String applyAll(String text, List<EditOperation> ops) {
        for (EditOperation op : ops) {
            text = op.apply(text);
        }
        return text;
    }
}