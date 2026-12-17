package com.magnifier;

import java.util.function.IntConsumer;

/**
 * Thread-safe counter of pending analysis items. Every mutation reports the new pending
 * value to {@code onChange} (used to show/hide the progress bar). {@link #done()} never
 * drops below zero, so concurrent manual and passive analyses can't make it negative.
 */
public final class ProgressCounter {

    private final IntConsumer onChange;
    private int pending;

    public ProgressCounter(IntConsumer onChange) {
        this.onChange = onChange;
    }

    public synchronized void add(int n) {
        if (n <= 0) {
            return;
        }
        pending += n;
        onChange.accept(pending);
    }

    public synchronized void done() {
        if (pending > 0) {
            pending--;
        }
        onChange.accept(pending);
    }

    public synchronized int pending() {
        return pending;
    }
}
