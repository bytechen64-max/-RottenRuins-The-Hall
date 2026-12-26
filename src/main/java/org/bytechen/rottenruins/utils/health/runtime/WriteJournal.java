package org.bytechen.rottenruins.utils.health.runtime;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

/** Records original storage before a candidate performs any mutation. */
final class WriteJournal implements AutoCloseable {
    private final Deque<BooleanSupplier> undo = new ArrayDeque<>();

    void record(BooleanSupplier restore) {
        undo.push(restore);
    }

    void commit() {
        undo.clear();
    }

    boolean rollback() {
        boolean restored = true;
        while (!undo.isEmpty()) {
            try {
                restored &= undo.pop().getAsBoolean();
            } catch (RuntimeException | LinkageError failure) {
                restored = false;
            }
        }
        return restored;
    }

    @Override
    public void close() {
        rollback();
    }
}
