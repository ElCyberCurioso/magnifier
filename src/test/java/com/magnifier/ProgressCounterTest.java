package com.magnifier;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProgressCounterTest {

    @Test
    void addThenDoneReturnsToZero() {
        List<Integer> seen = new ArrayList<>();
        ProgressCounter c = new ProgressCounter(seen::add);
        c.add(3);
        c.done();
        c.done();
        c.done();
        assertEquals(0, c.pending());
        assertEquals(0, seen.get(seen.size() - 1));
    }

    @Test
    void doneNeverGoesNegative() {
        ProgressCounter c = new ProgressCounter(v -> {});
        c.done();
        assertEquals(0, c.pending());
    }

    @Test
    void onChangeReceivesEachUpdate() {
        List<Integer> seen = new ArrayList<>();
        ProgressCounter c = new ProgressCounter(seen::add);
        c.add(2);
        c.done();
        assertEquals(List.of(2, 1), seen);
        assertEquals(1, c.pending());
    }
}
