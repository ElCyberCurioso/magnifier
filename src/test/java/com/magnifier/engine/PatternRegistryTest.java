package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PatternRegistryTest {

    private DetectionPattern p(String name, boolean enabled) {
        return new DetectionPattern(name, Category.CUSTOM, "\\d+", Confidence.LOW, enabled, false);
    }

    @Test
    void addAndListAll() {
        PatternRegistry r = new PatternRegistry();
        r.add(p("a", true));
        r.add(p("b", false));
        assertEquals(2, r.all().size());
    }

    @Test
    void enabledReturnsOnlyEnabled() {
        PatternRegistry r = new PatternRegistry();
        r.add(p("a", true));
        r.add(p("b", false));
        assertEquals(1, r.enabled().size());
        assertEquals("a", r.enabled().get(0).getName());
    }

    @Test
    void removeByName() {
        PatternRegistry r = new PatternRegistry();
        r.add(p("a", true));
        r.remove("a");
        assertTrue(r.all().isEmpty());
    }

    @Test
    void setEnabledTogglesByName() {
        PatternRegistry r = new PatternRegistry();
        r.add(p("a", true));
        r.setEnabled("a", false);
        assertFalse(r.all().get(0).isEnabled());
    }

    @Test
    void validateRegexRejectsBad() {
        Optional<String> err = PatternRegistry.validateRegex("(");
        assertTrue(err.isPresent());
        assertFalse(err.get().isBlank());
    }

    @Test
    void validateRegexAcceptsGood() {
        assertTrue(PatternRegistry.validateRegex("\\d+").isEmpty());
    }
}
